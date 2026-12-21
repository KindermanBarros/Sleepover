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

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.kinderman.sleepover.feature.home.navigation.*
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun HomeScreen(clientId: String, catalog: Lazy<Catalog>) {
    val auth = remember { FirebaseAuth.getInstance() }
    val nav = LocalJournal.current
    var session by remember { mutableStateOf(auth.currentUser?.takeIf { it.allowed }) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = session
    if (user == null) {
        Welcome(clientId) {
            nav.reset()
            session = auth.currentUser?.takeIf { it.allowed }
        }
        return
    }
    key(user.uid) {
        val ready by produceState<Catalog?>(null) {
            value = withContext(Dispatchers.IO) { catalog.value }
        }
        val repository = ready ?: return Loading()
        val model = viewModel<DiaryModel>(key = user.uid) {
            val preferences = context.applicationContext.getSharedPreferences("sleepover", android.content.Context.MODE_PRIVATE)
            DiaryModel(Diary(user), repository, preferences)
        }
        Journal(model) {
            model.disconnect()
            auth.signOut()
            nav.reset()
            session = null
            scope.launch { runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) } }
        }
    }
}

@Composable
private fun Journal(model: DiaryModel, logout: () -> Unit) {
    val nav = LocalJournal.current
    val state by model.state.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    val tabs = buildMap {
        put("Juntas", Icons.Rounded.Favorite)
        put("Descobrir", Icons.Rounded.Search)
        put("Meu canto", Icons.Rounded.Lock)
        put("Conta", Icons.Rounded.Settings)
    }
    val tab = nav.tab
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        model.connect()
        model.notices.receiveAsFlow().collectLatest {
            if (snack.showSnackbar(it.message, it.action, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) it.run()
        }
    }
    BackHandler(nav.detail != null || tab != "Juntas") {
        if (nav.detail != null) nav.close() else nav.select("Juntas")
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val rail = maxWidth >= 600.dp
        val dual = maxWidth >= 900.dp
        Scaffold(snackbarHost = { SnackbarHost(snack) }, bottomBar = {
            if (!rail && nav.detail == null) NavigationBar {
                tabs.forEach { (title, icon) ->
                    NavigationBarItem(tab == title, { nav.select(title) }, { Icon(icon, null) },
                        label = { Text(title, maxLines = 1) })
                }
            }
        }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                if (rail) NavigationRail {
                    tabs.forEach { (title, icon) ->
                        NavigationRailItem(tab == title, { nav.select(title) }, { Icon(icon, null) },
                            label = { Text(title) })
                    }
                }
                val detail = nav.detail
                if (dual || detail == null) Box(Modifier.weight(1f)) {
                    holder.SaveableStateProvider(tab) {
                        when {
                            tab == "Conta" -> Settings(model, state, logout)
                            state.failed -> Empty("A conexão foi interrompida", "Tentar novamente", model::connect)
                            state.loading -> Loading()
                            tab == "Descobrir" -> Discover(model, state)
                            else -> Library(model, state, tab == "Meu canto")
                        }
                    }
                }
                if (detail != null) Box(Modifier.weight(1f)) {
                    key(detail) { WorkDetails(model, state, detail) }
                }
            }
        }
    }
}
