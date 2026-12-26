<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { sfx } from '../utils/sfx'

const props = defineProps<{ ready: boolean }>()
const emit = defineEmits<{ (e: 'done'): void; (e: 'dissolve-start'): void }>()

interface EdgeStar {
  t: number
  speed: number
  phase: number
  freq: number
  size: number
  palette: 0 | 1 | 2
}

interface DustParticle {
  x: number; y: number
  vx: number; vy: number
  color: string
  delay: number
  life: number
  maxLife: number
  size: number
  phase: number
  glintPalette: -1 | 0 | 1 | 2
}

const canvas = ref<HTMLCanvasElement | null>(null)
const dissolving = ref(false)
const entered = ref(false)

let rafId = 0
let startTs = 0
let dissolveStartTs = 0
let lastTs = 0
let doneEmitted = false
let notifiedHost = false
let bgReady = false
let bgTimeoutId = 0
let iconImg: HTMLImageElement | null = null
let iconLoaded = false
let iconOffscreen: HTMLCanvasElement | null = null
let starSprites: HTMLCanvasElement[] = []
let particles: DustParticle[] = []

const STAGE_SIZE = 440
const CX = STAGE_SIZE / 2
const CY = STAGE_SIZE / 2
const ICON_SIZE = 112
const ICON_RADIUS = 28
const MIN_LOADING_MS = 760
const DISSOLVE_DUR_MS = 740

const reducedMotion = typeof window !== 'undefined' &&
  window.matchMedia &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches

const edgeStars: EdgeStar[] = Array.from({ length: 14 }, (_, i) => ({
  t: i / 14,
  speed: (0.016 + Math.random() * 0.012) * (i % 2 === 0 ? 1 : -1),
  phase: Math.random() * Math.PI * 2,
  freq: 2.5 + Math.random() * 2.4,
  size: 16 + Math.random() * 14,
  palette: (i % 3) as 0 | 1 | 2,
}))

function roundedRectPath(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath()
  ctx.moveTo(x + r, y)
  ctx.lineTo(x + w - r, y)
  ctx.quadraticCurveTo(x + w, y, x + w, y + r)
  ctx.lineTo(x + w, y + h - r)
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h)
  ctx.lineTo(x + r, y + h)
  ctx.quadraticCurveTo(x, y + h, x, y + h - r)
  ctx.lineTo(x, y + r)
  ctx.quadraticCurveTo(x, y, x + r, y)
  ctx.closePath()
}

function perimeterPoint(cx: number, cy: number, size: number, r: number, tRaw: number) {
  const t = ((tRaw % 1) + 1) % 1
  const half = size / 2
  const straight = size - 2 * r
  const arcLen = (Math.PI / 2) * r
  const total = 4 * straight + 4 * arcLen
  let d = t * total
  const x0 = cx - half
  const y0 = cy - half

  if (d < straight) return { x: x0 + r + d, y: y0 }
  d -= straight
  if (d < arcLen) {
    const a = -Math.PI / 2 + (d / arcLen) * (Math.PI / 2)
    return { x: x0 + size - r + Math.cos(a) * r, y: y0 + r + Math.sin(a) * r }
  }
  d -= arcLen
  if (d < straight) return { x: x0 + size, y: y0 + r + d }
  d -= straight
  if (d < arcLen) {
    const a = (d / arcLen) * (Math.PI / 2)
    return { x: x0 + size - r + Math.cos(a) * r, y: y0 + size - r + Math.sin(a) * r }
  }
  d -= arcLen
  if (d < straight) return { x: x0 + size - r - d, y: y0 + size }
  d -= straight
  if (d < arcLen) {
    const a = Math.PI / 2 + (d / arcLen) * (Math.PI / 2)
    return { x: x0 + r + Math.cos(a) * r, y: y0 + size - r + Math.sin(a) * r }
  }
  d -= arcLen
  if (d < straight) return { x: x0, y: y0 + size - r - d }
  d -= straight
  const a = Math.PI + (d / arcLen) * (Math.PI / 2)
  return { x: x0 + r + Math.cos(a) * r, y: y0 + r + Math.sin(a) * r }
}

