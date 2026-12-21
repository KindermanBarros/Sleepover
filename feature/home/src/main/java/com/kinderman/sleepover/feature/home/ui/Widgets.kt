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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import com.kinderman.sleepover.feature.home.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kinderman.sleepover.feature.home.data.*
import kotlinx.coroutines.launch
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.ui.window.Dialog

@Composable
internal fun Heading(text: String) {
    Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineMedium, letterSpacing = (-0.7).sp)
}

@Composable
internal fun Caption(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Empty(title: String, action: String, click: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Rounded.Star, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        FilledTonalButton(onClick = click) { Text(action) }
    }
}

@Composable
internal fun Loading() {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
internal fun Poster(work: Work, modifier: Modifier, large: Boolean = false) {
    val size = if (large) "w500" else "w342"
    val url = if (work.poster.startsWith("/")) "https://image.tmdb.org/t/p/$size" + work.poster else work.poster
    Box(modifier.aspectRatio(2f/3f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.secondary)
        if (url.isNotBlank()) AsyncImage(url, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun Portrait(name: String, photo: String, size: Int = 36) {
    val bytes = remember(photo) { if (photo.isBlank()) null else Base64.decode(photo, Base64.DEFAULT) }
    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center) {
        if (bytes == null) Text(name.take(1).uppercase(), fontWeight = FontWeight.Bold)
        else AsyncImage(bytes, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun Settings(model: DiaryModel, state: State, logout: () -> Unit) {
    var editing by remember { mutableStateOf<Profile?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Heading("Configurações")
        Text(model.diary.user.email.orEmpty(), color = MaterialTheme.colorScheme.primary)
        val context = LocalContext.current
        val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        Caption("Sleepover · versão $version")
        HorizontalDivider()
        Text(stringResource(R.string.title_language), style = MaterialTheme.typography.titleLarge)
        Column(Modifier.selectableGroup().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
            TitleLanguage.entries.forEach { language ->
                val selected = state.language == language
                val label = when (language) {
                    TitleLanguage.PORTUGUESE -> R.string.portuguese
                    TitleLanguage.ENGLISH -> R.string.english
                }
                Row(
                    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                        model.selectLanguage(language)
                    }.heightIn(min = 56.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(label), Modifier.weight(1f))
                    RadioButton(selected, onClick = null)
                }
            }
        }
        if (model.diary.owner) {
            HorizontalDivider()
            Text("Personas", style = MaterialTheme.typography.titleLarge)
            state.profiles.forEach { profile ->
                Surface(onClick = { editing = profile }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Portrait(profile.name, profile.photo, 48)
                        Text(profile.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.Edit, "Editar")
                    }
                }
            }
            FilledTonalButton({ editing = Profile("", "", "") }) { Text("Criar persona") }
        }
        HorizontalDivider()
        Text("Sobre o catálogo", fontWeight = FontWeight.Bold)
        Caption("Dados e imagens do TMDB. Este produto usa a API do TMDB, sem endosso ou certificação do TMDB.")
        val links = androidx.compose.ui.platform.LocalUriHandler.current
        TextButton({ links.openUri("https://www.tvmaze.com/") }) { Text("Episódios por TVmaze · CC BY-SA") }
        OutlinedButton(logout, enabled = !state.busy) { Text("Sair da conta") }
    }
    editing?.let { ProfileEditor(model, it, { editing = null }) { editing = null } }
}

@Composable
internal fun ProfileEditor(model: DiaryModel, profile: Profile, dismiss: () -> Unit, saved: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var photo by rememberSaveable { mutableStateOf(profile.photo) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            working = true
            try {
                photo = avatar(context, uri)
                error = ""
            } catch (_: Exception) { error = "Escolha outra imagem." }
            finally { working = false }
        }
    }
    Dialog(onDismissRequest = { if (!working) dismiss() }) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (profile.id.isBlank()) "Nova persona" else "Editar persona", style = MaterialTheme.typography.titleLarge)
                Portrait(name, photo, 88)
                TextButton({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, enabled = !working) {
                    Text(if (photo.isBlank()) "Escolher foto" else "Trocar foto")
                }
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nome") }, singleLine = true)
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                Button({
                    scope.launch {
                        working = true
                        try {
                            saved(model.diary.save(profile.copy(name = name.trim(), photo = photo)))
                        } catch (_: Exception) { error = "Confira a conexão e tente novamente." }
                        finally { working = false }
                    }
                }, Modifier.fillMaxWidth(), enabled = !working && name.isNotBlank()) { Text("Salvar") }
                TextButton(dismiss, enabled = !working) { Text("Cancelar") }
            }
        }
    }
}
