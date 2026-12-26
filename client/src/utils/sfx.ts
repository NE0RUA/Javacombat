// Studio-grade procedural Web Audio SFX & adaptive ambient BGM engine
// Zero external audio files, zero leaks, single AudioContext + stereo hall reverb + dynamics compressor.

export type BgmMood = 'explore' | 'battle'

const BGM_STORAGE_KEY = 'jc_bgm_enabled'

let ctx: AudioContext | null = null
let masterComp: DynamicsCompressorNode | null = null
let sfxBus: GainNode | null = null
let bgmBus: GainNode | null = null
let reverbNode: ConvolverNode | null = null
let reverbSend: GainNode | null = null
let noiseBuf: AudioBuffer | null = null

let sfxEnabled = true
let bgmEnabled = (() => {
  try {
    const v = localStorage.getItem(BGM_STORAGE_KEY)
    return v === null ? true : v === '1'
  } catch {
    return true
  }
})()

let currentMood: BgmMood = 'explore'
let bgmTimer: number | null = null
let bgmStep = 0
let bgmNextTime = 0
let unlockInstalled = false
let pageHidden = typeof document !== 'undefined' ? document.hidden : false

function ensureNoiseBuffer(c: AudioContext): AudioBuffer {
  if (noiseBuf) return noiseBuf
  const len = Math.floor(c.sampleRate * 1.0)
  const buf = c.createBuffer(1, len, c.sampleRate)
  const data = buf.getChannelData(0)
  for (let i = 0; i < len; i++) {
    data[i] = Math.random() * 2 - 1
  }
  noiseBuf = buf
  return buf
}

function createHallImpulse(c: AudioContext, durationSec = 1.85, decay = 2.6): AudioBuffer {
  const rate = c.sampleRate
  const len = Math.floor(rate * durationSec)
  const buf = c.createBuffer(2, len, rate)
  for (let ch = 0; ch < 2; ch++) {
    const data = buf.getChannelData(ch)
    let lp = 0
    for (let i = 0; i < len; i++) {
      const t = i / len
      const env = Math.pow(1 - t, decay)
      // Gentle pre-delay fade-in over first ~8ms to keep attacks clean
      const pre = i < rate * 0.008 ? i / (rate * 0.008) : 1
      const white = Math.random() * 2 - 1
      lp = lp * 0.72 + white * 0.28
      data[i] = lp * env * pre * 0.55
    }
  }
  return buf
}

function ensureGraph(): AudioContext | null {
  if (typeof window === 'undefined') return null
  if (!ctx) {
    const AudioCtx = window.AudioContext || (window as any).webkitAudioContext
    if (!AudioCtx) return null
    ctx = new AudioCtx()

    masterComp = ctx.createDynamicsCompressor()
    masterComp.threshold.setValueAtTime(-14, ctx.currentTime)
    masterComp.knee.setValueAtTime(18, ctx.currentTime)
    masterComp.ratio.setValueAtTime(4, ctx.currentTime)
    masterComp.attack.setValueAtTime(0.004, ctx.currentTime)
    masterComp.release.setValueAtTime(0.16, ctx.currentTime)
    masterComp.connect(ctx.destination)

    reverbNode = ctx.createConvolver()
    reverbNode.buffer = createHallImpulse(ctx, 1.85, 2.6)
    reverbSend = ctx.createGain()
    reverbSend.gain.setValueAtTime(0.30, ctx.currentTime)
    reverbSend.connect(reverbNode)
    reverbNode.connect(masterComp)

    sfxBus = ctx.createGain()
    sfxBus.gain.setValueAtTime(sfxEnabled ? 0.95 : 0.0001, ctx.currentTime)
    sfxBus.connect(masterComp)

    bgmBus = ctx.createGain()
    bgmBus.gain.setValueAtTime(sfxEnabled && bgmEnabled && !pageHidden ? 0.38 : 0.0001, ctx.currentTime)
    bgmBus.connect(masterComp)
    const bgmVerb = ctx.createGain()
    bgmVerb.gain.setValueAtTime(0.26, ctx.currentTime)
    bgmBus.connect(bgmVerb)
    bgmVerb.connect(reverbSend)
  }
  return ctx
}