// Curved concave 4-point Gemini / Apple Intelligence starlight sprite
function makeGeminiStarSprite(glowRgba: string): HTMLCanvasElement {
  const s = 40
  const oc = document.createElement('canvas')
  oc.width = s
  oc.height = s
  const ctx = oc.getContext('2d')!
  const c = s / 2

  const g = ctx.createRadialGradient(c, c, 0, c, c, c)
  g.addColorStop(0, 'rgba(255,255,255,0.95)')
  g.addColorStop(0.28, glowRgba)
  g.addColorStop(1, 'rgba(255,255,255,0)')
  ctx.fillStyle = g
  ctx.fillRect(0, 0, s, s)

  const arm = 13.5
  const waist = 1.6
  ctx.fillStyle = '#ffffff'
  ctx.beginPath()
  ctx.moveTo(c, c - arm)
  ctx.quadraticCurveTo(c + waist, c - waist, c + arm, c)
  ctx.quadraticCurveTo(c + waist, c + waist, c, c + arm)
  ctx.quadraticCurveTo(c - waist, c + waist, c - arm, c)
  ctx.quadraticCurveTo(c - waist, c - waist, c, c - arm)
  ctx.closePath()
  ctx.fill()
  return oc
}

function renderIconToOffscreen(): HTMLCanvasElement {
  const oc = document.createElement('canvas')
  oc.width = ICON_SIZE
  oc.height = ICON_SIZE
  const ctx = oc.getContext('2d')!

  roundedRectPath(ctx, 0, 0, ICON_SIZE, ICON_SIZE, ICON_RADIUS)
  ctx.save()
  ctx.clip()

  const bg = ctx.createLinearGradient(0, 0, ICON_SIZE, ICON_SIZE)
  bg.addColorStop(0, '#1e293b')
  bg.addColorStop(0.55, '#0f172a')
  bg.addColorStop(1, '#1e1b4b')
  ctx.fillStyle = bg
  ctx.fillRect(0, 0, ICON_SIZE, ICON_SIZE)

  if (iconLoaded && iconImg) {
    ctx.drawImage(iconImg, 6, 6, ICON_SIZE - 12, ICON_SIZE - 12)
  } else {
    ctx.fillStyle = '#fbbf24'
    ctx.font = 'bold 54px -apple-system, "PingFang SC", sans-serif'
    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    ctx.fillText('J', ICON_SIZE / 2, ICON_SIZE / 2 + 2)
  }

  const gloss = ctx.createLinearGradient(0, 0, 0, ICON_SIZE * 0.5)
  gloss.addColorStop(0, 'rgba(255,255,255,0.22)')
  gloss.addColorStop(1, 'rgba(255,255,255,0)')
  ctx.fillStyle = gloss
  ctx.fillRect(0, 0, ICON_SIZE, ICON_SIZE * 0.5)
  ctx.restore()

  roundedRectPath(ctx, 0.75, 0.75, ICON_SIZE - 1.5, ICON_SIZE - 1.5, ICON_RADIUS - 0.5)
  ctx.strokeStyle = 'rgba(255,255,255,0.32)'
  ctx.lineWidth = 1.5
  ctx.stroke()

  return oc
}

function prepareDissolveParticles() {
  iconOffscreen = renderIconToOffscreen()
  const ctx = iconOffscreen.getContext('2d')!
  const imgData = ctx.getImageData(0, 0, ICON_SIZE, ICON_SIZE).data
  const step = 6
  const list: DustParticle[] = []
  const ox0 = CX - ICON_SIZE / 2
  const oy0 = CY - ICON_SIZE / 2

  for (let py = 0; py < ICON_SIZE; py += step) {
    for (let px = 0; px < ICON_SIZE; px += step) {
      const idx = (py * ICON_SIZE + px) * 4
      if (imgData[idx + 3] < 90) continue
      const r = imgData[idx]
      const g = imgData[idx + 1]
      const b = imgData[idx + 2]

      const nx = px / ICON_SIZE
      const ny = py / ICON_SIZE
      const wave = (1 - nx) * 0.55 + ny * 0.45
      const delay = Math.max(0, Math.min(0.30, wave * 0.26 + (Math.random() - 0.5) * 0.05))

      const dx = px - ICON_SIZE / 2
      const dy = py - ICON_SIZE / 2
      const dist = Math.hypot(dx, dy) || 1
      const vx = (dx / dist) * (58 + Math.random() * 82) + 54
      const vy = (dy / dist) * (42 + Math.random() * 68) - 62 - Math.random() * 48

      const glintPalette = Math.random() < 0.20 ? (Math.floor(Math.random() * 3) as 0 | 1 | 2) : -1
      list.push({
        x: ox0 + px,
        y: oy0 + py,
        vx,
        vy,
        color: `rgb(${r},${g},${b})`,
        delay,
        life: 0,
        maxLife: 0.42 + Math.random() * 0.24,
        size: 3.4 + Math.random() * 2.2,
        phase: Math.random() * Math.PI * 2,
        glintPalette,
      })
    }
  }
  particles = list
}

