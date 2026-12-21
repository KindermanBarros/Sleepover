package com.kinderman.sleepover.feature.home.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class Tab(val name: String) : NavKey

@Serializable
data class Detail(val summary: String, val entryId: String?) : NavKey

interface JournalNavigation {
    val tab: String
    val detail: Detail?
    fun select(name: String)
    fun open(detail: Detail)
    fun close()
    fun reset()
}

val LocalJournal = staticCompositionLocalOf<JournalNavigation> { error("Navegação ausente") }
