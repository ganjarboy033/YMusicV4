package io.ymusic.android

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kruzenlab.bagja.ui.components.BagjaMixToolsEqualizerSection
import io.ymusic.ui.AppGraph

/** MixTools (Speed FX, Reverb Pad XY, 8D) di bawah Equalizer. Dipasang lewat LocalEqualizerExtras. */
internal val MixToolsEqualizerExtras: @Composable (AppGraph) -> Unit = { graph ->
    BagjaMixToolsEqualizerSection(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        onSpeedChange = { percent, keepPitch ->
            val rate = (percent / 100f).coerceIn(0.6f, 1.4f)
            graph.player.speed = rate
            graph.player.setPitch(if (keepPitch) 1f else rate)
        },
    )
}
