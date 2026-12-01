package io.ymusic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Slot opsional di bawah knob Bass/Virtualizer pada EqualizerFxSheet.
 * Shell platform (androidApp) mengisinya dengan MixTools; default null = tidak ada.
 */
val LocalEqualizerExtras = staticCompositionLocalOf<(@Composable (AppGraph) -> Unit)?> { null }