function syncBusGains() {
  if (!ctx || !sfxBus || !bgmBus) return
  const t = ctx.currentTime
  sfxBus.gain.cancelScheduledValues(t)
  sfxBus.gain.setTargetAtTime(sfxEnabled ? 0.95 : 0.0001, t, 0.025)

  bgmBus.gain.cancelScheduledValues(t)
  const bgmTarget = sfxEnabled && bgmEnabled && !pageHidden ? 0.38 : 0.0001
  bgmBus.gain.setTargetAtTime(bgmTarget, t, 0.28)
}

function connectOut(node: AudioNode, wet = 0, bus: 'sfx' | 'bgm' = 'sfx') {
  const target = bus === 'bgm' ? bgmBus : sfxBus
  if (!ctx || !target) return
  node.connect(target)
  if (wet > 0 && reverbSend) {
    const wg = ctx.createGain()
    wg.gain.setValueAtTime(wet, ctx.currentTime)
    node.connect(wg)
    wg.connect(reverbSend)
  }
}

function withSfx(fn: (c: AudioContext) => void) {
  if (!sfxEnabled) return
  const c = ensureGraph()
  if (!c) return
  if (c.state === 'running') {
    fn(c)
  } else {
    c.resume()
      .then(() => {
        if (sfxEnabled && c.state === 'running') {
          fn(c)
          if (bgmEnabled && !pageHidden) startBgm()
        }
      })
      .catch(() => {})
  }
}

function installAutoUnlock() {
  if (unlockInstalled || typeof window === 'undefined') return
  unlockInstalled = true

  const unlock = () => {
    const c = ensureGraph()
    if (!c) return
    const go = () => {
      syncBusGains()
      if (sfxEnabled && bgmEnabled && !pageHidden) startBgm()
    }
    if (c.state === 'suspended') {
      c.resume().then(go).catch(() => {})
    } else {
      go()
    }
    window.removeEventListener('pointerdown', unlock, true)
    window.removeEventListener('keydown', unlock, true)
  }

  window.addEventListener('pointerdown', unlock, true)
  window.addEventListener('keydown', unlock, true)

  document.addEventListener('visibilitychange', () => {
    pageHidden = document.hidden
    syncBusGains()
    if (pageHidden) {
      stopBgmTimer()
    } else if (sfxEnabled && bgmEnabled && ctx && ctx.state === 'running') {
      startBgm()
    }
  })
}

installAutoUnlock()

// ----- Primitive synthesis helpers -----

function midiToHz(midi: number): number {
  return 440 * Math.pow(2, (midi - 69) / 12)
}

function envTone(
  c: AudioContext,
  opts: {
    freq: number
    endFreq?: number
    type?: OscillatorType
    gain: number
    attack?: number
    dur: number
    delay?: number
    wet?: number
    lpFreq?: number
    bus?: 'sfx' | 'bgm'
    detune?: number
  },
) {
  const t0 = c.currentTime + (opts.delay || 0)
  const atk = Math.max(0.002, opts.attack ?? 0.006)
  const osc = c.createOscillator()
  osc.type = opts.type || 'triangle'
  osc.frequency.setValueAtTime(Math.max(20, opts.freq), t0)
  if (opts.endFreq) {
    osc.frequency.exponentialRampToValueAtTime(Math.max(20, opts.endFreq), t0 + opts.dur)
  }
  if (opts.detune) {
    osc.detune.setValueAtTime(opts.detune, t0)
  }

  const g = c.createGain()
  g.gain.setValueAtTime(0.0001, t0)
  g.gain.linearRampToValueAtTime(Math.max(0.0002, opts.gain), t0 + atk)
  g.gain.exponentialRampToValueAtTime(0.0001, t0 + Math.max(atk + 0.01, opts.dur))

  if (opts.lpFreq) {
    const flt = c.createBiquadFilter()
    flt.type = 'lowpass'
    flt.frequency.setValueAtTime(opts.lpFreq, t0)
    osc.connect(flt)
    flt.connect(g)
  } else {
    osc.connect(g)
  }

  connectOut(g, opts.wet ?? 0, opts.bus || 'sfx')
  osc.start(t0)
  osc.stop(t0 + opts.dur + 0.04)
}

