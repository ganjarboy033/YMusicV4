/**
 * Author: kruzenlab.bagja
 * MixTools / 8D Audio Module — YMusic Equalizer bottom integration
 * Package: com.kruzenlab.bagja
 *
 * Section ini ditempel di bawah EqualizerFxSheet (layout bawah equalizer).
 * Bekerja untuk:
 * - Lagu lokal / offline
 * - Stream YouTube / video online (state tersimpan, efek diterapkan saat audio di-render / offline cache)
 */

package com.kruzenlab.bagja.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.kruzenlab.bagja.audio.BagjaMixerRepository
import com.kruzenlab.bagja.audio.BUILTIN_PRESETS
import kotlin.math.roundToInt

/**
 * Dipanggil dari bawah EqualizerFxSheet.
 * Contoh integrasi di EqualizerSheet.kt:
 *
 *   // ... existing EQ faders & knobs ...
 *   BagjaMixToolsEqualizerSection(
 *       modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
 *       onSpeedChange = { percent, keepPitch ->
 *           // opsional: bridge ke player.setPlaybackSpeed(percent / 100f)
 *       },
 *   )
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BagjaMixToolsEqualizerSection(
    modifier: Modifier = Modifier,
    onSpeedChange: ((percent: Int, keepPitch: Boolean) -> Unit)? = null,
    onReverbChange: ((enabled: Boolean, wet: Float, room: Float) -> Unit)? = null,
    onEightDToggle: ((enabled: Boolean) -> Unit)? = null,
) {
    val fx by BagjaMixerRepository.mixToolsFx.collectAsState()
    val mixer by BagjaMixerRepository.settings.collectAsState()
    val activePreset by BagjaMixerRepository.activePresetId.collectAsState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "MixTools by kruzenlab.bagja",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )

        // ——— Speed FX ———
        Text("Speed FX (Tempo & Pitch)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "${fx.speedPercent}% • ${fx.modeLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Kunci Nada", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(6.dp))
            Switch(
                checked = fx.keepPitch,
                onCheckedChange = {
                    BagjaMixerRepository.updateMixToolsSpeed(fx.speedPercent, it)
                    onSpeedChange?.invoke(fx.speedPercent, it)
                },
            )
        }
        Slider(
            value = fx.speedPercent.toFloat(),
            onValueChange = {
                val p = it.roundToInt()
                BagjaMixerRepository.updateMixToolsSpeed(p, fx.keepPitch)
                onSpeedChange?.invoke(p, fx.keepPitch)
            },
            valueRange = 60f..140f,
            modifier = Modifier.testTag("bagja_mixtools_speed_slider"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(82 to "Slowed", 100 to "Normal", 125 to "SpeedUp").forEach { (pct, lbl) ->
                FilterChip(
                    selected = kotlin.math.abs(fx.speedPercent - pct) <= 2,
                    onClick = {
                        BagjaMixerRepository.updateMixToolsSpeed(pct, fx.keepPitch)
                        onSpeedChange?.invoke(pct, fx.keepPitch)
                    },
                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // ——— Reverb XY Pad ———
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Reverb FX • Pad XY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (fx.reverbEnabled)
                        "Aktif • Wet ${(fx.reverbWet * 100).toInt()}% • Ruang ${(fx.reverbRoomSize * 100).toInt()}%"
                    else
                        "Nonaktif — geser pad atau sakelar",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = fx.reverbEnabled,
                onCheckedChange = {
                    BagjaMixerRepository.updateMixToolsReverb(enabled = it)
                    onReverbChange?.invoke(it, fx.reverbWet, fx.reverbRoomSize)
                },
                modifier = Modifier.testTag("bagja_mixtools_reverb_switch"),
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .testTag("bagja_mixtools_xy_pad")
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val wet = (offset.x / size.width).coerceIn(0f, 1f)
                        val room = (1f - offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        BagjaMixerRepository.updateMixToolsReverb(enabled = true, wet = wet, roomSize = room)
                        onReverbChange?.invoke(true, wet, room)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        val wet = (change.position.x / size.width).coerceIn(0f, 1f)
                        val room = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        BagjaMixerRepository.updateMixToolsReverb(enabled = true, wet = wet, roomSize = room)
                        onReverbChange?.invoke(true, wet, room)
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val primary = Color(0xFF7C4DFF)
                val secondary = Color(0xFF90A4AE)
                // grid
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                drawLine(secondary.copy(alpha = 0.35f), Offset(w / 2, 0f), Offset(w / 2, h), pathEffect = dash)
                drawLine(secondary.copy(alpha = 0.35f), Offset(0f, h / 2), Offset(w, h / 2), pathEffect = dash)
                // puck
                val px = fx.reverbWet.coerceIn(0f, 1f) * w
                val py = (1f - fx.reverbRoomSize.coerceIn(0f, 1f)) * h
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(primary.copy(alpha = if (fx.reverbEnabled) 0.42f else 0.14f), Color.Transparent),
                        center = Offset(px, py),
                        radius = 48f,
                    ),
                    radius = 48f,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = if (fx.reverbEnabled) primary else secondary,
                    radius = 12f,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = 12f,
                    center = Offset(px, py),
                    style = Stroke(width = 2.5f),
                )
            }
            Text("Luas", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopCenter).padding(6.dp))
            Text("Rapat", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp))
            Text("Dry", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterStart).padding(8.dp))
            Text("Wet", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterEnd).padding(8.dp))
        }

        // ——— 8D presets ———
        Text("8D Audio Preset", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Aktifkan 8D", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = mixer.enabled,
                onCheckedChange = {
                    BagjaMixerRepository.setEightDEnabled(it)
                    onEightDToggle?.invoke(it)
                },
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BUILTIN_PRESETS.forEach { preset ->
                FilterChip(
                    selected = activePreset == preset.id,
                    onClick = {
                        BagjaMixerRepository.applyPresetById(preset.id)
                        onEightDToggle?.invoke(true)
                    },
                    label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}