function finish() {
  if (doneEmitted) return
  doneEmitted = true
  cancelAnimationFrame(rafId)
  emit('done')
}

function notifyNativeReady() {
  if (notifiedHost) return
  notifiedHost = true
  try {
    const wv = (window as any)?.chrome?.webview
    if (wv && typeof wv.postMessage === 'function') {
      wv.postMessage('SPLASH_READY')
    }
  } catch { /* ignore */ }
}

function revealWhenPainted() {
  if (notifiedHost) return
  requestAnimationFrame(() => {
    notifyNativeReady()
    entered.value = true
  })
}

function onBgReady() {
  if (bgReady) return
  bgReady = true
  if (bgTimeoutId) {
    window.clearTimeout(bgTimeoutId)
    bgTimeoutId = 0
  }
  if (startTs > 0 && !notifiedHost) {
    revealWhenPainted()
  }
}

function tick(ts: number) {
  if (doneEmitted) return
  const c = canvas.value
  if (!c) return
  const ctx = c.getContext('2d')
  if (!ctx) return

  if (!startTs) {
    startTs = ts
    lastTs = ts
    // Hand off seamlessly from static cover once pre-blurred image & first frame paint
    if (bgReady) revealWhenPainted()
  }
  const dt = Math.min(0.05, Math.max(0.001, (ts - lastTs) / 1000))
  lastTs = ts
  const elapsedMs = ts - startTs
  const elapsed = elapsedMs / 1000

  ctx.clearRect(0, 0, STAGE_SIZE, STAGE_SIZE)

  if (!dissolving.value && props.ready && elapsedMs >= MIN_LOADING_MS) {
    dissolving.value = true
    dissolveStartTs = ts
    emit('dissolve-start')
    if (!reducedMotion) {
      prepareDissolveParticles()
      try { sfx.splashChime() } catch { /* ignore */ }
    }
  }

  if (dissolving.value) {
    const p = Math.min(1, (ts - dissolveStartTs) / (reducedMotion ? 320 : DISSOLVE_DUR_MS))

    if (!reducedMotion && iconOffscreen) {
      if (p < 0.38) {
        const coreAlpha = Math.max(0, 1 - p / 0.38)
        const s = ICON_SIZE * (1 + p * 0.08)
        ctx.globalAlpha = coreAlpha
        ctx.drawImage(iconOffscreen, CX - s / 2, CY - s / 2, s, s)
        ctx.globalAlpha = 1
      }

      const pSec = (ts - dissolveStartTs) / 1000
      for (let i = 0; i < particles.length; i++) {
        const pt = particles[i]
        if (pSec < pt.delay) continue
        pt.life += dt
        const u = pt.life / pt.maxLife
        if (u >= 1) continue

        pt.x += (pt.vx + Math.sin(pt.phase + u * 5.8) * 16) * dt
        pt.y += pt.vy * dt

        ctx.globalAlpha = (1 - u) * (1 - u)
        if (pt.glintPalette >= 0 && starSprites[pt.glintPalette]) {
          const d = 10 + (1 - u) * 9
          ctx.drawImage(starSprites[pt.glintPalette], pt.x - d / 2, pt.y - d / 2, d, d)
        } else {
          const sz = pt.size * (1 - u * 0.45)
          ctx.fillStyle = pt.color
          ctx.fillRect(pt.x - sz / 2, pt.y - sz / 2, sz, sz)
        }
      }
      ctx.globalAlpha = 1
    }

    if (p >= 1) {
      finish()
      return
    }
  } else {
    if (!iconOffscreen) iconOffscreen = renderIconToOffscreen()
    ctx.drawImage(iconOffscreen, CX - ICON_SIZE / 2, CY - ICON_SIZE / 2)

    // Twinkling curved concave Gemini 4-point stars around the iridescent squircle rim
    for (let i = 0; i < edgeStars.length; i++) {
      const st = edgeStars[i]
      st.t += st.speed * dt
      const pt = perimeterPoint(CX, CY, ICON_SIZE + 4, ICON_RADIUS + 2, st.t)
      const tw = 0.5 + 0.5 * Math.sin(elapsed * st.freq + st.phase)
      const alpha = tw * tw
      const d = st.size * (0.42 + 0.72 * tw)
      ctx.globalAlpha = alpha
      ctx.drawImage(starSprites[st.palette], pt.x - d / 2, pt.y - d / 2, d, d)
    }
    ctx.globalAlpha = 1
  }

  rafId = requestAnimationFrame(tick)
}

