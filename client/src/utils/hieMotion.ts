/**
 * HIE v1.3.0 Motion & Optical Glass Bridge for JavaCombat PC (Vue 3)
 *
 * Powered by embedded `../hie` (Hyper-Interaction-Engine v1.3.0):
 * 1. Analytical damped harmonic springs (`Spring1D`, `HieSpring`, `HieCurves.rubberBand`)
 * 2. Zero-WebGL live SVG `<feDisplacementMap>` curved-bezel optical refraction (`HieLiquidGlassFilter`)
 * 3. Automatic 3-tier optical capability detection (`tier-1-mist` / `tier-2-soft-glass` / `tier-3-liquid-refraction`)
 * 4. Dual-theme HyperOS 4 Soft-Glass Light Mode & Obsidian Dark Mode controller with smooth crossfade
 * 5. Delegated tactile press-spring, pointer-tracking radial specular bloom & one-shot origin capture
 */

import {
  HieLiquidGlassFilter,
  HieGlassMaterials,
  detectRenderTier,
  type HieRenderTier,
} from '../hie/index'

export {
  HieSpring,
  HieCurves,
  Spring1D,
  HieGlassMaterials,
  HieOneShotMorph,
  generateSquirclePath,
  squircleClipPath,
  detectRenderTier,
  isTabletViewport,
} from '../hie/index'

export type HieTheme = 'light' | 'dark'

export interface HieOriginRect {
  left: number
  top: number
  width: number
  height: number
  centerX: number
  centerY: number
  capturedAt: number
}

let lastOrigin: HieOriginRect | null = null
let liquidFilter: HieLiquidGlassFilter | null = null
let activeRenderTier: HieRenderTier = 'tier-2-soft-glass'
let themeTransitionTimer = 0

const INTERACTIVE_SELECTOR = '.jc-card-interactive, .jc-btn-primary, .jc-btn-secondary, .miuix-pill'
const SHEEN_SELECTOR = '.jc-card-interactive, .hie-nav-dock'
const THEME_STORAGE_KEY = 'jc_theme'

function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || !window.matchMedia) return false
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export function getInitialTheme(): HieTheme {
  if (typeof window === 'undefined') return 'dark'
  try {
    const saved = localStorage.getItem(THEME_STORAGE_KEY)
    if (saved === 'light' || saved === 'dark') return saved
  } catch { /* ignore */ }
  const attr = document.documentElement.dataset.hieTheme
  return attr === 'light' ? 'light' : 'dark'
}

export function applyHieTheme(theme: HieTheme, animate = false): void {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  const prev = root.dataset.hieTheme
  if (animate && prev && prev !== theme && !prefersReducedMotion()) {
    root.classList.add('hie-theme-switching')
    window.clearTimeout(themeTransitionTimer)
    themeTransitionTimer = window.setTimeout(() => {
      root.classList.remove('hie-theme-switching')
    }, 340)
  }
  root.dataset.hieTheme = theme
  root.style.colorScheme = theme
  try {
    localStorage.setItem(THEME_STORAGE_KEY, theme)
  } catch { /* ignore */ }
}

export function getHieRenderTier(): HieRenderTier {
  return activeRenderTier
}

export function applyLiquidGlassRefraction(el: HTMLElement | null): void {
  if (!el) return
  if (!liquidFilter && typeof document !== 'undefined') {
    liquidFilter = new HieLiquidGlassFilter({
      id: 'jc-hie-liquid-glass',
      material: HieGlassMaterials.CLEAR_LIQUID,
      aspectRatio: 3.4,
    })
  }
  liquidFilter?.applyTo(el)
}

export function captureHieOrigin(el: Element | null): HieOriginRect | null {
  if (!el || typeof el.getBoundingClientRect !== 'function') return null
  const r = el.getBoundingClientRect()
  if (r.width < 12 || r.height < 12) return null
  lastOrigin = {
    left: r.left,
    top: r.top,
    width: r.width,
    height: r.height,
    centerX: r.left + r.width * 0.5,
    centerY: r.top + r.height * 0.5,
    capturedAt: performance.now(),
  }
  return lastOrigin
}

/**
 * Consume the last captured click origin if fresh (< 700ms) to anchor one-shot transitions.
 */
