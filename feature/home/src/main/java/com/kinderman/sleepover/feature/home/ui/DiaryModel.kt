package com.kinderman.sleepover.feature.home.ui

import androidx.lifecycle.ViewModel
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.kinderman.sleepover.feature.home.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

data class State(
    val language: TitleLanguage = TitleLanguage.PORTUGUESE,
    val profiles: List<Profile> = emptyList(),
    val shared: List<Entry> = emptyList(),
    val personal: List<Entry> = emptyList(),
    val details: Map<String, Work> = emptyMap(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val failed: Boolean = false,
    val refreshing: Boolean = false,
    val focusPersona: String? = null,
    val revision: Int = 0
) {
    fun entries(privateList: Boolean) = (if (privateList) personal else shared).map {
        val work = details[it.work.id] ?: it.work
        it.copy(work = work.localized(language))
    }
    fun label(persona: String) = if (persona.isEmpty()) "Meu canto"
        else (profiles.find { it.id == persona }?.name ?: "…") + " + Member"
}

data class Notice(val message: String, val action: String? = null, val run: () -> Unit = {})

class DiaryModel(val diary: Diary, val catalog: Catalog, private val preferences: SharedPreferences) : ViewModel() {
    private val languageKey = "titles." + diary.user.uid
    private fun initialState(): State {
        val tag = preferences.getString(languageKey, null)
        return State(language = TitleLanguage.entries.find { it.tag == tag } ?: TitleLanguage.PORTUGUESE)
    }
    private val current = MutableStateFlow(initialState())
    val state = current.asStateFlow()
    val notices = Channel<Notice>(Channel.UNLIMITED)
    private var watching: Job? = null

    fun disconnect() {
        watching?.cancel()
        viewModelScope.coroutineContext.cancelChildren()
        current.value = initialState()
    }

    fun selectLanguage(language: TitleLanguage) {
        preferences.edit().putString(languageKey, language.tag).apply()
        current.update { it.copy(language = language) }
    }

    fun showAddedTitle(persona: String?) {
        current.update { it.copy(focusPersona = persona) }
    }

    fun connect() {
        watching?.cancel()
        current.update { it.copy(failed = false, loading = true) }
        watching = viewModelScope.launch {
            combine(diary.profiles(), diary.list(false), diary.list(true)) { profiles, shared, mine ->
                current.update { it.copy(profiles = profiles, shared = shared, personal = mine, loading = false) }
            }.catch {
                current.update { it.copy(failed = true, loading = false) }
            }.collect()
        }
    }

    suspend fun load(work: Work, force: Boolean = false) {
        val full = catalog.details(work, force)
        current.update { it.copy(details = it.details + (full.id to full)) }
    }

    suspend fun refresh(entries: List<Entry>, force: Boolean) = supervisorScope {
        current.update { it.copy(refreshing = true) }
        try {
            val language = current.value.language
            val works = entries.map { it.work }.distinctBy { it.id }
                .filter { it.series || language !in it.titles || language !in it.posters }
            val jobs = works.map {
                async {
                    try {
                        load(it, force)
                        true
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { false }
                }
            }
            val ok = jobs.awaitAll().all { it }
            current.update { it.copy(revision = it.revision + 1) }
            if (!ok) notices.send(Notice("Não foi possível conferir todas as estreias."))
            else if (force) notices.send(Notice("Lista atualizada"))
        } finally {
            current.update { it.copy(refreshing = false) }
        }
    }

    fun submit(task: suspend () -> Unit) {
        if (current.value.busy) return
        current.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                task()
            } catch (cancel: CancellationException) { throw cancel }
            catch (error: FirebaseFirestoreException) {
                val message = when (error.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Sem permissão para salvar nesta lista. Confira a conta e a dupla."
                    FirebaseFirestoreException.Code.UNAUTHENTICATED -> "Sua sessão expirou. Entre novamente."
                    else -> "Falha ao salvar (${error.code}). Confira a conexão e tente novamente."
                }
                notices.send(Notice(message))
            } catch (_: Exception) {
                notices.send(Notice("Não foi possível salvar. Confira a conexão e tente de novo."))
            } finally {
                current.update { it.copy(busy = false) }
            }
        }
    }

    fun mark(entry: Entry, episode: Episode?, seen: Boolean, undo: Long? = null): Unit = submit {
        val target = episode?.id ?: "film"
        val revision = diary.mark(entry, target, seen, undo)
        val label = episode?.label ?: entry.work.title
        val action = if (seen) "Visto" else "Desmarcado"
        val text = "$action · $label · " + current.value.label(entry.persona)
        when {
            revision == null -> notices.send(Notice("O progresso já mudou. Confira a lista."))
            undo != null -> notices.send(Notice(text))
            else -> notices.send(Notice(text, "Desfazer") { mark(entry, episode, !seen, revision) })
        }
    }
}
