// Exact Dapter iOS Liquid Glass Design Language tokens (from LiquidGlassTheme.swift)

export const LG = {
  dark: {
    midnightBase: '#090D16',
    midnightElevated: '#0F172A',
    midnightDeep: '#05070C',
    slateSurface: '#1E293B',
    glassFillSubtle: 'rgba(255, 255, 255, 0.06)',
    glassFillStandard: 'rgba(255, 255, 255, 0.09)',
    glassFillElevated: 'rgba(255, 255, 255, 0.14)',
    glassFillActive: 'rgba(255, 255, 255, 0.20)',
    cardSurface: 'rgba(15, 23, 42, 0.72)',
    specularPrimary: 'rgba(255, 255, 255, 0.36)',
    specularMid: 'rgba(255, 255, 255, 0.07)',
    specularSecondary: 'rgba(255, 255, 255, 0.16)',
    textPrimary: '#FFFFFF',
    textSecondary: '#94A3B8',
    textTertiary: '#7B8CA4',
    cyan: '#06B6D4',
    emerald: '#10B981',
    indigo: '#6366F1',
    purple: '#8B5CF6',
    amber: '#F59E0B',
    crimson: '#EF4444',
    pink: '#EC4899',
  },
  light: {
    canvas: '#F8FAFC',
    surface: '#F1F5F9',
    surfaceDeep: '#E2E8F0',
    glassFillSubtle: 'rgba(15, 23, 42, 0.048)',
    glassFillStandard: 'rgba(255, 255, 255, 0.78)',
    glassFillElevated: 'rgba(255, 255, 255, 0.92)',
    glassFillActive: 'rgba(15, 23, 42, 0.09)',
    cardSurface: 'rgba(255, 255, 255, 0.86)',
    specularPrimary: 'rgba(255, 255, 255, 0.96)',
    specularMid: 'rgba(15, 23, 42, 0.07)',
    specularSecondary: 'rgba(15, 23, 42, 0.13)',
    textPrimary: '#0F172A',
    textSecondary: '#475569',
    textTertiary: '#64748B',
    cyan: '#0891B2',
    emerald: '#059669',
    indigo: '#4F46E5',
    purple: '#7C3AED',
    amber: '#D97706',
    crimson: '#DC2626',
    pink: '#DB2777',
  },
  radii: {
    card: 24,
    hero: 26,
    button: 16,
    pill: 999,
    nested: 16,
    badge: 12,
  },
  font: {
    display:
      '"SF Pro Rounded", "Segoe UI Variable Display", "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    body:
      '"SF Pro Text", "Segoe UI Variable Text", "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
  },
} as const;

export type ThemePalette = typeof LG.dark | typeof LG.light;

export const getPalette = (isLight = false) => (isLight ? LG.light : LG.dark);

export const formatKZT = (amount: number, showSign = false): string => {
  const abs = Math.round(Math.abs(amount));
  const formatted = abs.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
  const sign = showSign ? (amount > 0 ? '+' : amount < 0 ? '−' : '') : amount < 0 ? '−' : '';
  return `${sign}${formatted} ₸`;
};