function noiseBurst(
  c: AudioContext,
  opts: {
    filterType: BiquadFilterType
    freq: number
    endFreq?: number
    q?: number
    gain: number
    attack?: number
    dur: number
    delay?: number
    wet?: number
    bus?: 'sfx' | 'bgm'
  },
) {
  const t0 = c.currentTime + (opts.delay || 0)
  const atk = Math.max(0.002, opts.attack ?? 0.004)
  const src = c.createBufferSource()
  src.buffer = ensureNoiseBuffer(c)
  src.loop = true

  const flt = c.createBiquadFilter()
  flt.type = opts.filterType
  flt.Q.setValueAtTime(opts.q ?? 1.4, t0)
  flt.frequency.setValueAtTime(Math.max(40, opts.freq), t0)
  if (opts.endFreq) {
    flt.frequency.exponentialRampToValueAtTime(Math.max(40, opts.endFreq), t0 + opts.dur)
  }

  const g = c.createGain()
  g.gain.setValueAtTime(0.0001, t0)
  g.gain.linearRampToValueAtTime(Math.max(0.0002, opts.gain), t0 + atk)
  g.gain.exponentialRampToValueAtTime(0.0001, t0 + Math.max(atk + 0.01, opts.dur))

  src.connect(flt)
  flt.connect(g)
  connectOut(g, opts.wet ?? 0, opts.bus || 'sfx')
  src.start(t0)
  src.stop(t0 + opts.dur + 0.04)
}

// ----- Adaptive procedural BGM scheduler -----

interface ChordDef {
  pad: number[]
  arp: number[]
  bass: number
}

// Explore theme: serene warm major/add9 study-adventure harmony (68 BPM)
const EXPLORE_CHORDS: ChordDef[] = [
  { pad: [48, 55, 59, 62, 64], arp: [60, 64, 67, 71, 74, 71, 67, 64], bass: 36 }, // Cmaj9
  { pad: [45, 52, 55, 59, 60], arp: [57, 60, 64, 67, 71, 67, 64, 60], bass: 33 }, // Am9
  { pad: [41, 48, 52, 55, 57], arp: [53, 57, 60, 64, 67, 64, 60, 57], bass: 41 }, // Fmaj7
  { pad: [43, 50, 52, 55, 59], arp: [55, 59, 62, 67, 69, 67, 62, 59], bass: 43 }, // G6
  { pad: [40, 47, 50, 54, 55], arp: [52, 55, 59, 62, 66, 62, 59, 55], bass: 40 }, // Em9
  { pad: [45, 52, 55, 60, 64], arp: [57, 60, 64, 67, 72, 67, 64, 60], bass: 33 }, // Am7
  { pad: [38, 45, 48, 52, 53], arp: [50, 53, 57, 60, 64, 60, 57, 53], bass: 38 }, // Dm9
  { pad: [43, 48, 53, 57, 62], arp: [55, 57, 60, 62, 67, 62, 60, 57], bass: 43 }, // G13sus4
]

// Battle theme: focused Dorian adventure drive (92 BPM)
const BATTLE_CHORDS: ChordDef[] = [
  { pad: [50, 57, 60, 64, 65], arp: [62, 65, 69, 72, 76, 72, 69, 65], bass: 38 }, // Dm9
  { pad: [46, 53, 57, 62, 65], arp: [58, 62, 65, 69, 74, 69, 65, 62], bass: 34 }, // Bbmaj7
  { pad: [48, 55, 57, 60, 64], arp: [60, 64, 67, 69, 72, 69, 67, 64], bass: 36 }, // C6
  { pad: [45, 52, 55, 60, 64], arp: [57, 60, 64, 67, 72, 67, 64, 60], bass: 33 }, // Am7
  { pad: [43, 50, 53, 57, 58], arp: [55, 58, 62, 65, 69, 65, 62, 58], bass: 43 }, // Gm9
  { pad: [50, 53, 57, 60, 62], arp: [62, 65, 69, 72, 74, 72, 69, 65], bass: 38 }, // Dm7
  { pad: [46, 53, 57, 62, 65], arp: [58, 62, 65, 69, 72, 69, 65, 62], bass: 34 }, // Bbmaj7
  { pad: [45, 50, 55, 57, 64], arp: [57, 62, 64, 67, 69, 67, 64, 62], bass: 33 }, // A7sus4
]

