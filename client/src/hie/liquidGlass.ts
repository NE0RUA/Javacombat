import { HieGlassMaterials, type HieGlassMaterialConfig } from './tokens.js';

export interface BezelDisplacement {
  /** Normalized horizontal refraction vector in [-1, 1] */
  dx: number;
  /** Normalized vertical refraction vector in [-1, 1] */
  dy: number;
  /** 0 in center (crisp 1:1), 1 at outer rim */
  rimFactor: number;
}

/**
 * Analytical rounded-capsule SDF curved-bezel displacement field for Web Liquid Glass.
 * Inspired by `nordify/css-liquid-glass` and `kube.io` SVG displacement lenses:
 * - Center remains crisp 1:1 (`dx = 0, dy = 0`)
 * - Bezel lip bends light smoothly inward along the perimeter normal
 * - Pure deterministic math (zero WebGL, unit-testable in Node)
 */
export function computeBezelDisplacement(
  u: number,
  v: number,
  aspectRatio = 3.2,
  bevelRatio = 0.28,
): BezelDisplacement {
  const halfX = Math.max(0.5, aspectRatio * 0.5);
  const halfY = 0.5;
  const px = (u - 0.5) * aspectRatio;
  const py = v - 0.5;
  const r = Math.min(halfX, halfY);

  const sdRoundBox = (x: number, y: number): number => {
    const qx = Math.abs(x) - halfX + r;
    const qy = Math.abs(y) - halfY + r;
    const outside = Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
    const inside = Math.min(Math.max(qx, qy), 0);
    return inside + outside - r;
  };

  const dist = sdRoundBox(px, py);
  const bevel = Math.max(0.02, bevelRatio);
  const edgeDepth = Math.min(1, Math.max(0, -dist / bevel));
  const rimFactor = Math.pow(1 - edgeDepth, 2.2);

  if (rimFactor < 0.001) {
    return { dx: 0, dy: 0, rimFactor: 0 };
  }

  const eps = 0.004;
  const gx = sdRoundBox(px + eps, py) - sdRoundBox(px - eps, py);
  const gy = sdRoundBox(px, py + eps) - sdRoundBox(px, py - eps);
  const len = Math.max(Math.hypot(gx, gy), 1e-5);
  const nx = gx / len;
  const ny = gy / len;

  return {
    dx: Math.max(-1, Math.min(1, -nx * rimFactor)),
    dy: Math.max(-1, Math.min(1, -ny * rimFactor)),
    rimFactor,
  };
}

/**
 * Feature-detects Chromium/Electron/Tauri support for SVG `url(#id)` inside CSS `backdrop-filter`.
 * Safari and Firefox skip SVG backdrop displacement; callers automatically degrade to crisp Soft-Glass.
 */
export function supportsSvgBackdropRefraction(): boolean {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent || '';
  const isChromium = /Chrome\/|Chromium\/|Edg\/|Electron\//.test(ua) && !/Firefox\//.test(ua);
  const supportsBackdrop =
    typeof CSS !== 'undefined' &&
    typeof CSS.supports === 'function' &&
    CSS.supports('backdrop-filter', 'blur(2px)');
  return isChromium && supportsBackdrop;
}

export interface LiquidGlassFilterOptions {
  id?: string;
  material?: HieGlassMaterialConfig;
  aspectRatio?: number;
  mapWidth?: number;
  mapHeight?: number;
}

/**
 * Zero-WebGL, zero-dependency live DOM Liquid Glass refraction filter for Chromium/Electron/Tauri.
 * Bakes a tiny analytical displacement map once into an SVG `<feDisplacementMap>` filter and
 * exposes a CSS `backdrop-filter` string (with automatic Soft-Glass fallback on Safari/Firefox).
 */
export class HieLiquidGlassFilter {
  readonly filterId: string;
  private svgEl: SVGSVGElement | null = null;
  private readonly material: HieGlassMaterialConfig;
  private readonly supported: boolean;

  constructor(opts: LiquidGlassFilterOptions = {}) {
    this.filterId = opts.id ?? `hie-liquid-glass-${Math.random().toString(36).slice(2, 8)}`;
    this.material = opts.material ?? HieGlassMaterials.CLEAR_LIQUID;
    this.supported = supportsSvgBackdropRefraction();

    if (this.supported && typeof document !== 'undefined') {
      this.mountSvgFilter(
        opts.aspectRatio ?? 3.2,
        opts.mapWidth ?? 96,
        opts.mapHeight ?? 32,
      );
    }
  }

  get isRefractionActive(): boolean {
    return this.supported && this.svgEl !== null;
  }

  /** Returns the ready-to-use CSS `backdrop-filter` value for a glass element. */
  get backdropFilterValue(): string {
    const sat = Math.round(this.material.saturation * 100);
    const blur = this.material.blurPx;
    if (this.isRefractionActive) {
      return `url(#${this.filterId}) saturate(${sat}%) blur(${blur}px)`;
    }
    return `saturate(${sat}%) blur(${blur}px)`;
  }

  applyTo(el: HTMLElement): void {
    const val = this.backdropFilterValue;
    el.style.backdropFilter = val;
    (el.style as CSSStyleDeclaration & { webkitBackdropFilter?: string }).webkitBackdropFilter = val;
  }

  destroy(): void {
    this.svgEl?.remove();
    this.svgEl = null;
  }

  private mountSvgFilter(aspectRatio: number, w: number, h: number): void {
    const canvas = document.createElement('canvas');
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const img = ctx.createImageData(w, h);
    const data = img.data;
    for (let y = 0; y < h; y++) {
      const v = (y + 0.5) / h;
      for (let x = 0; x < w; x++) {
        const u = (x + 0.5) / w;
        const { dx, dy } = computeBezelDisplacement(u, v, aspectRatio);
        const idx = (y * w + x) * 4;
        data[idx] = Math.round(128 + dx * 127);
        data[idx + 1] = Math.round(128 + dy * 127);
        data[idx + 2] = 128;
        data[idx + 3] = 255;
      }
    }
    ctx.putImageData(img, 0, 0);
    const dataUri = canvas.toDataURL('image/png');
    const scalePx = Math.round(this.material.blurPx * this.material.refractionRatio);

    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('aria-hidden', 'true');
    svg.style.cssText = 'position:fixed;width:0;height:0;pointer-events:none;opacity:0;';
    svg.innerHTML = `<defs><filter id="${this.filterId}" x="0%" y="0%" width="100%" height="100%" color-interpolation-filters="sRGB"><feImage href="${dataUri}" preserveAspectRatio="none" result="hieMap"/><feDisplacementMap in="SourceGraphic" in2="hieMap" scale="${scalePx}" xChannelSelector="R" yChannelSelector="G"/></filter></defs>`;
    document.body.appendChild(svg);
    this.svgEl = svg;
  }
}