export function consumeHieOrigin(): HieOriginRect | null {
  if (!lastOrigin) return null
  const age = performance.now() - lastOrigin.capturedAt
  const cur = age <= 700 ? lastOrigin : null
  lastOrigin = null
  return cur
}

/**
 * Compute CSS transform-origin string from the captured origin relative to viewport center.
 */
export function originToTransformOrigin(origin: HieOriginRect | null): string {
  if (!origin || typeof window === 'undefined') return '50% 42%'
  const x = Math.max(0, Math.min(100, (origin.centerX / Math.max(1, window.innerWidth)) * 100))
  const y = Math.max(0, Math.min(100, (origin.centerY / Math.max(1, window.innerHeight)) * 100))
  return `${x.toFixed(1)}% ${y.toFixed(1)}%`
}

let installed = false

/**
 * Install global lightweight delegated HIE v1.3.0 interactions & optical filter:
 * - Optical capability tier detection (`data-hie-tier`)
 * - Initial theme restoration without flash
 * - Singleton SVG `<feDisplacementMap>` curved-bezel refraction filter (Chromium / WebView2)
 * - Tactile press-spring on buttons & interactive cards (zero Vue re-renders)
 * - Soft-Glass radial specular bloom tracking (`--hie-mx`, `--hie-my`)
 * - One-shot morph origin capture on navigation card clicks
 */
export function installHieMotion(): void {
  if (installed || typeof window === 'undefined' || typeof document === 'undefined') return
  installed = true

  // 1. Restore persisted theme & detect optical capability tier
  applyHieTheme(getInitialTheme(), false)
  activeRenderTier = detectRenderTier(!prefersReducedMotion())
  document.documentElement.dataset.hieTier = activeRenderTier

  // 2. Mount singleton Liquid Glass SVG refraction filter when body is ready
  const mountFilter = () => {
    if (!liquidFilter && document.body) {
      liquidFilter = new HieLiquidGlassFilter({
        id: 'jc-hie-liquid-glass',
        material: HieGlassMaterials.CLEAR_LIQUID,
        aspectRatio: 3.4,
      })
    }
  }
  if (document.body) mountFilter()
  else window.addEventListener('DOMContentLoaded', mountFilter, { once: true })

  // 3. Delegated tactile press-spring
  let pressedEl: HTMLElement | null = null
  const clearPressed = () => {
    if (pressedEl) {
      pressedEl.classList.remove('hie-is-pressed')
      pressedEl = null
    }
  }

  document.addEventListener('pointerdown', (ev) => {
    if (prefersReducedMotion() || ev.button !== 0) return
    const target = (ev.target as HTMLElement | null)?.closest?.(INTERACTIVE_SELECTOR) as HTMLElement | null
    if (!target || (target as HTMLButtonElement).disabled) return
    clearPressed()
    pressedEl = target
    target.classList.add('hie-is-pressed')
    captureHieOrigin(target)
  }, { passive: true })

  document.addEventListener('pointerup', clearPressed, { passive: true })
  document.addEventListener('pointercancel', clearPressed, { passive: true })
  window.addEventListener('blur', clearPressed, { passive: true })

  // 4. GPU-friendly pointer-follow specular bloom for Soft-Glass cards & Liquid Dock
  let rafId = 0
  let pendingEvent: PointerEvent | null = null
  document.addEventListener('pointermove', (ev) => {
    if (prefersReducedMotion()) return
    pendingEvent = ev
    if (rafId) return
    rafId = requestAnimationFrame(() => {
      rafId = 0
      const e = pendingEvent
      pendingEvent = null
      if (!e) return
      const surface = (e.target as HTMLElement | null)?.closest?.(SHEEN_SELECTOR) as HTMLElement | null
      if (!surface) return
      const r = surface.getBoundingClientRect()
      if (r.width <= 0 || r.height <= 0) return
      const px = ((e.clientX - r.left) / r.width) * 100
      const py = ((e.clientY - r.top) / r.height) * 100
      surface.style.setProperty('--hie-mx', `${px.toFixed(1)}%`)
      surface.style.setProperty('--hie-my', `${py.toFixed(1)}%`)
    })
  }, { passive: true })
}
