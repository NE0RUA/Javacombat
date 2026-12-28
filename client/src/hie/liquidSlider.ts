import { HieSpring, Spring1D } from './physics.js';

export interface LiquidSliderOptions {
  container: HTMLElement;
  min?: number;
  max?: number;
  value?: number;
  format?: (val: number) => string;
  onChange?: (val: number) => void;
}

/**
 * Apple iOS 26 Liquid Glass refractive capsule slider for PC/Web/Electron/Tauri.
 * Uses Pointer Events + analytical [Spring1D] velocity stretch + 0% idle rAF loop.
 */
export class HieLiquidSlider {
  private readonly min: number;
  private readonly max: number;
  private readonly format: (val: number) => string;
  private readonly onChange?: (val: number) => void;
  private readonly posSpring: Spring1D;
  private readonly liftSpring = new Spring1D(0, HieSpring.LIQUID_LENS);
  private readonly root: HTMLDivElement;
  private readonly fillEl: HTMLDivElement;
  private readonly thumbEl: HTMLDivElement;
  private readonly bubbleEl: HTMLDivElement;
  private currentValue: number;
  private dragging = false;
  private rafId: number | null = null;
  private lastTs = 0;

  constructor(opts: LiquidSliderOptions) {
    this.min = opts.min ?? 0;
    this.max = opts.max ?? 100;
    this.currentValue = Math.min(this.max, Math.max(this.min, opts.value ?? this.min));
    this.format = opts.format ?? ((v) => String(v));
    this.onChange = opts.onChange;
    this.posSpring = new Spring1D(this.currentValue, HieSpring.LIQUID_LENS);

    this.root = document.createElement('div');
    this.root.style.cssText =
      'position:relative;height:52px;display:flex;align-items:center;cursor:pointer;touch-action:none;user-select:none;';
    const track = document.createElement('div');
    track.style.cssText =
      'position:relative;width:100%;height:7px;border-radius:999px;background:var(--hie-border,rgba(24,59,102,0.14));overflow:hidden;';
    this.fillEl = document.createElement('div');
    this.fillEl.style.cssText = 'height:100%;border-radius:999px;background:var(--hie-accent,#1E67E6);';
    track.appendChild(this.fillEl);

    this.thumbEl = document.createElement('div');
    this.thumbEl.style.cssText =
      'position:absolute;top:50%;left:0;width:36px;height:24px;border-radius:999px;background:#fff;border:1px solid var(--hie-border,rgba(24,59,102,0.18));transform:translate(-50%,-50%);backdrop-filter:blur(10px) saturate(145%);will-change:transform,width,height;';
    this.bubbleEl = document.createElement('div');
    this.bubbleEl.style.cssText =
      'position:absolute;top:2px;left:0;transform:translate(-50%,0);font-size:11.5px;font-weight:700;color:var(--hie-ink,#11233B);opacity:0;pointer-events:none;';

    this.root.appendChild(track);
    this.root.appendChild(this.thumbEl);
    this.root.appendChild(this.bubbleEl);
    opts.container.appendChild(this.root);

    this.bindEvents();
    this.render();
  }

  get value(): number {
    return this.currentValue;
  }

  set value(v: number) {
    const c = Math.min(this.max, Math.max(this.min, v));
    if (c !== this.currentValue) {
      this.currentValue = c;
      this.posSpring.retarget(c, true, HieSpring.SNAPPY);
      this.startLoop();
    }
  }

  private bindEvents(): void {
    const update = (e: PointerEvent) => {
      const r = this.root.getBoundingClientRect();
      const frac = Math.min(1, Math.max(0, (e.clientX - r.left) / Math.max(1, r.width)));
      const raw = this.min + frac * (this.max - this.min);
      const snapped = Math.round(raw);
      this.posSpring.retarget(raw, true, HieSpring.INTERACTIVE_TRACK);
      if (snapped !== this.currentValue) {
        this.currentValue = snapped;
        this.onChange?.(snapped);
      }
      this.startLoop();
    };

    this.root.addEventListener('pointerdown', (e) => {
      this.dragging = true;
      this.root.setPointerCapture(e.pointerId);
      this.liftSpring.retarget(1, true, HieSpring.LIQUID_LENS);
      update(e);
    });
    this.root.addEventListener('pointermove', (e) => {
      if (this.dragging) update(e);
    });
    const end = () => {
      if (!this.dragging) return;
      this.dragging = false;
      this.liftSpring.retarget(0, true, HieSpring.LIQUID_LENS);
      this.posSpring.retarget(this.currentValue, true, HieSpring.SNAPPY);
      this.startLoop();
    };
    this.root.addEventListener('pointerup', end);
    this.root.addEventListener('pointercancel', end);
  }

  private startLoop(): void {
    if (this.rafId !== null) return;
    this.lastTs = performance.now();
    const tick = (now: number) => {
      const dt = Math.min(0.05, Math.max(0.001, (now - this.lastTs) / 1000));
      this.lastTs = now;
      const a = this.posSpring.step(dt, 0.01, 0.05);
      const b = this.liftSpring.step(dt, 0.005, 0.01);
      this.render();
      if (a || b) this.rafId = requestAnimationFrame(tick);
      else this.rafId = null;
    };
    this.rafId = requestAnimationFrame(tick);
  }

  private render(): void {
    const span = Math.max(1, this.max - this.min);
    const frac = Math.min(1, Math.max(0, (this.posSpring.value - this.min) / span));
    const lift = Math.max(0, Math.min(1.2, this.liftSpring.value));
    const velStretch = Math.min(10, Math.abs(this.posSpring.velocity) * 0.14);
    const pct = `${(frac * 100).toFixed(3)}%`;
    this.fillEl.style.width = pct;
    this.thumbEl.style.left = pct;
    this.thumbEl.style.width = `${(36 + 12 * lift + velStretch).toFixed(1)}px`;
    this.thumbEl.style.height = `${(24 + 8 * lift).toFixed(1)}px`;
    this.thumbEl.style.background =
      lift > 0.2 ? 'rgba(255,255,255,0.72)' : 'rgba(255,255,255,0.98)';
    this.bubbleEl.style.left = pct;
    this.bubbleEl.style.opacity = String(Math.min(1, lift));
    this.bubbleEl.textContent = this.format(this.currentValue);
  }

  destroy(): void {
    if (this.rafId !== null) cancelAnimationFrame(this.rafId);
    this.root.remove();
  }
}
