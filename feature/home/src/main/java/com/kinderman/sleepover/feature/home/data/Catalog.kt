package com.kinderman.sleepover.feature.home.data

import android.net.Uri
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Entity
data class Cached(@PrimaryKey val key: String, val body: String, val expires: Long)

@Dao
interface Cache {
    @Query("SELECT * FROM Cached WHERE `key` = :key")
    suspend fun read(key: String): Cached?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun write(value: Cached)
    @Query("DELETE FROM Cached WHERE expires < :cutoff")
    suspend fun trim(cutoff: Long)
}

@Database(entities = [Cached::class], version = 1, exportSchema = false)
abstract class CatalogDatabase : RoomDatabase() {
    abstract fun cache(): Cache
}

private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
private fun JSONArray?.objects() = (0 until (this?.length() ?: 0)).mapNotNull { this?.optJSONObject(it) }
private fun JSONObject.items(key: String) = optJSONArray(key).objects()

fun encodeWork(work: Work): String = JSONObject().apply {
    put("id", work.id)
    put("title", work.title)
    work.titles.forEach { (language, value) -> put(language.tag, value) }
    put("year", work.year)
    put("poster", work.poster)
    work.posters.forEach { (language, value) -> put("poster_${language.tag}", value) }
    put("synopsis", work.synopsis.take(1500))
    put("genres", JSONArray(work.genres))
    put("tags", JSONArray(work.tags))
    put("imdb", work.imdb)
}.toString()

fun decodeWork(raw: String): Work = JSONObject(raw).run {
    val genres = optJSONArray("genres") ?: JSONArray()
    val tags = optJSONArray("tags") ?: JSONArray()
    Work(getString("id"), text("title"), text("year"), text("poster"), text("synopsis"),
        List(genres.length()) { genres.getInt(it) }, List(tags.length()) { tags.getString(it) }, imdb = text("imdb"),
        titles = TitleLanguage.entries.associateWith { text(it.tag) }.filterValues { it.isNotBlank() }
            .ifEmpty { mapOf(TitleLanguage.PORTUGUESE to text("title")) },
        posters = TitleLanguage.entries.filter { has("poster_${it.tag}") }
            .associateWith { text("poster_${it.tag}") }
            .ifEmpty { mapOf(TitleLanguage.PORTUGUESE to text("poster")) })
}

private const val HOUR = 3600000L
private const val DAY = HOUR * 24
private const val TMDB = "https://api.themoviedb.org/3/"

class Catalog(private val cache: Cache, private val token: String, private val omdb: String) {
    private val locks = List(32) { Mutex() }
    private val parallel = kotlinx.coroutines.sync.Semaphore(4)

    private suspend fun fetch(url: String, ttl: Long, force: Boolean = false): String {
        val key = url.substringBefore("&apikey=")
        val start = System.currentTimeMillis()
        return locks[key.hashCode().and(31)].withLock {
            val cached = cache.read(key)
            if (cached != null && cached.expires > start && (!force || cached.expires - ttl >= start - 3000)) {
                return@withLock cached.body
            }
            parallel.acquire()
            try {
                val raw = withContext(Dispatchers.IO) {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    try {
                        connection.connectTimeout = 8000
                        connection.readTimeout = 12000
                        if (url.startsWith(TMDB)) connection.setRequestProperty("Authorization", "Bearer $token")
                        if (connection.responseCode == 404) "{}"
                        else connection.inputStream.bufferedReader().use { it.readText() }
                    } finally {
                        connection.disconnect()
                    }
                }
                if (!raw.startsWith("[") && !raw.startsWith("{")) throw IOException()
                cache.write(Cached(key, raw, start + ttl))
                raw
            } catch (failure: IOException) {
                cached?.body ?: throw failure
            } finally {
                parallel.release()
            }
        }
    }

