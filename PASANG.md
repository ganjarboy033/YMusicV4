# MixTools v2 — cara pasang (hanya file yang berubah)

Struktur folder = struktur repo. Upload/timpa persis di path yang sama.

## Hapus dulu kalau sebelumnya sudah upload zip SLIM
- commonUi/src/commonMain/kotlin/com/kruzenlab/   (seluruh folder)
- androidApp/src/main/kotlin/com/kruzenlab/bagja/audio/   (folder audio saja)

## File BARU
- player/src/androidMain/kotlin/com/kruzenlab/bagja/audio/*.kt   (10 file engine + NimiyoReverbProcessor.kt)
- androidApp/src/main/kotlin/com/kruzenlab/bagja/ui/components/*.kt   (3 file UI)
- androidApp/src/main/kotlin/io/ymusic/android/MixToolsEqualizerSlot.kt
- commonUi/src/commonMain/kotlin/io/ymusic/ui/EqualizerExtras.kt
- androidApp/src/main/assets/mixtools/NimiyoReverbFX.js   (referensi)
- .github/workflows/android-mixtools.yml   (JDK 21)

## File LAMA yang diubah (timpa)
- commonUi/.../io/ymusic/ui/EqualizerSheet.kt   (+2 baris: slot MixTools)
- androidApp/.../io/ymusic/android/MainActivity.kt   (+import, +CompositionLocalProvider)
- player/.../io/ymusic/player/AndroidLocalPlayer.kt   (pasang BagjaMixerProcessor)
- player/.../media3/AudioFxProcessor.kt   (chain terima processor tambahan)
- player/build.gradle.kts   (+ androidx.core-ktx)

## Cara kerja
- Speed FX: langsung ke player.speed / setPitch (jalan live).
- 8D: BagjaMixerProcessor di rantai audio ExoPlayer (setelah AudioFxProcessor).
- Reverb Pad XY: NimiyoReverbProcessor.kt = port Kotlin dari NimiyoReverbFX.js (HP 250Hz -> plate 0.75s -> LP 2800-9500Hz; X=dry/wet, Y=tone). Reverb bawaan engine Bagja dimatikan agar tidak dobel.
- NimiyoReverbFX.js asli (Web Audio) tidak bisa jalan di ExoPlayer, jadi hanya disimpan sebagai referensi.
- UI muncul di bawah knob Bass/Virtualizer di sheet Equalizer (Android saja).
- Belum dikompilasi di sini. Kalau CI error, kirim log-nya.
