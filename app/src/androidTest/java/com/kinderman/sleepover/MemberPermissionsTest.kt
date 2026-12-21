package com.kinderman.sleepover

import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.kinderman.sleepover.feature.home.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class MemberPermissionsTest {
    @Test
    fun secondMemberCanAddToBothLists() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("firebaseEmulators") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val options = FirebaseOptions.Builder().setProjectId("demo-sleepover")
            .setApplicationId("1:123456789:android:demo").setApiKey("demo-sleepover").build()
        val app = FirebaseApp.initializeApp(context, options, "permissions")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        auth.useEmulator("127.0.0.1", 9099)
        db.useEmulator("127.0.0.1", 8184)

        suspend fun login(email: String): Diary {
            val claims = JSONObject().put("sub", email).put("email", email).put("email_verified", true)
            fun encode(value: String) = Base64.encodeToString(value.toByteArray(),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            // Only the local Auth emulator accepts this synthetic Google identity.
            val header = encode(JSONObject().put("alg", "none").toString())
            val credential = GoogleAuthProvider.getCredential("$header.${encode(claims.toString())}.", null)
            val user = requireNotNull(auth.signInWithCredential(credential).await().user)
            assertTrue(user.allowed)
            return Diary(user, db)
        }

        try {
            runBlocking {
                withTimeout(60000) {
                    val owner = login(OWNER)
                    val id = owner.save(Profile("", "Cobi", ""))
                    val film = Work("movie_28308", "The Body", "2001", "", "", listOf(18))
                    owner.add(film.copy(id = "movie_550"), id)
                    val secondMember = login(MEMBER_EMAIL)
                    assertFalse(secondMember.owner)
                    val pair = secondMember.profiles().first { profiles -> profiles.any { it.id == id } }.first { it.id == id }
                    secondMember.add(film, pair.id)
                    secondMember.add(film, "")
                    val shared = secondMember.list(false).first { list -> list.any { it.persona == id && it.work.id == film.id } }
                    val entry = shared.single { it.persona == id && it.work.id == film.id }
                    secondMember.mark(entry, "film", true)
                    secondMember.add(film, id)
                    val personal = secondMember.list(true).first { list -> list.any { it.work.id == film.id } }
                    assertTrue(personal.single { it.work.id == film.id }.seen.isEmpty())
                    val other = login(OWNER)
                    other.list(false).first { list -> list.any { it.id == entry.id && "film" in it.seen } }
                    assertTrue(other.list(true).first().none { it.work.id == film.id })
                }
            }
        } finally {
            app.delete()
        }
    }
}