    private fun card(json: JSONObject, type: String, language: TitleLanguage): Work {
        val tv = type == "tv"
        val field = if (tv) "name" else "title"
        val title = json.text(field).ifBlank { json.text("original_$field") }
        val genres = json.optJSONArray("genre_ids")
        return Work(type + "_" + json.getInt("id"), title,
            json.text(if (tv) "first_air_date" else "release_date").take(4),
            json.text("poster_path"), json.text("overview"),
            if (genres == null) json.items("genres").map { it.getInt("id") }
            else List(genres.length()) { genres.getInt(it) }, titles = mapOf(language to title))
    }

    suspend fun search(term: String, page: Int, language: TitleLanguage): Pair<List<Work>, Boolean> = withContext(Dispatchers.IO) {
        cache.trim(System.currentTimeMillis() - 7 * DAY)
        val query = Uri.encode(term.trim().lowercase().replace(Regex("\\s+"), " "))
        val json = JSONObject(fetch(TMDB + "search/multi?language=${language.tag}&query=$query&page=$page", HOUR / 2))
        json.items("results").filter { it.text("media_type") in setOf("movie", "tv") }
            .map { card(it, it.text("media_type"), language) }.distinctBy { it.id } to (page < json.optInt("total_pages").coerceAtMost(500))
    }

    suspend fun suggestions(entries: List<Entry>, language: TitleLanguage): Pair<String, List<Work>> = withContext(Dispatchers.IO) {
        val watched = entries.filter { it.seen.isNotEmpty() }.map { it.work }
        val scores = watched.flatMap { work -> work.genres.map {
            when (it) { 10765 -> 878; 10759 -> 28; else -> it }
        } }.filter { it in genreNames }.groupingBy { it }.eachCount()
        val favorite = scores.maxByOrNull { it.value }?.key ?: return@withContext "" to emptyList()
        val tags = watched.flatMap { it.tags }.groupingBy { it.lowercase() }.eachCount()
        val raw = fetch(TMDB + "discover/movie?language=${language.tag}&vote_count.gte=100&with_genres=$favorite", DAY)
        val candidates = JSONObject(raw).items("results").map { card(it, "movie", language) }
            .filterNot { movie -> watched.any { it.id == movie.id } }
            .sortedByDescending { movie ->
                val matchingTags = tags.filterKeys { movie.synopsis.contains(it, ignoreCase = true) }
                movie.genres.sumOf { scores[it] ?: 0 } + matchingTags.values.sum()
            }
        genreNames.getValue(favorite) to candidates
    }

    private suspend fun optional(url: String): JSONObject = try {
        JSONObject(fetch(url, DAY))
    } catch (_: IOException) { JSONObject() }

