package com.kinderman.sleepover.feature.home.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kinderman.sleepover.feature.home.data.*
import com.kinderman.sleepover.feature.home.navigation.*
import kotlinx.coroutines.CancellationException

@Composable
internal fun WorkDetails(model: DiaryModel, state: State, detail: Detail) {
    val nav = LocalJournal.current
    val base = remember(detail) { decodeWork(detail.summary) }
    val work = state.details[base.id] ?: base
    val entries = (state.entries(false) + state.entries(true)).filter { it.work.id == work.id }
    val entry = entries.find { it.id == detail.entryId }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var season by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        failed = false
        try { model.load(base) }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { failed = true }
    }
    fun add(persona: String) {
        choosing = false
        model.submit {
            model.diary.add(work, persona)
            model.notices.send(Notice(work.titleFor(state.language) + " · " + state.label(persona), "Ver lista") {
                nav.select(if (persona.isEmpty()) "Meu canto" else "Juntas")
                nav.close()
                model.showAddedTitle(persona)
            })
        }
    }
    val progress = entry?.progress()
    val selected = if (season != 0) season else progress?.next?.season ?: work.episodes.firstOrNull()?.season
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(nav::close) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                Text(entry?.let { state.label(it.persona) } ?: "Ficha do título", color = MaterialTheme.colorScheme.secondary)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Poster(work.localized(state.language), Modifier.fillMaxWidth(.38f), true)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading(work.titleFor(state.language))
                    Caption(listOf(work.type, work.year).filter(String::isNotBlank).joinToString(" · "))
                    Text((work.genres.mapNotNull { genreNames[it] } + work.tags).take(5).joinToString(" · "),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    if (progress != null) Text(progress.status.label, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (entry == null && detail.entryId == null) {
            items(entries, key = { it.id }) { saved ->
                FilledTonalButton({ nav.open(Detail(detail.summary, saved.id)) }, Modifier.fillMaxWidth()) {
                    Text("Ver em " + state.label(saved.persona))
                }
            }
        }
        if (state.failed) item {
            Empty("Não foi possível carregar suas listas.", "Tentar novamente", model::connect)
        } else if (state.loading) item {
            Loading()
        } else item {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val canShare = state.profiles.any { profile -> entries.none { it.persona == profile.id } }
            if (canShare || model.diary.owner && detail.entryId == null) {
                Button({ choosing = true }, Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Adicionar a Juntas") }
            } else if (!model.diary.owner && state.profiles.isEmpty()) {
                Caption("Para adicionar a Juntas, primeiro a outra conta precisa compartilhar um título com você.")
            }
            if (entries.none { it.persona.isEmpty() }) {
                OutlinedButton({ add("") }, Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Adicionar ao Meu canto") }
            }
        }
        if (work.synopsis.isNotBlank()) item { Caption(work.synopsis) }
        if (failed) item { Empty("Não foi possível atualizar a ficha.", "Tentar novamente") { retry++ } }
        if (entry != null && progress != null) {
            if (!work.series) item {
                val seen = "film" in entry.seen
                Button({ model.mark(entry, null, !seen) }, Modifier.fillMaxWidth(), enabled = !state.busy) {
                    Text(if (seen) "Desmarcar como visto" else "Marcar como visto")
                }
            }
            if (work.series) {
                item {
                    Text("Episódios", style = MaterialTheme.typography.titleLarge)
                    if (work.episodes.isEmpty()) {
                        if (!failed && work.id !in state.details) Loading() else Caption("Nenhum episódio disponível.")
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(work.episodes.map { it.season }.distinct()) { number ->
                            FilterChip(number == selected, { season = number }, { Text("Temporada $number") })
                        }
                    }
                }
                items(work.episodes.filter { it.season == selected }, key = { it.id }) { ep ->
                    val seen = ep.id in entry.seen
                    val released = ep in progress.released
                    Surface(onClick = { model.mark(entry, ep, !seen) }, shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer, enabled = released && !state.busy) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(ep.label + " · " + ep.name, fontWeight = FontWeight.Bold)
                                Caption(if (seen) "Visto" else ep.date.ifBlank { "Sem data confirmada" })
                            }
                            Checkbox(checked = seen, onCheckedChange = null, enabled = released && !state.busy)
                        }
                    }
                }
            }
        }
    }
    if (choosing) ChoosePair(model, state, entries, { choosing = false }, ::add)
}

@Composable
private fun ChoosePair(model: DiaryModel, state: State, entries: List<Entry>, dismiss: () -> Unit, add: (String) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val available = state.profiles.filter { profile -> entries.none { it.persona == profile.id } }
    var selected by rememberSaveable { mutableStateOf(available.singleOrNull()?.id.orEmpty()) }
    if (creating) {
        ProfileEditor(model, Profile("", "", ""), { creating = false }) {
            selected = it
            creating = false
        }
        return
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Quem vai assistir?") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            available.forEach { profile ->
                Row(Modifier.fillMaxWidth().clickable { selected = profile.id }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Portrait(profile.name, profile.photo)
                    Text(profile.name + " + Member", Modifier.weight(1f))
                    RadioButton(selected == profile.id, { selected = profile.id })
                }
            }
            if (model.diary.owner) TextButton({ creating = true }) { Text("Criar persona") }
        }
    }, confirmButton = {
        Button({ add(selected) }, enabled = !state.busy && available.any { it.id == selected }) {
            Text(if (selected.isEmpty()) "Adicionar" else "Adicionar a " + state.label(selected))
        }
    }, dismissButton = { TextButton(dismiss) { Text("Cancelar") } })
}
