import React from 'react';
import {
  LayoutGrid,
  ReceiptText,
  BarChart2,
  Wallet,
  Plus,
  ChevronUp,
} from 'lucide-react';
import { Img, interpolate, staticFile } from 'remotion';
import { M3, M3Palette } from '../theme';

/* ============================================================================
 * Dapy 2.5D/3D Mascot Renderer (authentic PNG assets from Dapter Android)
 * ============================================================================ */
export type DapyMood = 'idle' | 'thinking' | 'speaking' | 'happy';

const DAPY_FILES: Record<DapyMood, string> = {
  idle: 'assets/dapy_widget_idle.png',
  thinking: 'assets/dapy_widget_thinking.png',
  speaking: 'assets/dapy_widget_speaking.png',
  happy: 'assets/dapy_widget_happy.png',
};

export const DapyMascot: React.FC<{
  mood?: DapyMood;
  size?: number;
  floatOffset?: number;
  style?: React.CSSProperties;
}> = ({ mood = 'idle', size = 44, floatOffset = 0, style }) => {
  return (
    <Img
      src={staticFile(DAPY_FILES[mood])}
      style={{
        width: size,
        height: size,
        objectFit: 'contain',
        transform: `translateY(${floatOffset}px)`,
        ...style,
      }}
    />
  );
};

/* ============================================================================
 * Kazakhstan Bank Brand Logo (authentic WebP assets from Dapter Android)
 * ============================================================================ */
export type BankBrandId =
  | 'kaspi'
  | 'halyk'
  | 'freedom'
  | 'forte'
  | 'bereke'
  | 'jusan'
  | 'bcc'
  | 'eubank';

const BANK_FILES: Record<BankBrandId, string> = {
  kaspi: 'assets/ic_bank_kaspi.webp',
  halyk: 'assets/ic_bank_halyk.webp',
  freedom: 'assets/ic_bank_freedom.webp',
  forte: 'assets/ic_bank_forte.webp',
  bereke: 'assets/ic_bank_bereke.webp',
  jusan: 'assets/ic_bank_jusan.webp',
  bcc: 'assets/ic_bank_bcc.webp',
  eubank: 'assets/ic_bank_eubank.webp',
};

export const BankLogo: React.FC<{ brand: BankBrandId; size?: number }> = ({
  brand,
  size = 24,
}) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: '50%',
      overflow: 'hidden',
      background: '#FFFFFF',
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'center',
      flexShrink: 0,
    }}
  >
    <Img
      src={staticFile(BANK_FILES[brand])}
      style={{ width: size, height: size, objectFit: 'cover' }}
    />
  </div>
);

/* ============================================================================
 * M3 Expressive Top Header (Greeting / Title + Dapy AI Button + Avatar)
 * ============================================================================ */
export const DapterTopHeader: React.FC<{
  eyebrow?: string;
  title: string;
  isDark?: boolean;
  rightSlot?: React.ReactNode;
  dapyGlow?: number;
  dapyMood?: DapyMood;
}> = ({ eyebrow, title, isDark = true, rightSlot, dapyGlow = 0, dapyMood = 'idle' }) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        padding: '54px 18px 12px',
      }}
    >
      <div style={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
        {eyebrow && (
          <div
            style={{
              fontFamily: M3.font.display,
              fontSize: 10.5,
              fontWeight: 700,
              letterSpacing: '0.1em',
              color: c.primary,
              textTransform: 'uppercase',
            }}
          >
            {eyebrow}
          </div>
        )}
        <div
          style={{
            fontFamily: M3.font.display,
            fontSize: 25,
            fontWeight: 800,
            letterSpacing: '-0.025em',
            color: c.onSurface,
            lineHeight: 1.15,
          }}
        >
          {title}
        </div>
      </div>

      <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
        {rightSlot}
        {/* Dapy AI Entry Button (exact v2.0.1 TopAppBar slot) */}
        <div
          style={{
            width: 40,
            height: 40,
            borderRadius: '50%',
            background: c.secondaryContainer,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            boxShadow:
              dapyGlow > 0.05
                ? `0 0 ${18 * dapyGlow}px ${M3.gemini.blue}AA, 0 0 0 2px ${M3.brand.iris}`
                : 'none',
          }}
        >
          <DapyMascot mood={dapyMood} size={30} />
        </div>
        {/* Profile Avatar Circle */}
        <div
          style={{
            width: 40,
            height: 40,
            borderRadius: '50%',
            background: c.surfaceContainerHigh,
            color: c.onSurface,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            fontFamily: M3.font.display,
            fontSize: 13.5,
            fontWeight: 700,
          }}
        >
          AL
        </div>
      </div>
    </div>
  );
};

/* ============================================================================
 * M3 Expressive 14dp Progress Track with 4dp Gap & Stop-Dot
 * (Exact match to HomeBalanceHeroCard.kt & docs/screenshots/dashboard.png)
 * ============================================================================ */
