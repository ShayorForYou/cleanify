package com.shayor.cleanify.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shayor.cleanify.data.Shelf

sealed interface Screen {
    data object Home : Screen
    data object Junk : Screen
    data class Files(val shelf: Shelf, val focusSearch: Boolean = false) : Screen
    data object Duplicates : Screen
    data object Similar : Screen
    data class Apps(val about: AppsAbout = AppsAbout.Size) : Screen
    data object Storage : Screen
    data object Activity : Screen
    data object Bin : Screen
}

/** What the list of apps starts out sorted by. */
enum class AppsAbout { Size, Unused, Cache }

/** A screen at a position in the stack; [key] keeps saved state apart when the same screen appears twice. */
data class Destination(val screen: Screen, val depth: Int, val key: Int)

class Navigator {
    private var nextKey = 1
    var stack by mutableStateOf(listOf(Destination(Screen.Home, 0, 0)))
        private set

    val top get() = stack.last()
    val previous get() = stack.getOrNull(stack.size - 2)

    fun open(screen: Screen) {
        if (top.screen == screen) return // a double tap must not stack the same screen twice
        stack = stack + Destination(screen, stack.size, nextKey++)
    }

    fun back() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }
}
