package com.kinderman.sleepover.feature.home.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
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
import kotlinx.coroutines.launch
import com.kinderman.sleepover.feature.home.navigation.*
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal fun Filter(profiles: List<Profile>, selected: String, all: Boolean, select: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (all) item { FilterChip(selected.isBlank(), { select("") }, { Text("Todas") }) }
        items(profiles, key = { it.id }) { profile ->
            FilterChip(selected == profile.id, { select(profile.id) }, { Text(profile.name) },
                leadingIcon = { Portrait(profile.name, profile.photo, 24) })
        }
    }
}

@Composable
internal fun Library(model: DiaryModel, state: State, personal: Boolean) {
    val nav = LocalJournal.current
    var selected by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.focusPersona) {
        val persona = state.focusPersona ?: return@LaunchedEffect
        if (personal == persona.isEmpty()) {
            selected = persona
            listState.scrollToItem(0)
            model.showAddedTitle(null)
        }
    }
    var create by remember { mutableStateOf(false) }
    val entries = state.entries(personal)
    val shown = entries.filter { selected.isBlank() || selected == it.persona }
    val scope = rememberCoroutineScope()
    var resume by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resume++
        onPauseOrDispose {}
    }
    LaunchedEffect(entries.map { it.work.id }, resume, state.language) { model.refresh(entries, false) }
    val groups = remember(shown, state.revision) { shown.groupBy { it.progress().status } }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SLEEPOVER", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 3.sp)
                    Heading(if (personal) "Meu canto" else "Juntas")
                }
                IconButton({ scope.launch { model.refresh(entries, true) } }, enabled = !state.refreshing) {
                    Icon(Icons.Rounded.Refresh, "Atualizar lista")
                }
            }
        }
        if (!personal && state.profiles.isNotEmpty()) item {
            Filter(state.profiles, selected, true) { selected = it }
        }
        if (shown.isEmpty()) item {
            if (!personal && model.diary.owner && state.profiles.isEmpty()) {
                Empty("Com quem começa a sessão?", "Criar minha primeira persona") { create = true }
                TextButton({ nav.select("Descobrir") }, Modifier.fillMaxWidth()) { Text("Explorar títulos") }
            } else Empty(if (personal) "Que tal guardar um filme para você?" else "Qual vai ser o primeiro título?",
                "Descobrir") { nav.select("Descobrir") }
        }
        listOf(Status.ACTIVE, Status.SAVED, Status.WAITING, Status.DONE).forEach { status ->
            val rows = groups[status].orEmpty()
            if (rows.isNotEmpty()) {
                item {
                    Text(if (status == Status.ACTIVE) "Continuar assistindo" else status.label,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(rows, key = { it.id }) { entry ->
                    val progress = entry.progress()
                    val colors = MaterialTheme.colorScheme
                    val profile = state.profiles.find { it.id == entry.persona }
                    Surface(onClick = { nav.open(Detail(encodeWork(entry.work), entry.id)) },
                        color = colors.surfaceContainer, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.background(Brush.horizontalGradient(listOf(
                            if (progress.fresh) colors.primaryContainer else colors.surfaceContainerHigh, colors.surfaceContainer
                        ))).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Poster(entry.work, Modifier.width(96.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (profile != null) Portrait(profile.name, profile.photo, 26)
                                        else if (personal) Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp))
                                        Caption(state.label(entry.persona))
                                    }
                                    Text(entry.work.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (progress.fresh) Text("Tem episódio novo!", color = colors.primary)
                                    if (progress.next != null) Caption("Próximo · " + progress.next.label)
                                    else Caption(listOf(entry.work.type, entry.work.year).filter(String::isNotEmpty).joinToString(" · "))
                                    if (progress.released.isNotEmpty()) LinearProgressIndicator(
                                        progress = { progress.released.count { it.id in entry.seen }.toFloat() / progress.released.size },
                                        modifier = Modifier.fillMaxWidth())
                                }
                            }
                            if (!entry.work.series || progress.next != null) {
                                val watched = "film" in entry.seen
                                FilledTonalButton({ model.mark(entry, progress.next, !watched) }, Modifier.fillMaxWidth(), enabled = !state.busy) {
                                    Text(when {
                                        watched -> "Desmarcar como visto"
                                        progress.next != null -> "Marcar " + progress.next.label + " como visto"
                                        else -> "Marcar como visto"
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (create) ProfileEditor(model, Profile("", "", ""), { create = false }) { create = false }
}
