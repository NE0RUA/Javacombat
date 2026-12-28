/**
 * Continuous-Curvature Squircle (G2 superellipse) geometry, device breakpoint policy (bdFun),
 * and optical rendering tier detection (HyperCeiler) for PC / Web / Electron / Tauri.
 */

export const HIE_TABLET_MIN_WIDTH_PX = 595;

export function isTabletViewport(smallestWidthPx: number): boolean {
  return smallestWidthPx >= HIE_TABLET_MIN_WIDTH_PX;
}

export type HieRenderTier = 'tier-1-mist' | 'tier-2-soft-glass' | 'tier-3-liquid-refraction';

export function detectRenderTier(effectsEnabled = true): HieRenderTier {
  if (!effectsEnabled || typeof window === 'undefined') return 'tier-1-mist';
  const supportsBackdrop =
    typeof CSS !== 'undefined' &&
    typeof CSS.supports === 'function' &&
    CSS.supports('backdrop-filter', 'blur(2px)');
  if (!supportsBackdrop) return 'tier-1-mist';
  const ua = typeof navigator !== 'undefined' ? navigator.userAgent || '' : '';
  const isChromium = /Chrome\/|Chromium\/|Edg\/|Electron\//.test(ua) && !/Firefox\//.test(ua);
  return isChromium ? 'tier-3-liquid-refraction' : 'tier-2-soft-glass';
}

/**
 * Generates an SVG path `d` string for a G2 continuous-curvature Squircle matching
 * `HieGeometryKit.buildSquirclePath` on Android (NexioSchedule / HyperOS 4 / iOS aesthetic).
 */
export function generateSquirclePath(
  width: number,
  height: number,
  cornerRadiusPx: number,
  smoothness = 0.6,
): string {
  if (width <= 0 || height <= 0) return '';
  const maxR = Math.min(width, height) * 0.5;
  const r = Math.max(0, Math.min(cornerRadiusPx, maxR));
  const s = Math.max(0, Math.min(1, smoothness));
  const p = Math.min(maxR, r * (1 + 0.28 * s));
  const c = p * (0.448 - 0.16 * s);

  const f = (n: number) => Number(n.toFixed(2));
  const w = width;
  const h = height;

  return [
    `M ${f(p)} 0`,
    `L ${f(w - p)} 0`,
    `C ${f(w - c)} 0 ${f(w)} ${f(c)} ${f(w)} ${f(p)}`,
    `L ${f(w)} ${f(h - p)}`,
    `C ${f(w)} ${f(h - c)} ${f(w - c)} ${f(h)} ${f(w - p)} ${f(h)}`,
    `L ${f(p)} ${f(h)}`,
    `C ${f(c)} ${f(h)} 0 ${f(h - c)} 0 ${f(h - p)}`,
    `L 0 ${f(p)}`,
    `C 0 ${f(c)} ${f(c)} 0 ${f(p)} 0`,
    'Z',
  ].join(' ');
}

/** Returns a ready-to-use CSS `clip-path: path('...')` value for a Squircle card or capsule. */
export function squircleClipPath(
  width: number,
  height: number,
  cornerRadiusPx: number,
  smoothness = 0.6,
): string {
  const d = generateSquirclePath(width, height, cornerRadiusPx, smoothness);
  return d ? `path('${d}')` : '';
}
