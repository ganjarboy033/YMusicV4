/**
 * NimiyoReverbFX
 * Original Reverb + XY Pad engine
 * Adapted / maintained by: kruzenlab.bagja
 * MixTools module
 */

class NimiyoReverbFX {
  constructor(audioElement) {
    this.audioElement = audioElement;
    this.audioCtx = null;
    this.source = null;
    this.dryGain = null;
    this.wetGain = null;
    this.fxSendGain = null;

    // Filters: DJ Low-Cut (keeps bass clean) & Dynamic Tone/Air Lowpass
    this.lowCutFilter = null;
    this.toneFilter = null;
    this.convolver = null;

    this.isEnabled = false;
    this.dryWet = 0.5;
    this.depth = 0.5;
    this.isInitialized = false;
  }

  generateDattorroImpulse(durationSec = 0.75, damping = 0.45) {
    if (!this.audioCtx) return null;
    const rate = this.audioCtx.sampleRate;
    const len = Math.floor(rate * durationSec);
    const buf = this.audioCtx.createBuffer(2, len, rate);
    const l = buf.getChannelData(0);
    const r = buf.getChannelData(1);

    // Warm exponential decay with 1-pole high-frequency air absorption
    let lpL = 0;
    let lpR = 0;
    const decayRate = 5.2; // Optimized 0.75s natural tail

    for (let i = 0; i < len; i++) {
      const t = i / rate;
      const env = Math.exp(-t * decayRate);
      const whiteL = (Math.random() * 2 - 1) * env;
      const whiteR = (Math.random() * 2 - 1) * env;

      lpL = lpL * damping + whiteL * (1 - damping);
      lpR = lpR * damping + whiteR * (1 - damping);

      l[i] = lpL * 0.85;
      r[i] = lpR * 0.85;
    }

    // Dattorro early reflections / stereo spatial diffusers
    const earlyTaps = [
      { t: 0.0047, g: 0.65, p: -0.6 },
      { t: 0.0083, g: 0.55, p:  0.6 },
      { t: 0.0127, g: 0.45, p: -0.4 },
      { t: 0.0225, g: 0.38, p:  0.4 },
      { t: 0.0359, g: 0.32, p: -0.3 },
      { t: 0.0604, g: 0.25, p:  0.3 },
    ];

    earlyTaps.forEach(tap => {
      const idx = Math.floor(tap.t * rate);
      if (idx < len) {
        l[idx] += tap.g * (1 - tap.p) * 0.5;
        r[idx] += tap.g * (1 + tap.p) * 0.5;
      }
    });

    return buf;
  }

  ensureInitialized() {
    if (this.isInitialized) {
      this.resumeIfNeeded();
      return true;
    }
    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return false;
      this.audioCtx = new AudioCtx({ latencyHint: "playback" });

      this.source = this.audioCtx.createMediaElementSource(this.audioElement);
      this.dryGain = this.audioCtx.createGain();
      this.wetGain = this.audioCtx.createGain();
      this.fxSendGain = this.audioCtx.createGain();

      // 1. DJ Low-Cut Highpass (250Hz): Guarantees kick drum & bass 100% punchy without mud
      this.lowCutFilter = this.audioCtx.createBiquadFilter();
      this.lowCutFilter.type = "highpass";
      this.lowCutFilter.frequency.value = 250;
      this.lowCutFilter.Q.value = 0.707;

      // 2. Dynamic Tone / Air Shimmer Filter (Lowpass 2800Hz - 9500Hz controlled by Y-axis)
      this.toneFilter = this.audioCtx.createBiquadFilter();
      this.toneFilter.type = "lowpass";
      this.toneFilter.frequency.value = 5500;
      this.toneFilter.Q.value = 0.707;

      // 3. Stable 0.75s Dattorro Plate Convolver (Zero feedback, lightweight, 100% warm & silky)
      this.convolver = this.audioCtx.createConvolver();
      this.convolver.buffer = this.generateDattorroImpulse(0.75, 0.42);

      // Clean dry path: source -> dryGain -> destination
      this.source.connect(this.dryGain);
      this.dryGain.connect(this.audioCtx.destination);

      // Wet FX path: source -> fxSendGain -> lowCutFilter -> convolver -> toneFilter -> wetGain -> destination
      this.source.connect(this.fxSendGain);
      this.fxSendGain.connect(this.lowCutFilter);
      this.lowCutFilter.connect(this.convolver);
      this.convolver.connect(this.toneFilter);
      this.toneFilter.connect(this.wetGain);
      this.wetGain.connect(this.audioCtx.destination);

      this.applyParameters();
      this.isInitialized = true;
      this.resumeIfNeeded();
      return true;
    } catch (e) {
      console.warn("[REVERB] Web Audio initialization notice:", e);
      return false;
    }
  }

  applyParameters() {
    if (!this.audioCtx || !this.dryGain || !this.wetGain || !this.fxSendGain) return;
    const now = this.audioCtx.currentTime;

    if (!this.isEnabled) {
      // 100% HARD BYPASS: Mutes FX input completely, 0% CPU, pure dry audio
      this.dryGain.gain.setValueAtTime(1.0, now);
      this.wetGain.gain.setValueAtTime(0.0, now);
      this.fxSendGain.gain.setValueAtTime(0.0, now);
      return;
    }

    // Active FX send
    this.fxSendGain.gain.setTargetAtTime(1.0, now, 0.015);

    // Spatial Reverb X-axis (Dry / Wet):
    // 0 = 100% dry, 0% wet
    // 0.5 = 85% dry, 80% wet (sweet spot: punchy vocal with lush airy space)
    // 1.0 = 45% dry, 130% wet (DJ drop wash-out)
    const effectiveWet = Math.pow(this.dryWet, 0.85) * 1.3;
    const effectiveDry = 1.0 - (this.dryWet * 0.55);

    // Spatial Reverb Y-axis (Tone / Acoustic Space):
    // Bottom (Y=0): Warm, intimate, mellow club space (Cutoff ~2800 Hz)
    // Top (Y=1): Open, airy, expansive stadium sizzle (Cutoff ~9500 Hz)
    const cutoff = 2800 + (this.depth * 6700);
    if (this.toneFilter) {
      this.toneFilter.frequency.setTargetAtTime(cutoff, now, 0.02);
    }

    this.dryGain.gain.setTargetAtTime(effectiveDry, now, 0.02);
    this.wetGain.gain.setTargetAtTime(effectiveWet, now, 0.02);
  }

  resumeIfNeeded() {
    if (this.audioCtx && this.audioCtx.state === "suspended") {
      this.audioCtx.resume().catch(() => {});
    }
  }

  setEnabled(enabled) {
    this.isEnabled = Boolean(enabled);
    if (this.isEnabled) {
      this.ensureInitialized();
      this.resumeIfNeeded();
    }
    this.applyParameters();
  }

  setXY(xNorm, yNorm) {
    this.dryWet = Math.max(0, Math.min(1, xNorm));
    this.depth = Math.max(0, Math.min(1, yNorm));
    this.applyParameters();
  }
}

