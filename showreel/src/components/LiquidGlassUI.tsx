import React from 'react';
import {
  LayoutGrid,
  ReceiptText,
  TrendingUp,
  Wallet,
  Eye,
  EyeOff,
  Settings,
  ChevronRight,
} from 'lucide-react';
import { LG, getPalette } from '../theme';

export const LiquidMeshScreenBg: React.FC<{ isLight?: boolean; frame: number }> = ({
  isLight = false,
  frame,
}) => {
  const t = frame / 60;
  const dx1 = Math.sin(t * 0.6) * 28;
  const dy1 = Math.cos(t * 0.5) * 22;
  const dx2 = Math.cos(t * 0.55) * 32;
  const dy2 = Math.sin(t * 0.45) * 26;

  return (
    <div
      style={{
        position: 'absolute',
        inset: 0,
        background: isLight
          ? `linear-gradient(180deg, ${LG.light.canvas} 0%, ${LG.light.surface} 55%, ${LG.light.surfaceDeep} 100%)`
          : `linear-gradient(180deg, ${LG.dark.midnightBase} 0%, ${LG.dark.midnightElevated} 55%, ${LG.dark.midnightDeep} 100%)`,
        overflow: 'hidden',
      }}
    >
      {/* Orb 1: Indigo */}
      <div
        style={{
          position: 'absolute',
          left: -60 + dx1,
          top: 40 + dy1,
          width: 310,
          height: 310,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${LG.dark.indigo}${isLight ? '2E' : '6B'} 0%, transparent 72%)`,
          filter: 'blur(52px)',
        }}
      />
      {/* Orb 2: Cyan */}
      <div
        style={{
          position: 'absolute',
          right: -70 + dx2,
          top: 230 + dy2,
          width: 280,
          height: 280,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${LG.dark.cyan}${isLight ? '26' : '5C'} 0%, transparent 72%)`,
          filter: 'blur(52px)',
        }}
      />
      {/* Orb 3: Purple */}
      <div
        style={{
          position: 'absolute',
          left: -50 - dx2 * 0.7,
          bottom: 110 + dy1,
          width: 300,
          height: 300,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${LG.dark.purple}${isLight ? '22' : '54'} 0%, transparent 72%)`,
          filter: 'blur(54px)',
        }}
      />
      {/* Orb 4: Emerald */}
      <div
        style={{
          position: 'absolute',
          right: -40 - dx1 * 0.8,
          bottom: -20 - dy2 * 0.7,
          width: 250,
          height: 250,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${LG.dark.emerald}${isLight ? '20' : '48'} 0%, transparent 72%)`,
          filter: 'blur(48px)',
        }}
      />
    </div>
  );
};

interface LiquidGlassCardProps {
  children: React.ReactNode;
  isLight?: boolean;
  accentColor?: string;
  cornerRadius?: number;
  padding?: number;
  style?: React.CSSProperties;
}

export const LiquidGlassCard: React.FC<LiquidGlassCardProps> = ({
  children,
  isLight = false,
  accentColor,
  cornerRadius = 22,
  padding = 15,
  style,
}) => {
  const p = getPalette(isLight);
  return (
    <div
      style={{
        position: 'relative',
        borderRadius: cornerRadius,
        padding,
        background: isLight
          ? 'linear-gradient(145deg, rgba(255,255,255,0.88) 0%, rgba(255,255,255,0.74) 100%)'
          : 'linear-gradient(145deg, rgba(255,255,255,0.105) 0%, rgba(15,23,42,0.68) 46%, rgba(15,23,42,0.82) 100%)',
        backdropFilter: 'blur(20px)',
        border: `1px solid ${accentColor ? `${accentColor}4A` : p.specularSecondary}`,
        boxShadow: isLight
          ? '0 10px 26px rgba(15, 23, 42, 0.08), inset 0 1px 0 rgba(255, 255, 255, 0.95)'
          : `0 14px 32px rgba(0, 0, 0, 0.34), inset 0 1px 0 rgba(255, 255, 255, 0.24)${
              accentColor ? `, inset 0 0 24px ${accentColor}12` : ''
            }`,
        overflow: 'hidden',
        ...style,
      }}
    >
      {children}
    </div>
  );
};

