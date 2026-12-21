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
import androidx.credentials.*
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.stringResource
import com.kinderman.sleepover.feature.home.R
import com.kinderman.sleepover.core.designsystem.theme.SleepoverTheme

@Composable
private fun PopcornMoon() {
    Canvas(Modifier.size(268.dp)) {
        val u = size.width / 268f
        fun point(x: Int, y: Int) = Offset(x * u, y * u)
        val honey = Color(0xFFFFD08A)
        val ink = Color(0xFF39203D)
        drawCircle(Brush.radialGradient(listOf(Color(0x55552468), Color.Transparent)), 132*u)
        drawCircle(honey, 84*u, point(126,129))
        drawCircle(Color(0xFF2B1937), 72*u, point(156,105))
        for ((x,y) in listOf(33 to 64, 77 to 24, 214 to 60, 235 to 166, 72 to 225, 201 to 214, 135 to 70)) {
            val c = point(x,y)
            rotate(45f,c) {
                drawRoundRect(honey, c - Offset(6*u,1*u), Size(12*u,2*u))
                drawRoundRect(honey, c - Offset(1*u,6*u), Size(2*u,12*u))
            }
        }
        rotate(9f, point(150,155)) {
            val box = Path().apply {
                moveTo(94*u,127*u)
                lineTo(203*u,127*u)
                lineTo(188*u,211*u)
                lineTo(109*u,211*u)
                close()
            }
            drawPath(box, Color(0xFFEC779A))
            for (i in -1..1) {
                drawLine(Color(0xFFFFD9BD), point(148+i*30,128), point(148+i*22,210), 13*u)
            }
            drawPath(box, ink, style = Stroke(4*u))
            for ((x,y) in listOf(124 to 111, 151 to 100, 177 to 111, 110 to 128, 137 to 128, 162 to 125, 187 to 128)) {
                drawCircle(Color(0xFFFFCA71), 19*u, point(x,y))
                drawCircle(Color(0xFFFFF1CD), 16*u, point(x,y-3))
            }
            drawCircle(ink, 4*u, point(132,168))
            drawCircle(ink, 4*u, point(165,168))
            drawArc(ink, 12f, 156f, false, point(141,166), Size(15*u,12*u), style = Stroke(3*u))
        }
    }
}

@Composable
internal fun Welcome(clientId: String, onLogin: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF321D41), colors.background))).safeDrawingPadding(),
        contentAlignment = Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            PopcornMoon()
            Text("Sleepover", fontSize = 49.sp, lineHeight = 58.sp, fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp, color = colors.onSurface)
            Text("Onde a gente parou?", style = MaterialTheme.typography.titleMedium, color = colors.secondary)
            Spacer(Modifier.height(48.dp))
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), onClick = {
                scope.launch {
                    busy = true
                    error = ""
                    try {
                        val option = GetSignInWithGoogleOption.Builder(clientId).build()
                        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                        val result = CredentialManager.create(context).getCredential(context, request)
                        val token = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                        val auth = FirebaseAuth.getInstance()
                        val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
                        if (user?.allowed == true) onLogin() else {
                            auth.signOut()
                            error = "Essa conta não tem acesso. Escolha outra conta Google."
                        }
                    } catch (_: GetCredentialCancellationException) {
                        error = ""
                    } catch (_: Exception) {
                        error = "Confira a conexão e a conta Google do aparelho e tente novamente."
                    } finally { busy = false }
                }
            }) {
                Icon(Icons.Rounded.AccountCircle, null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(if (busy) R.string.signing_in else R.string.sign_in), fontWeight = FontWeight.Bold)
            }
            if (error.isNotBlank()) Text(error, Modifier.padding(12.dp), textAlign = TextAlign.Center, color = colors.error)
        }
    }
}

@Preview
@Composable
private fun WelcomePreview() = SleepoverTheme { Welcome("") {} }