export const M3ProgressTrack: React.FC<{
  progress: number; // 0..1
  fillColor?: string;
  trackColor?: string;
  height?: number;
}> = ({
  progress,
  fillColor = M3.dark.primary,
  trackColor = 'rgba(255,255,255,0.1)',
  height = 13,
}) => {
  const clamped = Math.max(0, Math.min(1, progress));
  const pct = clamped * 100;
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        gap: clamped > 0.01 && clamped < 0.96 ? 4 : 0,
        height,
        width: '100%',
      }}
    >
      {clamped > 0.005 && (
        <div
          style={{
            width: `${pct}%`,
            height,
            borderRadius: 999,
            backgroundColor: fillColor,
            flexShrink: 0,
          }}
        />
      )}
      {clamped < 0.97 && (
        <div
          style={{
            flex: 1,
            height,
            borderRadius: 999,
            backgroundColor: trackColor,
            position: 'relative',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'flex-end',
          }}
        >
          <div
            style={{
              width: Math.max(6, height * 0.72),
              height: Math.max(6, height * 0.72),
              borderRadius: '50%',
              backgroundColor: fillColor,
              marginRight: 2,
              opacity: 0.9,
            }}
          />
        </div>
      )}
    </div>
  );
};

/* ============================================================================
 * v2.0.1 Compact Floating M3 Expressive Bottom Navigation Bar + Detached FAB
 * (Exact match to commit 291005f ExpressiveBottomNav.kt!)
 * ============================================================================ */
const NAV_TABS = [
  { id: 0, label: 'Обзор', Icon: LayoutGrid },
  { id: 1, label: 'Операции', Icon: ReceiptText },
  { id: 2, label: 'Аналитика', Icon: BarChart2 },
  { id: 3, label: 'Бюджет', Icon: Wallet },
];

export const ExpressiveBottomNav: React.FC<{
  activeTab: number; // 0=Dashboard, 1=Transactions, 2=Analytics, 3=Budgets (can be continuous float)
  isDark?: boolean;
  fabPress?: number; // 0..1 bounce
}> = ({ activeTab, isDark = true, fabPress = 0 }) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;
  const roundedActive = Math.round(activeTab);
  const isTransactions = roundedActive === 1;

  const fabScale = interpolate(fabPress, [0, 0.5, 1], [1, 0.88, 1]);

  return (
    <div
      style={{
        position: 'absolute',
        left: 0,
        right: 0,
        bottom: 0,
        padding: '18px 16px 22px',
        background: `linear-gradient(180deg, transparent 0%, ${c.background}CC 45%, ${c.background} 100%)`,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 11,
        zIndex: 40,
      }}
    >
      {/* Official M3 HorizontalFloatingToolbar (56px height, CircleShape, surfaceContainerHigh, zero border) */}
      <div
        style={{
          height: 56,
          padding: '4px 5px',
          borderRadius: 999,
          backgroundColor: c.surfaceContainerHigh,
          boxShadow: isDark
            ? '0 10px 28px rgba(0,0,0,0.52)'
            : '0 8px 22px rgba(15,23,42,0.14)',
          display: 'flex',
          alignItems: 'center',
          gap: 3,
        }}
      >
        {NAV_TABS.map((tab) => {
          const weight = Math.max(0, 1 - Math.abs(activeTab - tab.id));
          const isSelected = weight > 0.5;
          const Icon = tab.Icon;

          return (
            <div
              key={tab.id}
              style={{
                height: 46,
                borderRadius: 999,
                padding: isSelected ? '0 14px' : '0 12px',
                backgroundColor: isSelected ? c.navActivePill : 'transparent',
                color: isSelected ? c.onSecondaryContainer : c.onSurfaceVariant,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: isSelected ? 6 : 0,
                transition: 'none',
              }}
            >
              <Icon
                size={isSelected ? 19 : 21}
                strokeWidth={isSelected ? 2.4 : 2}
                style={{ transform: `scale(${1 + 0.08 * weight})` }}
              />
              {weight > 0.25 && (
                <span
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 12.5,
                    fontWeight: 700,
                    letterSpacing: '-0.01em',
                    whiteSpace: 'nowrap',
                    opacity: interpolate(weight, [0.25, 0.85], [0, 1], {
                      extrapolateLeft: 'clamp',
                      extrapolateRight: 'clamp',
                    }),
                  }}
                >
                  {tab.label}
                </span>
              )}
            </div>
          );
        })}
      </div>

      {/* Detached 56px Vibrant Contextual FAB (16px rounded square, zero border) */}
      <div
        style={{
          width: 56,
          height: 56,
          borderRadius: 17,
          backgroundColor: c.tertiaryContainer,
          color: c.onTertiaryContainer,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          boxShadow: isDark
            ? '0 10px 24px rgba(0,0,0,0.45)'
            : '0 8px 20px rgba(7,89,133,0.18)',
          transform: `scale(${fabScale})`,
          flexShrink: 0,
        }}
      >
        {isTransactions ? (
          <ChevronUp size={25} strokeWidth={2.5} />
        ) : (
          <Plus size={25} strokeWidth={2.5} />
        )}
      </div>
    </div>
  );
};