export const LiquidCardHeader: React.FC<{
  title: string;
  subtitle?: string;
  icon: React.ReactNode;
  iconColor: string;
  actionTitle?: string;
  isLight?: boolean;
}> = ({ title, subtitle, icon, iconColor, actionTitle, isLight = false }) => {
  const p = getPalette(isLight);
  return (
    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 12 }}>
      <div
        style={{
          width: 32,
          height: 32,
          borderRadius: 10,
          background: `${iconColor}24`,
          border: `1px solid ${iconColor}55`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: iconColor,
          flexShrink: 0,
        }}
      >
        {icon}
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', flex: 1, minWidth: 0 }}>
        <span
          style={{
            fontFamily: LG.font.display,
            fontSize: 14,
            fontWeight: 700,
            color: p.textPrimary,
            lineHeight: 1.2,
          }}
        >
          {title}
        </span>
        {subtitle && (
          <span
            style={{
              fontFamily: LG.font.body,
              fontSize: 11,
              color: p.textSecondary,
              lineHeight: 1.25,
            }}
          >
            {subtitle}
          </span>
        )}
      </div>
      {actionTitle && (
        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 2,
            padding: '4px 9px',
            borderRadius: 999,
            background: p.glassFillSubtle,
            border: `1px solid ${p.specularSecondary}`,
            color: iconColor,
            fontFamily: LG.font.display,
            fontSize: 11,
            fontWeight: 600,
          }}
        >
          <span>{actionTitle}</span>
          <ChevronRight size={11} strokeWidth={2.5} />
        </div>
      )}
    </div>
  );
};

export const DapterHeaderUtilityButtons: React.FC<{
  isLight?: boolean;
  isPrivate?: boolean;
}> = ({ isLight = false, isPrivate = false }) => {
  const p = getPalette(isLight);
  const circleStyle: React.CSSProperties = {
    width: 31,
    height: 31,
    borderRadius: '50%',
    background: p.glassFillSubtle,
    border: `1px solid ${p.specularSecondary}`,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
  };

  return (
    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
      <div style={{ ...circleStyle, color: isPrivate ? p.amber : p.textSecondary }}>
        {isPrivate ? <EyeOff size={13} /> : <Eye size={13} />}
      </div>
      <div style={{ ...circleStyle, color: p.textPrimary }}>
        <Settings size={13} />
      </div>
      <div
        style={{
          width: 31,
          height: 31,
          borderRadius: '50%',
          background: `linear-gradient(135deg, ${p.indigo}, ${p.cyan})`,
          border: '1px solid rgba(255,255,255,0.45)',
          boxShadow: `0 4px 12px ${p.cyan}44`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          fontFamily: LG.font.display,
          fontSize: 11.5,
          fontWeight: 800,
          color: '#FFFFFF',
        }}
      >
        AR
      </div>
    </div>
  );
};

export const LiquidGlassTabBar: React.FC<{
  activeIndex: number; // can be fractional for smooth sliding pill!
  isLight?: boolean;
}> = ({ activeIndex, isLight = false }) => {
  const p = getPalette(isLight);
  const tabs = [
    { label: 'Главная', icon: LayoutGrid },
    { label: 'Операции', icon: ReceiptText },
    { label: 'Аналитика', icon: TrendingUp },
    { label: 'Бюджеты', icon: Wallet },
  ];

  const innerWidth = 374 - 16; // 358px
  const slotWidth = innerWidth / 4;
  const pillLeft = 8 + activeIndex * slotWidth;

  return (
    <div
      style={{
        position: 'absolute',
        left: 20,
        right: 20,
        bottom: 20,
        height: 62,
        borderRadius: 999,
        padding: '6px 8px',
        background: isLight
          ? 'rgba(255, 255, 255, 0.84)'
          : 'rgba(15, 23, 42, 0.72)',
        backdropFilter: 'blur(24px)',
        border: `1px solid ${p.specularSecondary}`,
        boxShadow: isLight
          ? '0 14px 32px rgba(15, 23, 42, 0.14), inset 0 1px 0 rgba(255,255,255,0.95)'
          : '0 18px 38px rgba(0, 0, 0, 0.52), inset 0 1px 0 rgba(255,255,255,0.28)',
        display: 'flex',
        alignItems: 'center',
        zIndex: 40,
      }}
    >
      {/* Sliding Liquid Glass Active Pill */}
      <div
        style={{
          position: 'absolute',
          top: 6,
          bottom: 6,
          left: pillLeft,
          width: slotWidth,
          borderRadius: 999,
          background: `linear-gradient(135deg, ${LG.dark.indigo}E8 0%, ${LG.dark.cyan}E8 100%)`,
          border: '1px solid rgba(255, 255, 255, 0.45)',
          boxShadow: `0 6px 18px ${LG.dark.cyan}55`,
        }}
      />

      {tabs.map((tab, idx) => {
        const Icon = tab.icon;
        const dist = Math.abs(activeIndex - idx);
        const isSelected = dist < 0.45;
        return (
          <div
            key={tab.label}
            style={{
              position: 'relative',
              zIndex: 2,
              flex: 1,
              height: '100%',
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 2,
              color: isSelected ? '#FFFFFF' : p.textSecondary,
            }}
          >
            <Icon size={17} strokeWidth={isSelected ? 2.4 : 1.9} />
            <span
              style={{
                fontFamily: LG.font.display,
                fontSize: 9.5,
                fontWeight: isSelected ? 700 : 500,
              }}
            >
              {tab.label}
            </span>
          </div>
        );
      })}
    </div>
  );
};