onMounted(() => {
  starSprites = [
    makeGeminiStarSprite('rgba(66,133,244,0.88)'),   // Gemini sapphire blue
    makeGeminiStarSprite('rgba(192,132,252,0.88)'),  // Apple Intelligence violet
    makeGeminiStarSprite('rgba(253,224,71,0.88)'),   // Warm starlight gold
  ]

  const c = canvas.value
  if (c) {
    const dpr = Math.min(1.5, window.devicePixelRatio || 1)
    c.width = Math.round(STAGE_SIZE * dpr)
    c.height = Math.round(STAGE_SIZE * dpr)
    c.style.width = `${STAGE_SIZE}px`
    c.style.height = `${STAGE_SIZE}px`
    const ctx = c.getContext('2d')
    if (ctx) ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  }

  const img = new Image()
  img.crossOrigin = 'anonymous'
  img.onload = () => {
    iconImg = img
    iconLoaded = true
    iconOffscreen = null
  }
  img.src = '/coco-assets/pages/play/duck_anya.png'

  bgTimeoutId = window.setTimeout(() => onBgReady(), 160)
  rafId = requestAnimationFrame(tick)
})

onBeforeUnmount(() => {
  if (bgTimeoutId) {
    window.clearTimeout(bgTimeoutId)
    bgTimeoutId = 0
  }
  cancelAnimationFrame(rafId)
})
</script>

<template>
  <Teleport to="body">
    <div
      class="fixed inset-0 !m-0 z-[200] flex items-center justify-center select-none"
      :class="dissolving ? 'pointer-events-none' : ''"
      aria-label="JavaCombat"
    >
      <!-- Pre-blurred Main Page Screenshot Backdrop: pure GPU opacity fade (zero real-time blur) -->
      <div
        class="absolute inset-0 bg-[#06070c]"
        :style="{
          opacity: dissolving ? 0 : 1,
          willChange: 'opacity',
          transition: 'opacity 680ms cubic-bezier(0.32, 0.72, 0, 1)',
        }"
      >
        <img
          src="/splash-bg.jpg"
          alt=""
          draggable="false"
          class="w-full h-full object-cover select-none"
          @load="onBgReady"
          @error="onBgReady"
        />
        <div
          class="absolute inset-0 pointer-events-none"
          style="background: radial-gradient(circle at 50% 50%, rgba(66,133,244,0.10), rgba(139,92,246,0.06) 36%, rgba(7,8,13,0.30) 76%);"
        />
      </div>

      <!-- Pure Centered Icon + Apple Intelligence × Gemini GPU Iridescent Rim + Starlight Canvas -->
      <div
        class="relative z-10 flex items-center justify-center pointer-events-none"
        :style="{
          opacity: entered ? 1 : 0,
          transform: entered ? 'scale(1)' : 'scale(0.92)',
          transition: 'opacity 360ms cubic-bezier(0.32, 0.72, 0, 1), transform 420ms cubic-bezier(0.22, 1.2, 0.36, 1)',
        }"
      >
        <!-- GPU-composited Apple Intelligence × Gemini Iridescent Halo & Razor Rim -->
        <div
          class="absolute w-[112px] h-[112px]"
          :style="{
            opacity: dissolving ? 0 : 1,
            transform: dissolving ? 'scale(1.22)' : 'scale(1)',
            transition: 'opacity 480ms cubic-bezier(0.32, 0.72, 0, 1), transform 520ms cubic-bezier(0.32, 0.72, 0, 1)',
          }"
        >
          <!-- Outer soft liquid-spectrum bloom -->
          <div class="absolute -inset-4 rounded-[36px] overflow-hidden blur-xl jc-ai-halo flex items-center justify-center">
            <div
              class="w-[220px] h-[220px] shrink-0 jc-ai-spin"
              style="background: conic-gradient(from 0deg, #38bdf8, #4285f4, #8b5cf6, #ec4899, #fb923c, #fde047, #38bdf8);"
            />
          </div>
          <!-- Sharp luminous squircle border rim -->
          <div class="absolute -inset-[2.5px] rounded-[30.5px] overflow-hidden flex items-center justify-center">
            <div
              class="w-[200px] h-[200px] shrink-0 jc-ai-spin"
              style="background: conic-gradient(from 0deg, #38bdf8, #4285f4, #8b5cf6, #ec4899, #fb923c, #fde047, #38bdf8);"
            />
          </div>
        </div>

        <!-- Compact 440×440 Canvas Stage (Icon + Curved Gemini Starlight + HarmonyOS Particle Dissolve) -->
        <canvas ref="canvas" class="relative z-10 block" />
      </div>
    </div>
  </Teleport>
</template>