function scheduleBgmStep(c: AudioContext, stepIdx: number, when: number) {
  const isBattle = currentMood === 'battle'
  const bpm = isBattle ? 92 : 68
  const stepDur = 60 / bpm / 2 // eighth-note grid
  const barSteps = 8
  const barIdx = Math.floor(stepIdx / barSteps)
  const sub = stepIdx % barSteps
  const chords = isBattle ? BATTLE_CHORDS : EXPLORE_CHORDS
  const chord = chords[barIdx % chords.length]
  const delay = Math.max(0, when - c.currentTime)

  // Voice 1: Velvety ambient pad on bar downbeat
  if (sub === 0) {
    const padDur = stepDur * barSteps * 1.16
    for (const note of chord.pad) {
      const hz = midiToHz(note)
      envTone(c, {
        freq: hz,
        type: 'sine',
        gain: isBattle ? 0.042 : 0.052,
        attack: isBattle ? 0.55 : 0.90,
        dur: padDur,
        delay,
        lpFreq: 620,
        wet: 0.42,
        detune: -4,
        bus: 'bgm',
      })
      envTone(c, {
        freq: hz,
        type: 'triangle',
        gain: isBattle ? 0.022 : 0.026,
        attack: isBattle ? 0.65 : 1.0,
        dur: padDur,
        delay,
        lpFreq: 560,
        wet: 0.42,
        detune: 4,
        bus: 'bgm',
      })
    }
  }

  // Voice 2: Warm Rhodes / Celesta arpeggio pluck
  const playPluck = isBattle
    ? sub % 2 === 0 || sub === 7
    : sub === 0 || sub === 2 || sub === 4 || sub === 6
  if (playPluck) {
    const jitter = (Math.random() - 0.5) * 0.014
    const vel = (sub === 0 ? 1.0 : sub === 4 ? 0.88 : 0.72) * (0.92 + Math.random() * 0.14)
    const note = chord.arp[sub % chord.arp.length] + (isBattle && sub === 7 ? 12 : 0)
    const hz = midiToHz(note)
    const pluckDur = isBattle ? stepDur * 2.1 : stepDur * 3.1

    envTone(c, {
      freq: hz,
      type: 'sine',
      gain: (isBattle ? 0.075 : 0.068) * vel,
      attack: 0.008,
      dur: pluckDur,
      delay: Math.max(0, delay + jitter),
      lpFreq: 2200,
      wet: 0.48,
      bus: 'bgm',
    })
    envTone(c, {
      freq: hz * 2,
      type: 'triangle',
      gain: (isBattle ? 0.020 : 0.018) * vel,
      attack: 0.006,
      dur: pluckDur * 0.55,
      delay: Math.max(0, delay + jitter),
      lpFreq: 2200,
      wet: 0.45,
      bus: 'bgm',
    })
  }

  // Voice 3: Soft bass / marimba pulse (battle mood only)
  if (isBattle && (sub === 0 || sub === 3 || sub === 4 || sub === 6)) {
    const bassNote = sub === 4 ? chord.bass + 7 : chord.bass
    const accent = sub === 0 ? 1.0 : sub === 4 ? 0.82 : 0.65
    envTone(c, {
      freq: midiToHz(bassNote),
      type: 'triangle',
      gain: 0.10 * accent,
      attack: 0.010,
      dur: stepDur * 1.65,
      delay,
      lpFreq: 500,
      wet: 0.12,
      bus: 'bgm',
    })
  } else if (!isBattle && sub === 0) {
    // Subtle warm root anchor in explore mode
    envTone(c, {
      freq: midiToHz(chord.bass),
      type: 'sine',
      gain: 0.068,
      attack: 0.18,
      dur: stepDur * 6.5,
      delay,
      lpFreq: 320,
      wet: 0.22,
      bus: 'bgm',
    })
  }
}

function stopBgmTimer() {
  if (bgmTimer !== null) {
    window.clearInterval(bgmTimer)
    bgmTimer = null
  }
}

