/**
 * HIE Motion Engine (HyperOS 4 Soft-Glass × Apple iOS 26 Liquid Glass) — Web Port
 *
 * Ported core physics & interaction primitives from mobile `cn.hie.engine`:
 * 1. Analytical damped harmonic springs & curve presets
 * 2. Tactile press-spring feedback on cards & buttons (`scale: 0.965`, zero jank)
 * 3. Pointer-tracking luminous specular sheen (`--hie-mx`, `--hie-my`) on glass cards
 * 4. One-shot origin capture for smooth shared-element-style container entry & receding backdrop
 */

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

const INTERACTIVE_SELECTOR = '.jc-card-interactive, .jc-btn-primary, .jc-btn-secondary, .miuix-pill'
const SHEEN_SELECTOR = '.jc-card-interactive'

function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || !window.matchMedia) return false
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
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
 * Install global lightweight delegated HIE interactions:
 * - Tactile press-spring on buttons & interactive cards (zero React/Vue re-renders)
 * - Soft-Glass radial specular tracking on `.jc-card-interactive`
 * - One-shot morph origin capture on navigation card clicks
 */
export function installHieMotion(): void {
  if (installed || typeof window === 'undefined' || typeof document === 'undefined') return
  installed = true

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

  // Subtle GPU-friendly pointer specular highlight for Soft-Glass cards
  let rafId = 0
  let pendingEvent: PointerEvent | null = null
  document.addEventListener('pointermove', (ev) => {
    if (prefersReducedMotion() || ev.pointerType !== 'mouse') return
    pendingEvent = ev
    if (rafId) return
    rafId = requestAnimationFrame(() => {
      rafId = 0
      const e = pendingEvent
      pendingEvent = null
      if (!e) return
      const card = (e.target as HTMLElement | null)?.closest?.(SHEEN_SELECTOR) as HTMLElement | null
      if (!card) return
      const r = card.getBoundingClientRect()
      if (r.width <= 0 || r.height <= 0) return
      const px = ((e.clientX - r.left) / r.width) * 100
      const py = ((e.clientY - r.top) / r.height) * 100
      card.style.setProperty('--hie-mx', `${px.toFixed(1)}%`)
      card.style.setProperty('--hie-my', `${py.toFixed(1)}%`)
    })
  }, { passive: true })
}
