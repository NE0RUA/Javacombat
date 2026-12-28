import { HieCurves, HieSpring, Spring1D, SpringRect, type RectBox } from './physics.js';
import { HieGeometry } from './tokens.js';

export interface MorphOptions {
  originEl: HTMLElement;
  targetEl: HTMLElement;
  originRadiusPx?: number;
  targetRadiusPx?: number;
  backdropEl?: HTMLElement | null;
  onSettled?: (expanded: boolean) => void;
}

/**
 * PC/Web FLIP + analytical SpringRect One-Shot ("一镜到底") shared-element morph controller.
 * - Zero idle rAF loops
 * - Fully interruptible mid-flight with velocity handoff & clean new-origin snap
 * - Live scroll tracking via [onContentScroll] (fast-settle expand & 1:1 scroll-locked collapse)
 * - Respects `prefers-reduced-motion`
 */
export class HieOneShotMorph {
  private readonly springRect = new SpringRect();
  private readonly progress = new Spring1D(0, HieSpring.ONE_SHOT_EXPAND);
  private rafId: number | null = null;
  private lastTs = 0;
  private mode: 'idle' | 'expand' | 'collapse' = 'idle';
  private opts: MorphOptions | null = null;
  private expandInterruptedByScroll = false;
  private collapseInterruptedByScroll = false;

  /**
   * Set to true (or use [withSuppressedScrollTracking]) while programmatically restoring
   * scroll position on Back navigation so synthetic scroll deltas never shift a collapsing card.
   */
  suppressScrollTracking = false;

  withSuppressedScrollTracking<T>(fn: () => T): T {
    const prev = this.suppressScrollTracking;
    this.suppressScrollTracking = true;
    try {
      return fn();
    } finally {
      this.suppressScrollTracking = prev;
    }
  }

  get isActive(): boolean {
    return this.mode !== 'idle';
  }

  get isExpanding(): boolean {
    return this.mode === 'expand';
  }

  private get prefersReducedMotion(): boolean {
    return (
      typeof window !== 'undefined' &&
      window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    );
  }

  expand(opts: MorphOptions): void {
    const inheritMidAir = (this.mode === 'expand' || this.mode === 'collapse') && this.opts?.originEl === opts.originEl;
    this.opts = opts;
    this.expandInterruptedByScroll = false;
    this.collapseInterruptedByScroll = false;
    const oRect = domRectToBox(opts.originEl.getBoundingClientRect());
    const tRect = domRectToBox(opts.targetEl.getBoundingClientRect());
    const oRad = opts.originRadiusPx ?? HieGeometry.cardRadiusPx;
    const tRad = opts.targetRadiusPx ?? 0;

    if (this.prefersReducedMotion) {
      opts.targetEl.style.transform = '';
      opts.targetEl.style.borderRadius = `${tRad}px`;
      opts.targetEl.style.opacity = '1';
      this.mode = 'idle';
      opts.onSettled?.(true);
      return;
    }

    if (!inheritMidAir) {
      this.springRect.snap(oRect, oRad);
      this.progress.snap(0);
    }
    this.springRect.retarget(tRect, tRad, HieSpring.ONE_SHOT_EXPAND, 0, 0, inheritMidAir);
    this.progress.retarget(1, inheritMidAir, HieSpring.ONE_SHOT_EXPAND);
    this.mode = 'expand';
    this.startLoop();
  }

  collapse(initVx = 0, initVy = 0): void {
    if (!this.opts) return;
    const opts = this.opts;
    this.expandInterruptedByScroll = false;
    this.collapseInterruptedByScroll = false;
    const oRect = domRectToBox(opts.originEl.getBoundingClientRect());
    const oRad = opts.originRadiusPx ?? HieGeometry.cardRadiusPx;

    if (this.prefersReducedMotion) {
      this.stopLoop();
      this.mode = 'idle';
      opts.targetEl.style.transform = '';
      opts.onSettled?.(false);
      return;
    }

    this.springRect.retarget(oRect, oRad, HieSpring.ONE_SHOT_COLLAPSE, initVx * 0.45, initVy * 0.45, true);
    this.progress.retarget(0, true, HieSpring.ONE_SHOT_COLLAPSE);
    this.mode = 'collapse';
    this.startLoop();
  }

