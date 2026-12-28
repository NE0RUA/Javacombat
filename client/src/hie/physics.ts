/**
 * Analytical two-parameter damped harmonic spring model matching:
 * - Apple WWDC23 Fluid Interfaces `spring(duration:bounce:)`
 * - Xiaomi HyperOS Folme response / damping ratio mapping
 * - Exact parity with Kotlin `cn.hie.engine.HieSpring`
 */
export interface HieSpringConfig {
  duration: number;
  bounce: number;
}

export class HieSpring {
  readonly duration: number;
  readonly bounce: number;
  readonly omega0: number;
  readonly dampingRatio: number;
  readonly stiffness: number;
  readonly damping: number;

  constructor(duration: number, bounce = 0) {
    this.duration = Math.max(0.05, duration);
    this.bounce = Math.min(0.9, Math.max(-0.9, bounce));
    this.omega0 = (2 * Math.PI) / this.duration;
    this.dampingRatio =
      this.bounce >= 0
        ? Math.max(0.05, 1 - this.bounce)
        : 1 / Math.max(0.05, 1 + this.bounce);
    this.stiffness = this.omega0 * this.omega0;
    this.damping = 2 * this.dampingRatio * this.omega0;
  }

  static readonly ONE_SHOT_EXPAND = new HieSpring(0.44, 0.06);
  static readonly ONE_SHOT_COLLAPSE = new HieSpring(0.36, 0.0);
  static readonly ONE_SHOT_FAST_SETTLE = new HieSpring(0.20, 0.0);
  static readonly SMOOTH = new HieSpring(0.42, 0.0);
  static readonly SNAPPY = new HieSpring(0.34, 0.14);
  static readonly BOUNCY = new HieSpring(0.48, 0.28);
  static readonly LIQUID_LENS = new HieSpring(0.30, 0.18);
  static readonly INTERACTIVE_TRACK = new HieSpring(0.14, 0.0);
}

export const HieCurves = {
  EASE_IOS: 'cubic-bezier(0.32, 0.72, 0, 1)',
  EASE_SOFT_GLASS: 'cubic-bezier(0.22, 1, 0.36, 1)',
  EASE_HYPER_EXIT: 'cubic-bezier(0.4, 0, 1, 1)',
  EASE_SPRING_CURVE: 'cubic-bezier(0.22, 1.18, 0.36, 1)',

  smoothstep(edge0: number, edge1: number, x: number): number {
    if (edge1 <= edge0) return x >= edge1 ? 1 : 0;
    const t = Math.min(1, Math.max(0, (x - edge0) / (edge1 - edge0)));
    return t * t * (3 - 2 * t);
  },

  projectMomentum(position: number, velocityPxPerSec: number, decelerationRate = 0.998): number {
    const d = Math.min(0.9999, Math.max(0.9, decelerationRate));
    return position + (velocityPxPerSec / 1000) * (d / (1 - d));
  },

  rubberBand(offset: number, dimension: number, coefficient = 0.55): number {
    if (offset === 0 || dimension <= 0) return 0;
    const absOff = Math.abs(offset);
    const sign = offset >= 0 ? 1 : -1;
    return sign * (1 - 1 / ((absOff * coefficient) / dimension + 1)) * dimension;
  },
} as const;

export class Spring1D {
  value: number;
  target: number;
  velocity = 0;
  spring: HieSpring;

  constructor(initial: number, spring: HieSpring = HieSpring.SMOOTH) {
    this.value = initial;
    this.target = initial;
    this.spring = spring;
  }

  snap(v: number): void {
    this.value = v;
    this.target = v;
    this.velocity = 0;
  }

  retarget(newTarget: number, preserveVelocity = true, nextSpring?: HieSpring): void {
    if (nextSpring) this.spring = nextSpring;
    this.target = newTarget;
    if (!preserveVelocity) this.velocity = 0;
  }

  injectVelocity(vel: number): void {
    this.velocity = vel;
  }

  isSettled(posEps = 0.25, velEps = 2.0): boolean {
    return Math.abs(this.value - this.target) <= posEps && Math.abs(this.velocity) <= velEps;
  }

