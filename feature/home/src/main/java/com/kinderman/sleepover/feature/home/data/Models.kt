package com.kinderman.sleepover.feature.home.data

import java.time.LocalDate

enum class TitleLanguage(val tag: String) {
    PORTUGUESE("pt-BR"), ENGLISH("en-US")
}

data class Profile(val id: String, val name: String, val photo: String)
data class Episode(val id: String, val season: Int, val number: Int, val date: String, val name: String) {
    val label get() = "T$season E$number"
}

data class Work(
    val id: String,
    val title: String,
    val year: String,
    val poster: String,
    val synopsis: String,
    val genres: List<Int>,
    val tags: List<String> = emptyList(),
    val ended: Boolean = false,
    val episodes: List<Episode> = emptyList(),
    val imdb: String = "",
    val titles: Map<TitleLanguage, String> = emptyMap(),
    val posters: Map<TitleLanguage, String> = emptyMap(),
) {
    fun titleFor(language: TitleLanguage) = titles[language] ?: title
    fun localized(language: TitleLanguage) = copy(title = titleFor(language), poster = posters[language] ?: poster)
    val series get() = id.startsWith("tv_")
    val type get() = if (series) "Série" else "Filme"
}

data class Entry(
    val id: String,
    val persona: String,
    val work: Work,
    val seen: Set<String> = emptySet(),
    val caught: String = "",
)

enum class Status(val label: String) {
    SAVED("Quero ver"), ACTIVE("Assistindo"), WAITING("Aguardando"), DONE("Visto")
}

data class Progress(val status: Status, val next: Episode?, val fresh: Boolean, val released: List<Episode>)

fun Entry.progress(today: LocalDate = LocalDate.now()): Progress {
    val released = work.episodes.filter { it.date.isNotEmpty() && it.date <= today.toString() }
    val pending = released.filterNot { it.id in seen }
    val status = when {
        seen.isEmpty() -> Status.SAVED
        !work.series -> Status.DONE
        pending.isNotEmpty() -> Status.ACTIVE
        work.ended && released.size == work.episodes.size && released.isNotEmpty() -> Status.DONE
        else -> Status.WAITING
    }
    return Progress(status, pending.firstOrNull(), caught.isNotEmpty() && pending.any { it.date > caught }, released)
}

val genreNames = mapOf(
    28 to "Ação", 12 to "Aventura", 16 to "Animação", 35 to "Comédia", 80 to "Crime",
    99 to "Documentário", 18 to "Drama", 10751 to "Família", 14 to "Fantasia", 36 to "História",
    27 to "Terror", 10402 to "Música", 9648 to "Mistério", 10749 to "Romance",
    878 to "Ficção científica", 53 to "Suspense", 10752 to "Guerra", 37 to "Faroeste",
    10759 to "Ação e aventura", 10765 to "Ficção e fantasia", 10762 to "Infantil",
    10764 to "Reality", 10768 to "Guerra e política"
)
