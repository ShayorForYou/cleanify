package com.shayor.cleanify.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.ui.kit.Backdrop
import com.shayor.cleanify.ui.kit.LocalWide
import com.shayor.cleanify.ui.kit.Moods
import com.shayor.cleanify.ui.kit.Motion
import com.shayor.cleanify.ui.kit.ThemeHost
import com.shayor.cleanify.ui.kit.ThemeMode
import com.shayor.cleanify.ui.kit.isWide
import com.shayor.cleanify.ui.screens.ActivityScreen
import com.shayor.cleanify.ui.screens.AppsScreen
import com.shayor.cleanify.ui.screens.BinScreen
import com.shayor.cleanify.ui.screens.CleaningScene
import com.shayor.cleanify.ui.screens.ConfirmSheet
import com.shayor.cleanify.ui.screens.DuplicatesScreen
import com.shayor.cleanify.ui.screens.FilesScreen
import com.shayor.cleanify.ui.screens.HomeScreen
import com.shayor.cleanify.ui.screens.JunkScreen
import com.shayor.cleanify.ui.screens.SimilarScreen
import com.shayor.cleanify.ui.screens.StorageScreen
import com.shayor.cleanify.ui.screens.WelcomeScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }
private val LocalPage = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Icons marked with the same key fly between screens. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.shared(key: String): Modifier {
    val scope = LocalShared.current ?: return this
    val page = LocalPage.current ?: return this
    return with(scope) {
        this@shared.sharedElement(
            rememberSharedContentState(key), page,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.82f, stiffness = 300f) },
        )
    }
}

@Composable
fun CleanifyApp(model: CleanViewModel, theme: () -> ThemeMode, onTheme: (ThemeMode) -> Unit) = ThemeHost(theme, onTheme) {
    val window = LocalWindowInfo.current.containerSize
    val wide = with(LocalDensity.current) { isWide(window.width.toDp(), window.height.toDp()) }
    CompositionLocalProvider(LocalWide provides wide) {
        Box(Modifier.fillMaxSize()) {
            Screens(model)
            ConfirmSheet(model)
            CleaningScene(model)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalTransitionApi::class)
@Composable
private fun Screens(model: CleanViewModel) {
    val navigator = model.navigator
    val top = navigator.top
    val seek = remember { SeekableTransitionState(top) }
    val transition = rememberTransition(seek, label = "screens")
    val saved = rememberSaveableStateHolder()
    var gesture by remember { mutableStateOf(false) }

    PredictiveBackHandler(enabled = navigator.stack.size > 1) { events ->
        val target = navigator.previous ?: return@PredictiveBackHandler
        try {
            events.collect {
                gesture = true
                seek.seekTo(it.progress * 0.6f, target)
            }
            navigator.back()
        } catch (e: CancellationException) {
            throw e
        } finally {
            gesture = false
        }
    }
    LaunchedEffect(top, gesture) {
        if (gesture) return@LaunchedEffect
        if (seek.currentState != top) {
            seek.animateTo(top)
        } else if (seek.targetState != top) {
            // The back swipe was abandoned: run the preview backwards to where it started.
            animate(seek.fraction, 0f, animationSpec = tween(220, easing = Motion.Out)) { value, _ ->
                launch { if (value > 0f) seek.seekTo(value) else seek.snapTo(top) }
            }
        }
    }
    // Forget the saved state of screens that have been closed.
    val known = remember { mutableSetOf<Int>() }
    LaunchedEffect(transition.currentState) {
        val open = navigator.stack.map { it.key }.toSet()
        (known - open).forEach(saved::removeState)
        known.clear()
        known += open
    }

    val mood = when (transition.targetState.screen) {
        Screen.Home -> Moods.Home
        is Screen.Files, is Screen.Apps, Screen.Duplicates, Screen.Similar, Screen.Bin -> Moods.Browse
        Screen.Storage -> Moods.Storage
        Screen.Junk, Screen.Activity -> Moods.Activity
    }
    Box(Modifier.fillMaxSize()) {
        Backdrop(mood, model.scanning)
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalShared provides this) {
                transition.AnimatedContent(
                    contentKey = { it.key },
                    transitionSpec = {
                        val forward = targetState.depth >= initialState.depth
                        val enter = fadeIn(tween(340, 70)) + scaleIn(tween(480, easing = Motion.Out), if (forward) 0.93f else 1.05f)
                        val exit = fadeOut(tween(170)) + scaleOut(tween(480, easing = Motion.Out), if (forward) 1.05f else 0.93f)
                        enter togetherWith exit using null
                    },
                ) { destination ->
                    CompositionLocalProvider(LocalPage provides this) {
                        saved.SaveableStateProvider(destination.key) {
                            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = if (LocalWide.current) 1080.dp else 520.dp).fillMaxWidth().fillMaxHeight()) {
                                    Page(destination.screen, model)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Page(screen: Screen, model: CleanViewModel) {
    val open = remember(model) { model.navigator::open }
    val back = remember(model) { model.navigator::back }
    when (screen) {
        Screen.Home -> AnimatedContent(model.access.files, transitionSpec = {
            (fadeIn(tween(420, 80)) + scaleIn(tween(560, easing = Motion.Out), 0.94f)) togetherWith fadeOut(tween(200))
        }, label = "access") { ready -> if (ready) HomeScreen(model, open) else WelcomeScreen(model) }
        Screen.Junk -> JunkScreen(model, open, back)
        is Screen.Files -> FilesScreen(model, screen.shelf, screen.focusSearch, back)
        Screen.Duplicates -> DuplicatesScreen(model, back)
        Screen.Similar -> SimilarScreen(model, back)
        is Screen.Apps -> AppsScreen(model, screen.about, back)
        Screen.Storage -> StorageScreen(model, open, back)
        Screen.Activity -> ActivityScreen(model, back)
        Screen.Bin -> BinScreen(model, back)
    }
}