  /**
   * Call when the page scrolls while a One-Shot morph is still in flight:
   * - During expand: smoothly fast-settles to full target rect so scrolling stays 1:1.
   * - During collapse: shifts the collapsing rect by -dyPx so it stays locked to its scrolled card slot.
   */
  onContentScroll(dyPx: number): void {
    if (this.suppressScrollTracking || dyPx === 0 || this.mode === 'idle' || !this.opts) return;
    if (this.mode === 'expand') {
      if (!this.expandInterruptedByScroll) {
        this.expandInterruptedByScroll = true;
        const tRect = domRectToBox(this.opts.targetEl.getBoundingClientRect());
        const tRad = this.opts.targetRadiusPx ?? 0;
        this.springRect.retarget(tRect, tRad, HieSpring.ONE_SHOT_FAST_SETTLE, 0, 0, true);
        this.progress.retarget(1, true, HieSpring.ONE_SHOT_FAST_SETTLE);
      }
    } else if (this.mode === 'collapse') {
      this.springRect.shiftY(-dyPx);
      if (!this.collapseInterruptedByScroll) {
        this.collapseInterruptedByScroll = true;
        this.progress.retarget(0, true, HieSpring.ONE_SHOT_FAST_SETTLE);
      }
    }
  }

  cancel(): void {
    this.stopLoop();
    this.mode = 'idle';
    this.expandInterruptedByScroll = false;
    this.collapseInterruptedByScroll = false;
    if (this.opts) {
      this.opts.targetEl.style.transform = '';
      this.opts.targetEl.style.clipPath = '';
      if (this.opts.backdropEl) {
        this.opts.backdropEl.style.transform = '';
      }
    }
  }

  private startLoop(): void {
    if (this.rafId !== null) return;
    this.lastTs = performance.now();
    const tick = (now: number) => {
      const dt = Math.min(0.05, Math.max(0.001, (now - this.lastTs) / 1000));
      this.lastTs = now;
      const aliveRect = this.springRect.step(dt);
      const aliveProg = this.progress.step(dt, 0.003, 0.02);
      this.applyFrame();
      if (aliveRect || aliveProg) {
        this.rafId = requestAnimationFrame(tick);
      } else {
        this.rafId = null;
        const expanded = this.mode === 'expand';
        this.mode = 'idle';
        this.expandInterruptedByScroll = false;
        this.collapseInterruptedByScroll = false;
        if (expanded && this.opts) {
          this.opts.targetEl.style.transform = '';
          this.opts.targetEl.style.opacity = '1';
        }
        this.opts?.onSettled?.(expanded);
      }
    };
    this.rafId = requestAnimationFrame(tick);
  }

  private stopLoop(): void {
    if (this.rafId !== null) {
      cancelAnimationFrame(this.rafId);
      this.rafId = null;
    }
  }

  private applyFrame(): void {
    if (!this.opts) return;
    const target = this.opts.targetEl;
    const natural = target.getBoundingClientRect();
    const nw = Math.max(1, target.offsetWidth || natural.width);
    const nh = Math.max(1, target.offsetHeight || natural.height);
    const r = this.springRect.currentRect;
    const sx = (r.right - r.left) / nw;
    const sy = (r.bottom - r.top) / nh;
    target.style.transformOrigin = '0 0';
    target.style.transform = `translate3d(${r.left.toFixed(2)}px, ${r.top.toFixed(2)}px, 0) scale(${sx.toFixed(4)}, ${sy.toFixed(4)})`;
    target.style.borderRadius = `${this.springRect.currentRadius.toFixed(1)}px`;
    const p = Math.min(1, Math.max(0, this.progress.value));
    target.style.opacity = this.expandInterruptedByScroll ? '1' : String(HieCurves.smoothstep(0, 0.35, p));
    if (this.opts.backdropEl) {
      const recede = this.collapseInterruptedByScroll ? 1 : 1 - (1 - HieGeometry.recedeScale) * p;
      this.opts.backdropEl.style.transform = `scale(${recede.toFixed(4)})`;
    }
  }
}

function domRectToBox(r: DOMRect): RectBox {
  return { left: r.left, top: r.top, right: r.right, bottom: r.bottom };
}