  step(dtSec: number, posEps = 0.25, velEps = 2.0): boolean {
    if (this.isSettled(posEps, velEps)) {
      this.value = this.target;
      this.velocity = 0;
      return false;
    }
    const dt = Math.min(0.05, Math.max(0.001, dtSec));
    const x0 = this.value - this.target;
    const v0 = this.velocity;
    const w0 = this.spring.omega0;
    const zeta = this.spring.dampingRatio;

    let x: number;
    let v: number;

    if (zeta < 0.9999) {
      const wd = w0 * Math.sqrt(Math.max(1e-6, 1 - zeta * zeta));
      const e = Math.exp(-zeta * w0 * dt);
      const c1 = x0;
      const c2 = (v0 + zeta * w0 * x0) / wd;
      const cosT = Math.cos(wd * dt);
      const sinT = Math.sin(wd * dt);
      x = e * (c1 * cosT + c2 * sinT);
      v = -zeta * w0 * x + e * (-c1 * wd * sinT + c2 * wd * cosT);
    } else if (zeta <= 1.0001) {
      const e = Math.exp(-w0 * dt);
      const c1 = x0;
      const c2 = v0 + w0 * x0;
      x = e * (c1 + c2 * dt);
      v = e * (c2 - w0 * (c1 + c2 * dt));
    } else {
      const s = Math.sqrt(Math.max(1e-6, zeta * zeta - 1));
      const r1 = -w0 * (zeta - s);
      const r2 = -w0 * (zeta + s);
      const denom = Math.abs(r2 - r1) > 1e-6 ? r2 - r1 : -1e-6;
      const c2 = (v0 - r1 * x0) / denom;
      const c1 = x0 - c2;
      const e1 = Math.exp(r1 * dt);
      const e2 = Math.exp(r2 * dt);
      x = c1 * e1 + c2 * e2;
      v = c1 * r1 * e1 + c2 * r2 * e2;
    }

    this.value = this.target + x;
    this.velocity = v;

    if (this.isSettled(posEps, velEps)) {
      this.value = this.target;
      this.velocity = 0;
      return false;
    }
    return true;
  }
}

export interface RectBox {
  left: number;
  top: number;
  right: number;
  bottom: number;
}

export class SpringRect {
  private readonly left: Spring1D;
  private readonly top: Spring1D;
  private readonly right: Spring1D;
  private readonly bottom: Spring1D;
  private readonly radius: Spring1D;

  constructor(
    initial: RectBox = { left: 0, top: 0, right: 0, bottom: 0 },
    initialRadius = 0,
    spring: HieSpring = HieSpring.ONE_SHOT_EXPAND,
  ) {
    this.left = new Spring1D(initial.left, spring);
    this.top = new Spring1D(initial.top, spring);
    this.right = new Spring1D(initial.right, spring);
    this.bottom = new Spring1D(initial.bottom, spring);
    this.radius = new Spring1D(initialRadius, spring);
  }

  get currentRadius(): number {
    return Math.max(0, this.radius.value);
  }

  get currentRect(): RectBox {
    const l = this.left.value;
    const t = this.top.value;
    return {
      left: l,
      top: t,
      right: Math.max(l + 1, this.right.value),
      bottom: Math.max(t + 1, this.bottom.value),
    };
  }

  snap(rect: RectBox, cornerRadiusPx: number): void {
    this.left.snap(rect.left);
    this.top.snap(rect.top);
    this.right.snap(rect.right);
    this.bottom.snap(rect.bottom);
    this.radius.snap(Math.max(0, cornerRadiusPx));
  }

  retarget(
    rect: RectBox,
    cornerRadiusPx: number,
    spring: HieSpring,
    vx = 0,
    vy = 0,
    preserveVelocity = true,
  ): void {
    this.left.retarget(rect.left, preserveVelocity, spring);
    this.top.retarget(rect.top, preserveVelocity, spring);
    this.right.retarget(rect.right, preserveVelocity, spring);
    this.bottom.retarget(rect.bottom, preserveVelocity, spring);
    this.radius.retarget(Math.max(0, cornerRadiusPx), preserveVelocity, spring);
    if (vx !== 0) {
      this.left.injectVelocity(this.left.velocity + vx);
      this.right.injectVelocity(this.right.velocity + vx);
    }
    if (vy !== 0) {
      this.top.injectVelocity(this.top.velocity + vy);
      this.bottom.injectVelocity(this.bottom.velocity + vy);
    }
  }

  /** Shifts both current and target vertical bounds so a collapsing card tracks live list scroll 1:1. */
  shiftY(dy: number): void {
    if (dy === 0) return;
    this.top.value += dy;
    this.top.target += dy;
    this.bottom.value += dy;
    this.bottom.target += dy;
  }

  step(dtSec: number): boolean {
    const a = this.left.step(dtSec, 0.4, 2.5);
    const b = this.top.step(dtSec, 0.4, 2.5);
    const c = this.right.step(dtSec, 0.4, 2.5);
    const d = this.bottom.step(dtSec, 0.4, 2.5);
    const e = this.radius.step(dtSec, 0.25, 1.5);
    return a || b || c || d || e;
  }
}