    suspend fun details(base: Work, force: Boolean = false): Work = withContext(Dispatchers.IO) {
        val path = base.id.replace('_', '/')
        val ttl = if (base.series) DAY else DAY * 7
        val url = TMDB + "$path?language=pt-BR&append_to_response=external_ids,keywords,translations,images" +
            "&include_image_language=pt,en,null"
        val json = JSONObject(fetch(url, ttl, force))
        val work = card(json, path.substringBefore('/'), TitleLanguage.PORTUGUESE)
        val imdb = json.optJSONObject("external_ids")?.text("imdb_id").orEmpty()
        val keywords = json.optJSONObject("keywords")
        val tags = keywords?.items(if (base.series) "results" else "keywords").orEmpty().take(5).map { it.text("name") }
        val translations = json.optJSONObject("translations")?.items("translations").orEmpty()
        fun translated(lang: String) = translations.firstOrNull { it.text("iso_639_1") == lang }
            ?.optJSONObject("data")?.text("overview").orEmpty()
        val field = if (base.series) "name" else "title"
        val englishTitle = translations.asSequence().filter { it.text("iso_639_1") == "en" }
            .sortedByDescending { it.text("iso_3166_1") == "US" }
            .map { it.optJSONObject("data")?.text(field).orEmpty() }
            .firstOrNull { it.isNotBlank() } ?: base.titles[TitleLanguage.ENGLISH]
            ?: json.text("original_$field").ifBlank { work.title }
        var synopsis = work.synopsis.ifBlank { translated("pt") }.ifBlank { base.synopsis }
        val artwork = json.optJSONObject("images")?.items("posters").orEmpty()
        fun cover(code: String) = artwork.firstOrNull { it.text("iso_639_1") == code }?.text("file_path").orEmpty()
        val neutral = cover("")
        var poster = work.poster.ifBlank { base.poster }
        var episodes = if (base.series) seasons(path, json, force) else emptyList()
        val gaps = episodes.isEmpty() || episodes.size < json.optInt("number_of_episodes") ||
            episodes.any { it.date.isBlank() || it.name.isBlank() }
        if (imdb.isNotBlank() && base.series && (gaps || synopsis.isBlank() || poster.isBlank())) {
            val maze = optional("https://api.tvmaze.com/lookup/shows?imdb=$imdb")
            if (maze.has("id")) {
                synopsis = synopsis.ifBlank { maze.text("summary").replace(Regex("<[^>]+>"), "") }
                poster = poster.ifBlank { maze.optJSONObject("image")?.text("medium").orEmpty() }
                if (gaps) {
                    val supplement = optional("https://api.tvmaze.com/shows/" + maze.getInt("id") + "?embed=episodes")
                        .optJSONObject("_embedded")?.items("episodes").orEmpty()
                        .filter { it.optInt("season") > 0 && it.optInt("number") > 0 && it.text("type") == "regular" }
                    val merged = episodes.associateBy { it.season to it.number }.toMutableMap()
                    for (extra in supplement) {
                        val season = extra.getInt("season")
                        val number = extra.getInt("number")
                        val existing = merged[season to number]
                        merged[season to number] = Episode(episodeKey(season, number), season, number,
                            existing?.date.orEmpty().ifBlank { extra.text("airdate") },
                            existing?.name.orEmpty().ifBlank { extra.text("name") })
                    }
                    episodes = merged.values.sortedWith(compareBy(Episode::season, Episode::number))
                }
            }
        }
        if (omdb.isNotBlank() && imdb.isNotBlank() && (synopsis.isBlank() || poster.isBlank())) {
            val extra = optional("https://www.omdbapi.com/?i=$imdb&apikey=$omdb")
            synopsis = synopsis.ifBlank { extra.text("Plot").removePrefix("N/A") }
            poster = poster.ifBlank { extra.text("Poster").removePrefix("N/A") }
        }
        val posters = TitleLanguage.entries.associateWith { language ->
            cover(language.tag.substringBefore('-')).ifBlank { neutral }.ifBlank { poster }
        }
        work.copy(titles = work.titles + (TitleLanguage.ENGLISH to englishTitle), posters = posters,
            synopsis = synopsis.ifBlank { translated("en") }, poster = poster, tags = tags,
            imdb = imdb, ended = json.text("status") in setOf("Ended", "Canceled"), episodes = episodes)
    }

    // The parent entry scopes the series. Both providers use the same regular season/episode slots.
    private fun episodeKey(season: Int, number: Int) = "ep_" + season + number.toString().padStart(6, '0')

    private suspend fun seasons(path: String, json: JSONObject, force: Boolean) = coroutineScope {
        val seasons = json.items("seasons").filter { it.optInt("season_number") > 0 }
        seasons.map { season ->
            async {
                val number = season.getInt("season_number")
                val current = number == seasons.last().optInt("season_number") ||
                    number == json.optJSONObject("last_episode_to_air")?.optInt("season_number")
                val raw = fetch(TMDB + "$path/season/$number?language=pt-BR", if (current) DAY else DAY * 30, current && force)
                JSONObject(raw).items("episodes").map {
                    val index = it.getInt("episode_number")
                    Episode(episodeKey(number, index), number, index, it.text("air_date"), it.text("name"))
                }
            }
        }.awaitAll().flatten().sortedWith(compareBy(Episode::season, Episode::number))
    }
}