export function startBgm() {
  if (typeof window === 'undefined' || !sfxEnabled || !bgmEnabled || pageHidden) return
  const c = ensureGraph()
  if (!c || c.state !== 'running') return
  syncBusGains()
  if (bgmTimer !== null) return

  bgmNextTime = c.currentTime + 0.05
  const tick = () => {
    if (!ctx || ctx.state !== 'running' || !sfxEnabled || !bgmEnabled || pageHidden) {
      stopBgmTimer()
      return
    }
    const lookahead = 0.22
    const bpm = currentMood === 'battle' ? 92 : 68
    const stepDur = 60 / bpm / 2
    while (bgmNextTime < ctx.currentTime + lookahead) {
      scheduleBgmStep(ctx, bgmStep, bgmNextTime)
      bgmStep += 1
      bgmNextTime += stepDur
    }
  }
  tick()
  bgmTimer = window.setInterval(tick, 120)
}

export function stopBgm() {
  stopBgmTimer()
  syncBusGains()
}

export function setBgmMood(mood: BgmMood) {
  if (currentMood === mood) return
  currentMood = mood
  // Reset cleanly on next bar boundary feel when switching mood
  bgmStep = 0
  if (ctx && ctx.state === 'running') {
    bgmNextTime = Math.max(ctx.currentTime + 0.05, bgmNextTime)
  }
}

export function isBgmEnabled(): boolean {
  return bgmEnabled
}

export function setBgmEnabled(val: boolean) {
  bgmEnabled = val
  try {
    localStorage.setItem(BGM_STORAGE_KEY, val ? '1' : '0')
  } catch { /* ignore */ }
  syncBusGains()
  if (val && sfxEnabled && !pageHidden) {
    const c = ensureGraph()
    if (c) {
      if (c.state === 'running') startBgm()
      else c.resume().then(() => startBgm()).catch(() => {})
    }
  } else {
    stopBgmTimer()
  }
}

export function setSfxEnabled(val: boolean) {
  sfxEnabled = val
  syncBusGains()
  if (!val) {
    stopBgmTimer()
  } else if (bgmEnabled && !pageHidden && ctx && ctx.state === 'running') {
    startBgm()
  }
}

export function tryStartAudioOnBoot() {
  if (!sfxEnabled) return
  const c = ensureGraph()
  if (!c) return
  const start = () => {
    syncBusGains()
    if (bgmEnabled && !pageHidden) startBgm()
  }
  if (c.state === 'running') start()
  else c.resume().then(start).catch(() => {})
}

// ----- 18 Handcrafted Studio SFX -----

