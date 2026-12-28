import { HieSpring, Spring1D } from './physics.js';

export type DockOrientation = 'horizontal' | 'vertical';

export interface LiquidDockOptions {
  container: HTMLElement;
  items: string[];
  initialIndex?: number;
  orientation?: DockOrientation;
  keepSideRailVisible?: boolean;
  onSelect?: (index: number) => void;
}

/**
 * Shadow-free HyperOS 4 Soft-Glass floating dock with direct pointer dragging,
 * velocity-linked jelly lens stretch, optional iPhone Duo-style vertical side-rail mode,
 * and click-safe pointer capture (direct tap & 1:1 drag both work seamlessly).
 */
export class HieLiquidDock {
  private readonly items: string[];
  private readonly onSelect?: (index: number) => void;
  private readonly posSpring: Spring1D;
  private readonly lensSpring = new Spring1D(0, HieSpring.LIQUID_LENS);
  readonly element: HTMLDivElement;
  private readonly pillEl: HTMLDivElement;
  private readonly buttons: HTMLButtonElement[] = [];
  private selectedIndex: number;
  private orientation: DockOrientation;
  private keepSideRailVisible: boolean;
  private pointerId = -1;
  private startAxis = 0;
  private dragging = false;
  private rafId: number | null = null;
  private lastTs = 0;

  constructor(opts: LiquidDockOptions) {
    this.items = opts.items;
    this.onSelect = opts.onSelect;
    this.orientation = opts.orientation ?? 'horizontal';
    this.keepSideRailVisible = opts.keepSideRailVisible ?? true;
    this.selectedIndex = Math.min(Math.max(0, opts.initialIndex ?? 0), Math.max(0, opts.items.length - 1));
    this.posSpring = new Spring1D(this.selectedIndex, HieSpring.SNAPPY);

    this.element = document.createElement('div');
    this.element.className = 'hie-glass-dock';
    this.element.style.cssText =
      'position:relative;display:inline-flex;align-items:center;padding:5px;gap:0;touch-action:none;user-select:none;-webkit-user-select:none;';

    this.pillEl = document.createElement('div');
    this.pillEl.style.cssText =
      'position:absolute;top:5px;left:5px;border-radius:999px;background:rgba(255,255,255,0.78);border:1px solid rgba(255,255,255,0.65);pointer-events:none;transition:background .2s;';
    this.element.appendChild(this.pillEl);

    opts.items.forEach((label) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.textContent = label;
      btn.style.cssText =
        'position:relative;z-index:2;border:0;background:transparent;padding:9px 20px;font-size:13.5px;font-weight:700;cursor:pointer;color:var(--hie-sub,#566B86);white-space:nowrap;user-select:none;-webkit-user-select:none;';
      this.buttons.push(btn);
      this.element.appendChild(btn);
    });

