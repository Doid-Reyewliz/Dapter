import React from 'react';
import {
  Plus,
  ShoppingCart,
  Car,
  Sparkles,
  Plane,
  PlusCircle,
} from 'lucide-react';
import { spring, useVideoConfig } from 'remotion';
import { LG, formatKZT, getPalette } from '../theme';
import {
  DapterHeaderUtilityButtons,
  LiquidGlassCard,
  LiquidGlassTabBar,
  LiquidMeshScreenBg,
} from '../components/LiquidGlassUI';

interface BudgetsGoalsScreenProps {
  localFrame: number;
  isLight?: boolean;
  tabIndex?: number;
}

export const BudgetsGoalsScreen: React.FC<BudgetsGoalsScreenProps> = ({
  localFrame,
  isLight = false,
  tabIndex = 3,
}) => {
  const { fps } = useVideoConfig();
  const p = getPalette(isLight);

  const barProg = spring({
    frame: Math.max(0, localFrame - 8),
    fps,
    config: { damping: 18, stiffness: 85 },
  });

  const budgets = [
    {
      name: 'Продукты и Еда',
      spent: 81_200,
      limit: 150_000,
      rollover: 12_000,
      pct: 54,
      color: '#10B981',
      status: 'ok' as const,
      icon: ShoppingCart,
    },
    {
      name: 'Транспорт',
      spent: 43_600,
      limit: 50_000,
      rollover: 0,
      pct: 87,
      color: '#06B6D4',
      status: 'warn' as const,
      icon: Car,
    },
  ];

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden' }}>
      <LiquidMeshScreenBg isLight={isLight} frame={localFrame + 1100} />

      <div
        style={{
          position: 'relative',
          zIndex: 10,
          padding: '58px 18px 100px 18px',
          display: 'flex',
          flexDirection: 'column',
          gap: 13,
        }}
      >
        {/* 1. Screen Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div>
            <div style={{ fontFamily: LG.font.display, fontSize: 22, fontWeight: 800, color: p.textPrimary }}>
              Бюджеты
            </div>
            <div style={{ fontFamily: LG.font.body, fontSize: 11.5, color: p.textSecondary }}>
              Лимиты, цели и подписки
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <div
              style={{
                width: 31,
                height: 31,
                borderRadius: '50%',
                background: `linear-gradient(135deg, ${p.indigo}, ${p.cyan})`,
                boxShadow: `0 4px 12px ${p.cyan}44`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: '#FFFFFF',
              }}
            >
              <Plus size={15} strokeWidth={2.8} />
            </div>
            <DapterHeaderUtilityButtons isLight={isLight} />
          </div>
        </div>

        {/* 2. Segmented Toggle */}
        <div
          style={{
            display: 'flex',
            gap: 4,
            padding: 4,
            borderRadius: 999,
            background: p.glassFillSubtle,
            border: `1px solid ${p.specularSecondary}`,
          }}
        >
          {['Бюджеты', 'Цели', 'Платежи', 'Пауза'].map((tab, i) => {
            const active = i === 0;
            return (
              <div
                key={tab}
                style={{
                  flex: 1,
                  height: 30,
                  borderRadius: 999,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontFamily: LG.font.display,
                  fontSize: 11,
                  fontWeight: active ? 800 : 600,
                  color: active ? '#FFFFFF' : p.textSecondary,
                  background: active ? `linear-gradient(135deg, ${p.indigo}, ${p.cyan})` : 'transparent',
                  boxShadow: active ? `0 4px 12px ${p.cyan}44` : 'none',
                }}
              >
                {tab}
              </div>
            );
          })}
        </div>

        {/* 3. Overall Monthly Limit Hero Card */}
        <LiquidGlassCard isLight={isLight} accentColor={p.cyan} cornerRadius={22} padding={14}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 10 }}>
            <div>
              <div style={{ fontSize: 11.5, color: p.textSecondary, marginBottom: 2 }}>
                Месячный лимит
              </div>
              <div
                style={{
                  fontFamily: LG.font.display,
                  fontSize: 18.5,
                  fontWeight: 800,
                  color: p.textPrimary,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                198 240 ₸{' '}
                <span style={{ color: p.textSecondary, fontWeight: 600, fontSize: 14 }}>
                  / 360 000 ₸
                </span>
              </div>
            </div>
            <span
              style={{
                padding: '4px 9px',
                borderRadius: 999,
                background: `${p.emerald}22`,
                color: p.emerald,
                fontFamily: LG.font.display,
                fontSize: 12,
                fontWeight: 800,
              }}
            >
              55%
            </span>
          </div>
          <div style={{ height: 9, borderRadius: 999, background: p.glassFillSubtle, overflow: 'hidden' }}>
            <div
              style={{
                width: `${55 * barProg}%`,
                height: '100%',
                borderRadius: 999,
                background: `linear-gradient(90deg, ${p.indigo}, ${p.cyan}, ${p.emerald})`,
              }}
            />
          </div>
        </LiquidGlassCard>

        {/* 4. Budget Glass Rows (with consistent category colors & rollover badge) */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
          {budgets.map((b) => {
            const Icon = b.icon;
            const barGrad =
              b.status === 'warn'
                ? `linear-gradient(90deg, ${p.amber}, #D97706)`
                : `linear-gradient(90deg, ${p.cyan}, ${p.emerald})`;
            return (
              <LiquidGlassCard
                key={b.name}
                isLight={isLight}
                accentColor={b.status === 'warn' ? p.amber : undefined}
                cornerRadius={18}
                padding={13}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 9 }}>
                  <div
                    style={{
                      width: 36,
                      height: 36,
                      borderRadius: '50%',
                      background: `${b.color}24`,
                      border: `1px solid ${b.color}55`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: b.color,
                      flexShrink: 0,
                    }}
                  >
                    <Icon size={16} />
                  </div>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ fontFamily: LG.font.display, fontSize: 13.5, fontWeight: 700, color: p.textPrimary }}>
                      {b.name}
                    </div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <span
                        style={{
                          fontSize: 11,
                          fontWeight: 600,
                          color: b.status === 'warn' ? p.amber : p.textSecondary,
                        }}
                      >
                        {b.pct}% потрачено
                      </span>
                      {b.rollover > 0 && (
                        <span
                          style={{
                            fontSize: 9.5,
                            fontWeight: 800,
                            color: p.emerald,
                            background: `${p.emerald}20`,
                            padding: '1px 6px',
                            borderRadius: 999,
                          }}
                        >
                          +{formatKZT(b.rollover)}
                        </span>
                      )}
                    </div>
                  </div>
                  <div style={{ textAlign: 'right' }}>
                    <div
                      style={{
                        fontFamily: LG.font.display,
                        fontSize: 13,
                        fontWeight: 800,
                        color: p.textPrimary,
                        fontVariantNumeric: 'tabular-nums',
                      }}
                    >
                      {formatKZT(b.spent)}
                    </div>
                    <div style={{ fontSize: 10, color: p.textTertiary }}>/ {formatKZT(b.limit)}</div>
                  </div>
                </div>
                <div style={{ height: 7, borderRadius: 999, background: p.glassFillSubtle, overflow: 'hidden' }}>
                  <div
                    style={{
                      width: `${b.pct * barProg}%`,
                      height: '100%',
                      borderRadius: 999,
                      background: barGrad,
                    }}
                  />
                </div>
              </LiquidGlassCard>
            );
          })}
        </div>

        {/* 5. Savings Goal Glass Card */}
        <LiquidGlassCard isLight={isLight} accentColor={p.purple} cornerRadius={22} padding={14}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 11 }}>
            <div
              style={{
                width: 38,
                height: 38,
                borderRadius: '50%',
                background: `${p.purple}24`,
                border: `1px solid ${p.purple}55`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: p.purple,
              }}
            >
              <Plane size={17} />
            </div>
            <div style={{ flex: 1 }}>
              <div style={{ fontFamily: LG.font.display, fontSize: 14.5, fontWeight: 800, color: p.textPrimary }}>
                Отпуск в Токио
              </div>
              <div style={{ fontSize: 11, color: p.textSecondary }}>48 дн. до цели</div>
            </div>
            <span
              style={{
                padding: '4px 9px',
                borderRadius: 999,
                background: `${p.purple}22`,
                border: `1px solid ${p.purple}44`,
                color: p.purple,
                fontFamily: LG.font.display,
                fontSize: 12.5,
                fontWeight: 800,
              }}
            >
              74%
            </span>
          </div>

          <div style={{ height: 10, borderRadius: 999, background: p.glassFillSubtle, overflow: 'hidden', marginBottom: 10 }}>
            <div
              style={{
                width: `${74 * barProg}%`,
                height: '100%',
                borderRadius: 999,
                background: `linear-gradient(90deg, ${p.purple}, ${p.cyan})`,
              }}
            />
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 11 }}>
            <div>
              <div style={{ fontSize: 10, color: p.textSecondary }}>Накоплено</div>
              <div style={{ fontFamily: LG.font.display, fontSize: 14.5, fontWeight: 800, color: p.textPrimary }}>
                1 110 000 ₸
              </div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <div style={{ fontSize: 10, color: p.textSecondary }}>Цель</div>
              <div style={{ fontFamily: LG.font.display, fontSize: 13.5, fontWeight: 700, color: p.textSecondary }}>
                1 500 000 ₸
              </div>
            </div>
          </div>

          <div
            style={{
              height: 36,
              borderRadius: 12,
              background: `linear-gradient(135deg, ${p.purple}, ${p.indigo})`,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 6,
              color: '#FFFFFF',
              fontFamily: LG.font.display,
              fontSize: 12.5,
              fontWeight: 700,
              boxShadow: `0 6px 16px ${p.purple}44`,
            }}
          >
            <PlusCircle size={14} />
            <span>Пополнить цель</span>
          </div>
        </LiquidGlassCard>

        {/* Compact Theme / Privacy Chip */}
        <div style={{ display: 'flex', justifyContent: 'center' }}>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '5px 12px',
              borderRadius: 999,
              background: p.glassFillSubtle,
              border: `1px solid ${p.specularSecondary}`,
              fontSize: 10.5,
              fontWeight: 700,
              color: p.textSecondary,
            }}
          >
            <Sparkles size={11} color={p.cyan} />
            <span>{isLight ? 'Светлая тема Liquid Glass' : 'Тёмная тема Liquid Glass'}</span>
          </div>
        </div>
      </div>

      <LiquidGlassTabBar activeIndex={tabIndex} isLight={isLight} />
    </div>
  );
};
