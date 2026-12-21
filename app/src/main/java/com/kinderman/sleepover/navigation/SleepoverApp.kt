package com.kinderman.sleepover.navigation

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.kinderman.sleepover.core.designsystem.theme.SleepoverTheme
import com.kinderman.sleepover.feature.home.navigation.*
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(KoinExperimentalAPI::class)
@Composable
internal fun SleepoverApp() {
    val root = rememberNavBackStack(HomeRoute)
    val stacks = listOf("Juntas", "Descobrir", "Meu canto", "Conta").associateWith { name ->
        key(name) { rememberNavBackStack(Tab(name)) }
    }
    var active by rememberSaveable { mutableStateOf("Juntas") }
    val navigation = remember(stacks.values.first()) {
        object : JournalNavigation {
            override val tab get() = active
            override val detail get() = stacks.getValue(active).lastOrNull() as? Detail
            override fun select(name: String) {
                if (name == active) close()
                active = name
            }
            override fun open(detail: Detail) {
                close()
                stacks.getValue(active).add(detail)
            }
            override fun close() {
                val stack = stacks.getValue(active)
                if (stack.size > 1) stack.removeAt(1)
            }
            override fun reset() {
                stacks.values.forEach { if (it.size > 1) it.removeAt(1) }
                active = "Juntas"
            }
        }
    }
    SleepoverTheme {
        CompositionLocalProvider(LocalJournal provides navigation) {
            NavDisplay(backStack = root, entryProvider = koinEntryProvider<NavKey>())
        }
    }
}
