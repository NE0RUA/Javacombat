export const HieGeometry = {
  cardRadiusPx: 22,
  pillRadiusPx: 99,
  sheetRadiusPx: 28,
  softGlassBlurSoftPx: 10,
  softGlassBlurDeepPx: 22,
  dockBlurPx: 16,
  lensBlurPx: 5.5,
  backdropDownscale: 0.4,
  recedeScale: 0.935,
} as const;

export interface HieThemePalette {
  dark: boolean;
  bgTop: string;
  bgBottom: string;
  surface: string;
  surfaceSubtle: string;
  surfaceBorder: string;
  accent: string;
  emerald: string;
  ink: string;
  sub: string;
}

export const HiePalettes = {
  light: {
    dark: false,
    bgTop: '#E6F0FB',
    bgBottom: '#F5F8FD',
    surface: 'rgba(255, 255, 255, 0.97)',
    surfaceSubtle: 'rgba(242, 247, 255, 0.8)',
    surfaceBorder: 'rgba(24, 59, 102, 0.12)',
    accent: '#1E67E6',
    emerald: '#30D158',
    ink: '#11233B',
    sub: '#566B86',
  },
  dark: {
    dark: true,
    bgTop: '#0A1220',
    bgBottom: '#0F1B30',
    surface: 'rgba(23, 36, 58, 0.93)',
    surfaceSubtle: 'rgba(16, 28, 48, 0.72)',
    surfaceBorder: 'rgba(255, 255, 255, 0.14)',
    accent: '#3E8AFF',
    emerald: '#30D158',
    ink: '#EBF3FF',
    sub: '#91A7C4',
  },
} as const satisfies Record<'light' | 'dark', HieThemePalette>;

export interface HieGlassMaterialConfig {
  blurPx: number;
  saturation: number;
  refractionRatio: number;
  tintAlphaLight: number;
  tintAlphaDark: number;
}

export const HieGlassMaterials = {
  ULTRA_THIN: { blurPx: 8.0, saturation: 1.25, refractionRatio: 2.5, tintAlphaLight: 0.36, tintAlphaDark: 0.28 },
  REGULAR: { blurPx: 16.0, saturation: 1.44, refractionRatio: 2.5, tintAlphaLight: 0.58, tintAlphaDark: 0.42 },
  CLEAR_LIQUID: { blurPx: 5.5, saturation: 1.56, refractionRatio: 2.8, tintAlphaLight: 0.22, tintAlphaDark: 0.18 },
  THICK: { blurPx: 24.0, saturation: 1.32, refractionRatio: 2.0, tintAlphaLight: 0.78, tintAlphaDark: 0.62 },
} as const satisfies Record<string, HieGlassMaterialConfig>;
