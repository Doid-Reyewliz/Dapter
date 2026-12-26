import { staticFile } from 'remotion';

export interface M3Palette {
  background: string;
  surface: string;
  surfaceContainerLowest: string;
  surfaceContainerLow: string;
  surfaceContainer: string;
  surfaceContainerHigh: string;
  surfaceContainerHighest: string;
  primary: string;
  onPrimary: string;
  primaryContainer: string;
  onPrimaryContainer: string;
  secondary: string;
  onSecondary: string;
  secondaryContainer: string;
  onSecondaryContainer: string;
  tertiary: string;
  onTertiary: string;
  tertiaryContainer: string;
  onTertiaryContainer: string;
  onSurface: string;
  onSurfaceVariant: string;
  outline: string;
  outlineVariant: string;
  income: string;
  expense: string;
  mintBadge: string;
  onMintBadge: string;
  peachBadge: string;
  onPeachBadge: string;
  navActivePill: string;
}

export const M3 = {
  brand: {
    blue: '#3B76EF',
    violet: '#7C8CF8',
    iris: '#8FA3F9',
    cyan: '#38BDF8',
    iceBlue: '#C4E4FC',
    emerald: '#4ADE80',
    amber: '#F59E0B',
    rose: '#FDA4AF',
  },

  gemini: {
    blue: '#4285F4',
    indigo: '#6366F1',
    iris: '#8FA3F9',
    cyan: '#38BDF8',
    violet: '#A855F7',
  },

  banks: {
    kaspi: { color: '#F44336', tintDark: '#4D2B35', tintLight: '#FDE8E8', textDark: '#FF7A7A', textLight: '#B91C1C' },
    halyk: { color: '#00A75C', tintDark: '#162D28', tintLight: '#E3F6EC', textDark: '#34D399', textLight: '#03694B' },
    freedom: { color: '#00A887', tintDark: '#122E2D', tintLight: '#E1F5F1', textDark: '#2DD4BF', textLight: '#0B635C' },
    forte: { color: '#941838', tintDark: '#381B29', tintLight: '#FCE7ED', textDark: '#FB7B8E', textLight: '#881337' },
    bereke: { color: '#1B8738', tintDark: '#172E20', tintLight: '#E4F5E9', textDark: '#4ADE80', textLight: '#166534' },
    jusan: { color: '#FF6D00', tintDark: '#3B2618', tintLight: '#FFF0E0', textDark: '#FB923C', textLight: '#9A3412' },
  },

  categories: {
    cafe: '#F57C00',
    groceries: '#00A887',
    transport: '#0288D1',
    tech: '#8B5CF6',
    shopping: '#E91E63',
    salary: '#2E7D32',
    subscriptions: '#7C8CF8',
  },

  dark: {
    background: '#0B0F19',
    surface: '#111827',
    surfaceContainerLowest: '#070A12',
    surfaceContainerLow: '#0F1523',
    surfaceContainer: '#161F33',
    surfaceContainerHigh: '#1E2A44',
    surfaceContainerHighest: '#273656',
    primary: '#8FA3F9',
    onPrimary: '#051B4D',
    primaryContainer: '#1E2F5E',
    onPrimaryContainer: '#DEE9FD',
    secondary: '#A5B4FC',
    onSecondary: '#111452',
    secondaryContainer: '#282D6E',
    onSecondaryContainer: '#E0E7FF',
    tertiary: '#38BDF8',
    onTertiary: '#003547',
    tertiaryContainer: '#074868',
    onTertiaryContainer: '#BAE6FD',
    onSurface: '#F1F5F9',
    onSurfaceVariant: '#A5B4CF',
    outline: '#425278',
    outlineVariant: '#23304E',
    income: '#4ADE80',
    expense: '#FDA4AF',
    mintBadge: '#1E4E3A',
    onMintBadge: '#B7F0D8',
    peachBadge: '#521E19',
    onPeachBadge: '#F8B4A8',
    navActivePill: '#3C4487',
  } as M3Palette,

  light: {
    background: '#F4F7FC',
    surface: '#FFFFFF',
    surfaceContainerLowest: '#FFFFFF',
    surfaceContainerLow: '#EDF2FA',
    surfaceContainer: '#E5EDF8',
    surfaceContainerHigh: '#DCE7F5',
    surfaceContainerHighest: '#D3E0F2',
    primary: '#1D4ED8',
    onPrimary: '#FFFFFF',
    primaryContainer: '#DEE9FD',
    onPrimaryContainer: '#072054',
    secondary: '#4F46E5',
    onSecondary: '#FFFFFF',
    secondaryContainer: '#E0E4FC',
    onSecondaryContainer: '#19195A',
    tertiary: '#075985',
    onTertiary: '#FFFFFF',
    tertiaryContainer: '#D9F0FE',
    onTertiaryContainer: '#023E5E',
    onSurface: '#0F172A',
    onSurfaceVariant: '#475569',
    outline: '#73829C',
    outlineVariant: '#C4D2E6',
    income: '#056B4E',
    expense: '#BE123C',
    mintBadge: '#B7F0D8',
    onMintBadge: '#003822',
    peachBadge: '#F8B4A8',
    onPeachBadge: '#5C1D16',
    navActivePill: '#B8C1F8',
  } as M3Palette,

  font: {
    display: '"Google Sans Flex", "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    body: '"Google Sans Flex", "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
  },
};

export const FONT_FACE_CSS = `
@font-face {
  font-family: 'Google Sans Flex';
  src: url('${staticFile('fonts/google_sans_flex.ttf')}') format('truetype');
  font-weight: 100 900;
  font-style: normal;
  font-display: block;
}
* {
  box-sizing: border-box;
  -webkit-font-smoothing: antialiased;
}
`;

export const formatTenge = (value: number, showPlus = false): string => {
  const absVal = Math.round(Math.abs(value));
  const formatted = absVal.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
  if (value < 0) return `-${formatted} ₸`;
  if (showPlus && value > 0) return `+${formatted} ₸`;
  return `${formatted} ₸`;
};

export const blendCategoryContainer = (hex: string, isDark: boolean): string => {
  const clean = hex.replace('#', '');
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  // Blend with surfaceContainerHigh (#1E2A44 dark or #DCE7F5 light) matching CategoryVisualRegistry
  const br = isDark ? 30 : 220;
  const bg = isDark ? 42 : 231;
  const bb = isDark ? 68 : 245;
  const alpha = isDark ? 0.26 : 0.16;
  const mr = Math.round(br * (1 - alpha) + r * alpha);
  const mg = Math.round(bg * (1 - alpha) + g * alpha);
  const mb = Math.round(bb * (1 - alpha) + b * alpha);
  return `rgb(${mr}, ${mg}, ${mb})`;
};