export const sfx = {
  // Tactile iOS glass-wood tap
  click: () => withSfx((c) => {
    envTone(c, { freq: 880, endFreq: 440, type: 'triangle', gain: 0.14, attack: 0.002, dur: 0.055, lpFreq: 3200, wet: 0.08 })
    noiseBurst(c, { filterType: 'bandpass', freq: 2400, q: 2.2, gain: 0.045, attack: 0.001, dur: 0.022 })
  }),

  // Delicate toggle/dot micro-tick
  tick: () => withSfx((c) => {
    envTone(c, { freq: 1320, endFreq: 980, type: 'sine', gain: 0.08, attack: 0.001, dur: 0.022 })
  }),

  // Airy warm dyad on modal/drawer open
  modalOpen: () => withSfx((c) => {
    envTone(c, { freq: midiToHz(72), type: 'sine', gain: 0.11, attack: 0.012, dur: 0.24, wet: 0.42 })
    envTone(c, { freq: midiToHz(79), type: 'triangle', gain: 0.09, attack: 0.018, dur: 0.28, delay: 0.045, lpFreq: 2600, wet: 0.48 })
    noiseBurst(c, { filterType: 'bandpass', freq: 900, endFreq: 2200, q: 1.0, gain: 0.028, attack: 0.015, dur: 0.18, wet: 0.35 })
  }),

  // Soft descending tuck on modal/drawer close
  modalClose: () => withSfx((c) => {
    envTone(c, { freq: midiToHz(79), endFreq: midiToHz(74), type: 'sine', gain: 0.09, attack: 0.006, dur: 0.15, wet: 0.22 })
    envTone(c, { freq: midiToHz(74), type: 'triangle', gain: 0.05, attack: 0.008, dur: 0.14, delay: 0.03, lpFreq: 1600, wet: 0.2 })
  }),

  // Silk/paper page flip + tiny spark
  pageTurn: () => withSfx((c) => {
    noiseBurst(c, { filterType: 'bandpass', freq: 1200, endFreq: 2800, q: 1.2, gain: 0.065, attack: 0.008, dur: 0.11, wet: 0.18 })
    envTone(c, { freq: midiToHz(81), type: 'sine', gain: 0.06, attack: 0.005, dur: 0.12, delay: 0.03, wet: 0.32 })
  }),

  // Apple Intelligence / HarmonyOS major-9th crystalline launch bloom
  splashChime: () => withSfx((c) => {
    const notes = [60, 67, 74, 76, 83] // C4 G4 D5 E5 B5
    notes.forEach((n, i) => {
      envTone(c, {
        freq: midiToHz(n),
        type: i % 2 === 0 ? 'sine' : 'triangle',
        gain: 0.10 - i * 0.01,
        attack: 0.025 + i * 0.012,
        dur: 1.15 - i * 0.08,
        delay: i * 0.055,
        lpFreq: 3800,
        wet: 0.65,
      })
    })
  }),

  // Bouncy 2D hero marimba hop
  step: () => withSfx((c) => {
    envTone(c, { freq: 310, endFreq: 520, type: 'triangle', gain: 0.12, attack: 0.003, dur: 0.085, lpFreq: 1800, wet: 0.1 })
    envTone(c, { freq: 620, type: 'sine', gain: 0.04, attack: 0.002, dur: 0.05 })
  }),

  // Cyber-crystal compile & run charge pulse
  compileRun: () => withSfx((c) => {
    envTone(c, { freq: 330, endFreq: 660, type: 'sine', gain: 0.11, attack: 0.01, dur: 0.18, wet: 0.25 })
    envTone(c, { freq: 495, endFreq: 990, type: 'triangle', gain: 0.06, attack: 0.012, dur: 0.16, delay: 0.03, lpFreq: 2800, wet: 0.3 })
  }),

  // Mystical upward harp glissando for spells & summons
  spell: () => withSfx((c) => {
    const notes = [74, 78, 81, 86, 88] // D5 F#5 A5 D6 E6
    notes.forEach((n, i) => {
      envTone(c, {
        freq: midiToHz(n),
        type: 'sine',
        gain: 0.11,
        attack: 0.006,
        dur: 0.36,
        delay: i * 0.045,
        wet: 0.58,
      })
      envTone(c, {
        freq: midiToHz(n) * 2,
        type: 'triangle',
        gain: 0.025,
        attack: 0.004,
        dur: 0.18,
        delay: i * 0.045,
        lpFreq: 4200,
        wet: 0.5,
      })
    })
  }),

  // Crisp blade slash + impact punch + steel glint
  attack: () => withSfx((c) => {
    noiseBurst(c, { filterType: 'bandpass', freq: 2600, endFreq: 680, q: 1.4, gain: 0.16, attack: 0.003, dur: 0.14, wet: 0.15 })
    envTone(c, { freq: 460, endFreq: 170, type: 'triangle', gain: 0.22, attack: 0.003, dur: 0.13, lpFreq: 1800 })
    envTone(c, { freq: 1240, endFreq: 920, type: 'sine', gain: 0.08, attack: 0.002, dur: 0.09, delay: 0.02, wet: 0.25 })
  }),

  // Heroic resonant triad crit + octave shimmer
  crit: () => withSfx((c) => {
    noiseBurst(c, { filterType: 'bandpass', freq: 3200, endFreq: 900, q: 1.5, gain: 0.16, attack: 0.002, dur: 0.16, wet: 0.25 })
    const triad = [523.25, 659.25, 783.99, 1046.5]
    triad.forEach((f, i) => {
      envTone(c, {
        freq: f,
        type: i === 3 ? 'sine' : 'triangle',
        gain: i === 3 ? 0.13 : 0.15,
        attack: 0.004,
        dur: i === 3 ? 0.42 : 0.26,
        delay: i * 0.04,
        lpFreq: 3600,
        wet: 0.48,
      })
    })
  }),

  // Crystalline shield shatter + ascending break chime
  shieldBreak: () => withSfx((c) => {
    noiseBurst(c, { filterType: 'bandpass', freq: 4200, endFreq: 1600, q: 3.0, gain: 0.14, attack: 0.002, dur: 0.22, wet: 0.42 })
    const notes = [76, 83, 88] // E5 B5 E6
    notes.forEach((n, i) => {
      envTone(c, { freq: midiToHz(n), type: 'triangle', gain: 0.14, attack: 0.003, dur: 0.26, delay: i * 0.045, wet: 0.5 })
    })
  }),

  // Cushioned sub drop + muted minor-2nd thud
  hurt: () => withSfx((c) => {
    envTone(c, { freq: 145, endFreq: 52, type: 'sine', gain: 0.28, attack: 0.004, dur: 0.22 })
    envTone(c, { freq: 196, endFreq: 132, type: 'triangle', gain: 0.13, attack: 0.005, dur: 0.16, lpFreq: 520 })
    envTone(c, { freq: 207, endFreq: 140, type: 'sawtooth', gain: 0.06, attack: 0.005, dur: 0.14, lpFreq: 420 })
  }),

  // Clean iOS double low-wood bonk
  error: () => withSfx((c) => {
    envTone(c, { freq: 280, endFreq: 240, type: 'triangle', gain: 0.18, attack: 0.003, dur: 0.095, lpFreq: 900 })
    envTone(c, { freq: 195, endFreq: 165, type: 'triangle', gain: 0.19, attack: 0.003, dur: 0.14, delay: 0.085, lpFreq: 760 })
  }),

  // Warm 5-note RPG triumphant fanfare
  victory: () => withSfx((c) => {
    const notes = [72, 76, 79, 83, 84] // C5 E5 G5 B5 C6
    notes.forEach((n, i) => {
      const isLast = i === notes.length - 1
      envTone(c, {
        freq: midiToHz(n),
        type: 'triangle',
        gain: isLast ? 0.18 : 0.14,
        attack: 0.008,
        dur: isLast ? 0.68 : 0.24,
        delay: i * 0.085,
        lpFreq: 3400,
        wet: 0.52,
      })
      if (isLast) {
        envTone(c, { freq: midiToHz(60), type: 'sine', gain: 0.12, attack: 0.02, dur: 0.68, delay: i * 0.085, wet: 0.45 })
      }
    })
  }),

  // 7-note ascending celesta level-up cascade
  levelUp: () => withSfx((c) => {
    const notes = [72, 74, 76, 79, 81, 84, 88] // C5 D5 E5 G5 A5 C6 E6
    notes.forEach((n, i) => {
      const isLast = i === notes.length - 1
      envTone(c, {
        freq: midiToHz(n),
        type: i % 2 === 0 ? 'sine' : 'triangle',
        gain: isLast ? 0.17 : 0.13,
        attack: 0.005,
        dur: isLast ? 0.62 : 0.22,
        delay: i * 0.062,
        lpFreq: 4200,
        wet: 0.56,
      })
    })
  }),

  // Sparkling crystal bell gem pickup
  gem: () => withSfx((c) => {
    envTone(c, { freq: midiToHz(81), type: 'sine', gain: 0.14, attack: 0.003, dur: 0.26, wet: 0.45 })
    envTone(c, { freq: midiToHz(88), type: 'sine', gain: 0.12, attack: 0.003, dur: 0.30, delay: 0.045, wet: 0.52 })
    envTone(c, { freq: midiToHz(93), type: 'triangle', gain: 0.06, attack: 0.002, dur: 0.34, delay: 0.08, lpFreq: 5200, wet: 0.58 })
  }),

  // Descending wind-chime dissolve for clearing grimoire
  clear: () => withSfx((c) => {
    noiseBurst(c, { filterType: 'bandpass', freq: 2400, endFreq: 720, q: 0.9, gain: 0.075, attack: 0.02, dur: 0.38, wet: 0.4 })
    const notes = [79, 76, 72, 67] // G5 E5 C5 G4
    notes.forEach((n, i) => {
      envTone(c, { freq: midiToHz(n), type: 'sine', gain: 0.11, attack: 0.006, dur: 0.32, delay: i * 0.065, wet: 0.52 })
    })
  }),
}
