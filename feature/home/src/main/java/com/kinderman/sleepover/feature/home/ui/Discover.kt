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
import androidx.compose.foundation.lazy.grid.*
import com.kinderman.sleepover.feature.home.navigation.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun Discover(model: DiaryModel, state: State) {
    val nav = LocalJournal.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(state.profiles.firstOrNull()?.id.orEmpty()) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableIntStateOf(1) }
    var results by remember(state.language) { mutableStateOf(emptyList<Work>()) }
    var reason by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val searching = query.isNotBlank()
    val pair = state.shared.filter { it.persona == selected }
    LaunchedEffect(query, page, selected, if (searching) null else pair, retry, state.language) {
        loading = true
        failed = false
        if (page == 1) results = emptyList()
        try {
            if (searching) {
                delay(350)
                val start = if (results.isEmpty()) 1 else page
                for (number in start..page) {
                    val (works, next) = model.catalog.search(query, number, state.language)
                    results = (results + works).distinctBy { it.id }
                    more = next
                }
            } else {
                val (genre, works) = model.catalog.suggestions(pair, state.language)
                results = works
                more = false
                reason = genre
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }
    Column(Modifier.padding(horizontal = 20.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(8.dp))
        Heading("Descobrir")
        OutlinedTextField(query, {
            query = it
            page = 1
            scope.launch { grid.scrollToItem(0) }
        }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(24.dp), placeholder = { Text("Buscar filmes e séries") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (searching) IconButton({ query = ""; page = 1 }) { Icon(Icons.Rounded.Close, "Limpar") } })
        if (!searching) {
            Text("Pra ver juntas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Filter(state.profiles, selected, false) { selected = it }
            if (results.isNotEmpty()) Caption("Porque vocês viram " + reason.lowercase())
        }
        LazyVerticalGrid(GridCells.Adaptive(142.dp), state = grid, horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
            items(results, key = { it.id }) { work ->
                Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable { nav.open(Detail(encodeWork(work), null)) },
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val localized = state.details[work.id]?.localized(state.language) ?: work
                    Poster(localized, Modifier.fillMaxWidth())
                    Text(localized.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Caption(listOf(work.type, work.year).filter(String::isNotBlank).joinToString(" · "))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                when {
                    loading -> Loading()
                    failed -> Empty("A busca está indisponível.", "Tentar novamente") { retry++ }
                    more -> OutlinedButton({ page++ }) { Text("Ver mais") }
                    results.isEmpty() -> Caption(if (searching) "Nenhum título encontrado." else
                        "Busque um título acima. As sugestões aparecem depois das primeiras sessões juntas.")
                }
            }
        }
    }
}