    opts.container.appendChild(this.element);
    this.applyOrientationLayout();
    this.bindEvents();
    this.render();
  }

  setOrientation(orientation: DockOrientation): void {
    if (this.orientation === orientation) return;
    this.orientation = orientation;
    this.applyOrientationLayout();
    if (orientation === 'vertical' && this.keepSideRailVisible) {
      this.element.classList.remove('is-hidden');
    }
    this.render();
  }

  setSelectedIndex(index: number, animate = true): void {
    const next = Math.min(this.items.length - 1, Math.max(0, index));
    this.selectedIndex = next;
    if (animate) {
      this.posSpring.retarget(next, true, HieSpring.SNAPPY);
      this.startLoop();
    } else {
      this.posSpring.snap(next);
      this.render();
    }
  }

  setVisible(visible: boolean, fromScroll = false): void {
    if (fromScroll && this.orientation === 'vertical' && this.keepSideRailVisible) {
      this.element.classList.remove('is-hidden');
      return;
    }
    this.element.classList.toggle('is-hidden', !visible);
  }

  private applyOrientationLayout(): void {
    const isVert = this.orientation === 'vertical';
    this.element.classList.toggle('is-vertical', isVert);
    this.element.style.flexDirection = isVert ? 'column' : 'row';
    if (isVert) {
      this.pillEl.style.right = '5px';
      this.pillEl.style.bottom = '';
    } else {
      this.pillEl.style.bottom = '5px';
      this.pillEl.style.right = '';
    }
  }

  private bindEvents(): void {
    const posFromEvent = (e: PointerEvent) => {
      const r = this.element.getBoundingClientRect();
      const isVert = this.orientation === 'vertical';
      const inner = Math.max(1, (isVert ? r.height : r.width) - 10);
      const slot = inner / Math.max(1, this.items.length);
      const local = (isVert ? e.clientY - r.top : e.clientX - r.left) - 5;
      const f = local / slot - 0.5;
      return Math.min(this.items.length - 1, Math.max(0, f));
    };

    this.element.addEventListener('pointerdown', (e) => {
      if (e.button !== 0) return;
      e.preventDefault();
      this.pointerId = e.pointerId;
      this.startAxis = this.orientation === 'vertical' ? e.clientY : e.clientX;
      this.dragging = false;
      this.lensSpring.retarget(1, true, HieSpring.LIQUID_LENS);
      this.startLoop();
    });

    this.element.addEventListener('pointermove', (e) => {
      if (this.pointerId !== e.pointerId) return;
      const curAxis = this.orientation === 'vertical' ? e.clientY : e.clientX;
      if (!this.dragging && Math.abs(curAxis - this.startAxis) > 4) {
        this.dragging = true;
        try { this.element.setPointerCapture(e.pointerId); } catch { /* ignore */ }
      }
      if (!this.dragging) return;
      this.posSpring.retarget(posFromEvent(e), true, HieSpring.INTERACTIVE_TRACK);
      this.startLoop();
    });

    const end = (e: PointerEvent, commit: boolean) => {
      if (this.pointerId !== e.pointerId) return;
      const wasDragging = this.dragging;
      this.pointerId = -1;
      this.dragging = false;
      if (wasDragging) {
        try { this.element.releasePointerCapture(e.pointerId); } catch { /* ignore */ }
      }
      this.lensSpring.retarget(0, true, HieSpring.LIQUID_LENS);
      if (commit) {
        const idx = Math.round(posFromEvent(e));
        if (idx !== this.selectedIndex) {
          this.selectedIndex = idx;
          this.onSelect?.(idx);
        }
      }
      this.posSpring.retarget(this.selectedIndex, true, HieSpring.SNAPPY);
      this.startLoop();
    };
    this.element.addEventListener('pointerup', (e) => end(e, true));
    this.element.addEventListener('pointercancel', (e) => end(e, false));
  }

  private startLoop(): void {
    if (this.rafId !== null) return;
    this.lastTs = performance.now();
    const tick = (now: number) => {
      const dt = Math.min(0.05, Math.max(0.001, (now - this.lastTs) / 1000));
      this.lastTs = now;
      const a = this.posSpring.step(dt, 0.003, 0.01);
      const b = this.lensSpring.step(dt, 0.004, 0.01);
      this.render();
      if (a || b) this.rafId = requestAnimationFrame(tick);
      else this.rafId = null;
    };
    this.rafId = requestAnimationFrame(tick);
  }

  private render(): void {
    const count = Math.max(1, this.items.length);
    const slotPct = 100 / count;
    const lp = Math.max(0, Math.min(1, this.lensSpring.value));
    const stretch = Math.min(0.14, Math.abs(this.posSpring.velocity) * 0.045 + lp * 0.05);
    if (this.orientation === 'vertical') {
      this.pillEl.style.width = '';
      this.pillEl.style.height = `calc(${slotPct}% - ${10 / count}px)`;
      this.pillEl.style.transform = `translateY(calc(${this.posSpring.value * 100}%)) scale(${(1 + lp * 0.08).toFixed(3)}, ${(1 + stretch).toFixed(3)})`;
    } else {
      this.pillEl.style.height = '';
      this.pillEl.style.width = `calc(${slotPct}% - ${10 / count}px)`;
      this.pillEl.style.transform = `translateX(calc(${this.posSpring.value * 100}%)) scale(${(1 + stretch).toFixed(3)}, ${(1 + lp * 0.08).toFixed(3)})`;
    }
    this.buttons.forEach((btn, i) => {
      const active = Math.abs(this.posSpring.value - i) < 0.45;
      btn.style.color = active ? 'var(--hie-accent,#1E67E6)' : 'var(--hie-sub,#566B86)';
    });
  }

  destroy(): void {
    if (this.rafId !== null) cancelAnimationFrame(this.rafId);
    this.element.remove();
  }
}
