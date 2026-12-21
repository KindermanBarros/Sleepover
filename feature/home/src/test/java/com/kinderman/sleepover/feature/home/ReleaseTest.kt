package com.kinderman.sleepover.feature.home

import com.kinderman.sleepover.feature.home.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReleaseTest {
    @Test fun newSeasonReopensOnlyAfterRelease() {
        val episodes = listOf(
            Episode("ep_1", 1, 1, "2025-01-01", "Início"),
            Episode("ep_2", 2, 1, "2026-05-20", "Volta")
        )
        val series = Work("tv_1", "Série", "2025", "", "", emptyList(), episodes = episodes)
        val entry = Entry("a", "cobi", series, setOf("ep_1"), "2025-02-01")
        val before = entry.progress(LocalDate.parse("2026-05-19"))
        assertEquals(Status.WAITING, before.status)
        assertFalse(before.fresh)
        val after = entry.progress(LocalDate.parse("2026-05-20"))
        assertEquals(Status.ACTIVE, after.status)
        assertTrue(after.fresh)
        assertEquals(episodes.last(), after.next)
        assertEquals(setOf("ep_1"), entry.seen)
        val caughtUp = entry.copy(seen = entry.seen + "ep_2")
        assertFalse(caughtUp.progress(LocalDate.parse("2026-05-21")).fresh)
    }
}
