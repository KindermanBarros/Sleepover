package com.kinderman.sleepover.feature.home.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate

const val OWNER = "member-a@example.invalid"
const val MEMBER_EMAIL = "member-b@example.invalid"

val FirebaseUser.allowed get() = isEmailVerified && email in listOf(OWNER, MEMBER_EMAIL) &&
    providerData.any { it.providerId == "google.com" }

suspend fun avatar(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val scale = maxOf(info.size.width, info.size.height, 256) / 256f
        decoder.setTargetSize((info.size.width / scale).toInt().coerceAtLeast(1),
            (info.size.height / scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 80, output)
    require(output.size() <= 65536)
    Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}

class Diary(val user: FirebaseUser, private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    val owner = user.email == OWNER
    private val profiles = db.collection("personas")
    private val pairs = db.collection("duplas")
    private fun entries(privateList: Boolean) = if (privateList) {
        db.collection("privado").document(user.uid).collection("entradas")
    } else db.collection("juntas")

    private fun <T> Query.observe(mapper: (DocumentSnapshot) -> T) = callbackFlow {
        val executor = Dispatchers.Default.limitedParallelism(1).asExecutor()
        val listener = addSnapshotListener(executor, MetadataChanges.INCLUDE) { result, error ->
            if (error != null) close(error)
            else if (result != null && !result.metadata.hasPendingWrites()) {
                runCatching { result.documents.map(mapper) }.onSuccess { trySend(it) }.onFailure { close(it) }
            }
        }
        awaitClose { listener.remove() }
    }

    fun profiles() = (if (owner) profiles else pairs).observe {
        Profile(it.id, it.getString("name").orEmpty(), it.getString("photo").orEmpty())
    }

    suspend fun save(profile: Profile): String {
        check(owner)
        val ref = if (profile.id.isEmpty()) profiles.document() else profiles.document(profile.id)
        val pair = pairs.document(ref.id)
        val values = mapOf("name" to profile.name.trim(), "photo" to profile.photo)
        return db.runTransaction { tx ->
            val shared = tx.get(pair).exists()
            tx.set(ref, values)
            if (shared) tx.set(pair, values)
            ref.id
        }.await()
    }

    fun list(privateList: Boolean) = entries(privateList).orderBy("updated", Query.Direction.DESCENDING).observe { doc ->
        val seen = (doc.get("seen") as? Map<*, *>).orEmpty().keys.filterIsInstance<String>().toSet()
        // A missing catalog summary must not stop either list from syncing.
        val workId = doc.getString("work").orEmpty()
        val work = try {
            decodeWork(doc.getString("summary").orEmpty()).takeIf { it.id == workId }
        } catch (_: org.json.JSONException) {
            null
        } ?: Work(workId, "Título indisponível", "", "", "", emptyList())
        Entry(doc.id, doc.getString("persona").orEmpty(), work,
            seen, doc.getString("caught").orEmpty())
    }

    suspend fun add(work: Work, persona: String) {
        val id = if (persona.isEmpty()) work.id else persona + "__" + work.id
        val ref = entries(persona.isEmpty()).document(id)
        val values = mapOf("work" to work.id, "persona" to persona, "summary" to encodeWork(work),
            "revision" to 0L, "seen" to emptyMap<String, Boolean>(), "caught" to "", "updated" to FieldValue.serverTimestamp())
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) {
                if (owner && persona.isNotEmpty()) {
                    val data = tx.get(profiles.document(persona)).data ?: error("Persona ausente")
                    tx.set(pairs.document(persona), data)
                }
                tx.set(ref, values)
            }
        }.await()
    }

    private fun reference(entry: Entry) = entries(entry.persona.isEmpty()).document(entry.id)

    suspend fun mark(entry: Entry, target: String, watched: Boolean, expected: Long? = null): Long? {
        val ref = reference(entry)
        val released = entry.progress().released
        val today = LocalDate.now().toString()
        return db.runTransaction { tx ->
            val current = tx.get(ref)
            val revision = current.getLong("revision") ?: 0L
            if (expected != null && revision != expected) return@runTransaction null
            // Legacy values are opaque IDs. Only membership determines progress.
            val seen = (current.get("seen") as Map<*, *>).keys
            if ((target in seen) == watched) return@runTransaction null
            val caught = when {
                expected != null -> entry.caught
                watched && released.isNotEmpty() && released.all { it.id == target || it.id in seen } -> today
                else -> current.getString("caught").orEmpty()
            }
            tx.update(ref, mapOf(
                "seen.$target" to if (watched) true else FieldValue.delete(),
                "last" to target,
                "revision" to revision + 1,
                "updated" to FieldValue.serverTimestamp(),
                "caught" to caught,
            ))
            revision + 1
        }.await()
    }
}
