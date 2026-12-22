import React from 'react';
import {
  Share,
  PieChart,
  Grid3X3,
  Droplets,
  Sparkles,
  Repeat,
  Flame,
  ArrowUpRight,
  CalendarClock,
  Percent,
} from 'lucide-react';
import { interpolate, spring, useVideoConfig } from 'remotion';
import { LG, formatKZT, getPalette } from '../theme';
import {
  DapterHeaderUtilityButtons,
  LiquidCardHeader,
  LiquidGlassCard,
  LiquidGlassTabBar,
  LiquidMeshScreenBg,
} from '../components/LiquidGlassUI';

interface AnalyticsScreenProps {
  localFrame: number;
  scrollY?: number;
  tabIndex?: number;
  isLight?: boolean;
}

const SEGMENTS = [
  { name: 'Продукты и Еда', amount: 81_200, pct: 0.41, color: '#10B981' },
  { name: 'Транспорт', amount: 43_600, pct: 0.22, color: '#06B6D4' },
  { name: 'Шопинг и Одежда', amount: 39_640, pct: 0.20, color: '#8B5CF6' },
  { name: 'Коммуналка и Связь', amount: 33_800, pct: 0.17, color: '#F59E0B' },
];

// Deterministic 18-column x 7-row spending intensity heatmap
const HEATMAP_COLS = 18;
const HEATMAP_ROWS = 7;
const HEATMAP_VALUES: number[][] = Array.from({ length: HEATMAP_COLS }, (_, c) =>
  Array.from({ length: HEATMAP_ROWS }, (_, r) => {
    const v = Math.sin(c * 1.7 + r * 2.3) * 0.5 + 0.5;
    if (v < 0.24) return 0;
    return Number((0.25 + v * 0.75).toFixed(2));
  })
);

export const AnalyticsScreen: React.FC<AnalyticsScreenProps> = ({
  localFrame,
  scrollY = 0,
  tabIndex = 2,
  isLight = false,
}) => {
  const { fps } = useVideoConfig();
  const p = getPalette(isLight);

  const donutProg = spring({
    frame: Math.max(0, localFrame - 10),
    fps,
    config: { damping: 20, stiffness: 75 },
  });

  const subExpand = spring({
    frame: Math.max(0, localFrame - 68),
    fps,
    config: { damping: 16, stiffness: 120 },
  });

  const R = 64;
  const C = 2 * Math.PI * R;
  let cumulative = 0;

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden' }}>
      <LiquidMeshScreenBg isLight={isLight} frame={localFrame + 700} />

      <div
        style={{
          position: 'relative',
          zIndex: 10,
          padding: '58px 18px 100px 18px',
          display: 'flex',
          flexDirection: 'column',
          gap: 14,
          transform: `translateY(${-scrollY}px)`,
        }}
      >
        {/* 1. Screen Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div>
            <div style={{ fontFamily: LG.font.display, fontSize: 22, fontWeight: 800, color: p.textPrimary }}>
              Аналитика
            </div>
            <div style={{ fontFamily: LG.font.body, fontSize: 11.5, color: p.textSecondary }}>
              Динамика расходов
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <div
              style={{
                width: 31,
                height: 31,
                borderRadius: '50%',
                background: p.glassFillSubtle,
                border: `1px solid ${p.specularSecondary}`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: p.cyan,
              }}
            >
              <Share size={13} />
            </div>
            <DapterHeaderUtilityButtons isLight={isLight} />
          </div>
        </div>

        {/* 2. Period Selector Capsule */}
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
          {['Неделя', 'Месяц', 'Квартал', 'Год'].map((period, idx) => {
            const active = idx === 1;
            return (
              <div
                key={period}
                style={{
                  flex: 1,
                  height: 30,
                  borderRadius: 999,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontFamily: LG.font.display,
                  fontSize: 11.5,
                  fontWeight: active ? 800 : 600,
                  color: active ? '#FFFFFF' : p.textSecondary,
                  background: active ? `linear-gradient(135deg, ${p.indigo}, ${p.cyan})` : 'transparent',
                  boxShadow: active ? `0 4px 12px ${p.cyan}44` : 'none',
                }}
              >
                {period}
              </div>
            );
          })}
        </div>

        {/* 3. KPI Mini Glass Cards Row */}
        <div style={{ display: 'flex', gap: 8 }}>
          {[
            { title: 'Расход', val: '198 240 ₸', badge: 'Месяц', color: p.crimson, icon: ArrowUpRight },
            { title: 'В день', val: '6 608 ₸', badge: '/ день', color: p.cyan, icon: CalendarClock },
            { title: 'Сбережения', val: '59%', badge: '≥ 20%', color: p.emerald, icon: Percent },
          ].map((kpi) => {
            const Icon = kpi.icon;
            return (
              <div
                key={kpi.title}
                style={{
                  flex: 1,
                  padding: '10px 9px',
                  borderRadius: 17,
                  background: isLight ? 'rgba(255,255,255,0.85)' : 'rgba(15, 23, 42, 0.7)',
                  border: `1px solid ${kpi.color}38`,
                  boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.18)',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 5,
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <Icon size={12} color={kpi.color} />
                  <span
                    style={{
                      fontSize: 9,
                      fontWeight: 700,
                      color: kpi.color,
                      background: `${kpi.color}20`,
                      padding: '2px 6px',
                      borderRadius: 999,
                    }}
                  >
                    {kpi.badge}
                  </span>
                </div>
                <div
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 13.5,
                    fontWeight: 800,
                    color: p.textPrimary,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {kpi.val}
                </div>
                <div style={{ fontSize: 10, color: p.textSecondary }}>{kpi.title}</div>
              </div>
            );
          })}
        </div>

        {/* 4. SpendingDistributionChart (Animated Frosted Donut) */}
        <LiquidGlassCard isLight={isLight} accentColor={p.purple}>
          <LiquidCardHeader
            title="Топ категорий"
            subtitle="Распределение за 30 дней"
            icon={<PieChart size={15} />}
            iconColor={p.purple}
            isLight={isLight}
          />

          <div style={{ display: 'flex', justifyContent: 'center', margin: '4px 0 12px 0' }}>
            <div style={{ position: 'relative', width: 164, height: 164 }}>
              <svg width={164} height={164} viewBox="0 0 164 164">
                <circle
                  cx={82}
                  cy={82}
                  r={R}
                  fill="none"
                  stroke={p.glassFillSubtle}
                  strokeWidth={18}
                />
                {SEGMENTS.map((seg) => {
                  const segLen = seg.pct * C * donutProg;
                  const gap = 5;
                  const dash = `${Math.max(0, segLen - gap)} ${C}`;
                  const offset = -cumulative * C * donutProg;
                  cumulative += seg.pct;
                  return (
                    <circle
                      key={seg.name}
                      cx={82}
                      cy={82}
                      r={R}
                      fill="none"
                      stroke={seg.color}
                      strokeWidth={18}
                      strokeLinecap="round"
                      strokeDasharray={dash}
                      strokeDashoffset={offset}
                      transform="rotate(-90 82 82)"
                      style={{ filter: `drop-shadow(0 0 6px ${seg.color}66)` }}
                    />
                  );
                })}
              </svg>
              <div
                style={{
                  position: 'absolute',
                  inset: 0,
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <span style={{ fontSize: 10, fontWeight: 700, color: p.textSecondary, letterSpacing: '0.05em' }}>
                  РАСХОД
                </span>
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 16,
                    fontWeight: 800,
                    color: p.textPrimary,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {formatKZT(Math.round(198_240 * donutProg))}
                </span>
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            {SEGMENTS.map((seg, i) => {
              const isSelected = i === 0 && subExpand > 0.2;
              return (
                <div key={seg.name} style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 8,
                      padding: '8px 10px',
                      borderRadius: 12,
                      background: isSelected ? `${seg.color}22` : p.glassFillSubtle,
                      border: `1px solid ${isSelected ? `${seg.color}77` : p.specularSecondary}`,
                    }}
                  >
                    <span
                      style={{
                        width: 9,
                        height: 9,
                        borderRadius: '50%',
                        background: seg.color,
                        boxShadow: `0 0 8px ${seg.color}`,
                      }}
                    />
                    <span
                      style={{
                        flex: 1,
                        fontFamily: LG.font.display,
                        fontSize: 12,
                        fontWeight: isSelected ? 800 : 600,
                        color: p.textPrimary,
                      }}
                    >
                      {seg.name}
                    </span>
                    <span style={{ fontSize: 11, fontWeight: 700, color: p.textSecondary }}>
                      {Math.round(seg.pct * 100)}%
                    </span>
                    <span
                      style={{
                        fontFamily: LG.font.display,
                        fontSize: 12,
                        fontWeight: 800,
                        color: p.textPrimary,
                        fontVariantNumeric: 'tabular-nums',
                      }}
                    >
                      {formatKZT(seg.amount)}
                    </span>
                  </div>

                  {/* Animated Subcategory Breakdown for Food */}
                  {i === 0 && subExpand > 0.05 && (
                    <div
                      style={{
                        overflow: 'hidden',
                        maxHeight: interpolate(subExpand, [0, 1], [0, 56]),
                        opacity: subExpand,
                        paddingLeft: 14,
                        paddingRight: 10,
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 4,
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 11, color: p.textSecondary }}>
                        <span>• Супермаркеты (Magnum, Arbuz)</span>
                        <span style={{ fontWeight: 700, color: p.textPrimary }}>54 800 ₸</span>
                      </div>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 11, color: p.textSecondary }}>
                        <span>• Кофейни и доставка</span>
                        <span style={{ fontWeight: 700, color: p.textPrimary }}>26 400 ₸</span>
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </LiquidGlassCard>

        {/* 5. 26-Week Spending Heatmap */}
        <LiquidGlassCard isLight={isLight} accentColor={p.emerald}>
          <LiquidCardHeader
            title="Тепловая карта трат"
            subtitle="Интенсивность за 182 дня"
            icon={<Grid3X3 size={15} />}
            iconColor={p.emerald}
            isLight={isLight}
          />
          <div style={{ display: 'flex', gap: 4.5, justifyContent: 'space-between' }}>
            {HEATMAP_VALUES.map((col, cIdx) => (
              <div key={cIdx} style={{ display: 'flex', flexDirection: 'column', gap: 4.5 }}>
                {col.map((intensity, rIdx) => {
                  const wave = interpolate(
                    localFrame - 115 - cIdx * 2 - rIdx * 1.2,
                    [0, 16],
                    [0, 1],
                    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
                  );
                  const activeOpacity = intensity === 0 ? 0.08 : (0.22 + intensity * 0.78) * wave;
                  return (
                    <div
                      key={rIdx}
                      style={{
                        width: 13.5,
                        height: 13.5,
                        borderRadius: 3.5,
                        backgroundColor:
                          intensity === 0
                            ? p.glassFillSubtle
                            : `rgba(16, 185, 129, ${activeOpacity.toFixed(2)})`,
                        boxShadow:
                          intensity > 0.78 && wave > 0.8
                            ? `0 0 6px rgba(16, 185, 129, 0.55)`
                            : 'none',
                      }}
                    />
                  );
                })}
              </div>
            ))}
          </div>
        </LiquidGlassCard>

        {/* 6. Leak Hunter Glass Card */}
        <LiquidGlassCard isLight={isLight} accentColor={p.crimson}>
          <LiquidCardHeader
            title="Охотник за утечками"
            subtitle="Подписки и микро-привычки"
            icon={<Droplets size={15} />}
            iconColor={p.crimson}
            isLight={isLight}
          />
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <div>
              <div style={{ fontSize: 11, color: p.textSecondary }}>Потенциал экономии в год</div>
              <div
                style={{
                  fontFamily: LG.font.display,
                  fontSize: 21,
                  fontWeight: 800,
                  color: p.crimson,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                148 000 ₸
              </div>
            </div>
            <span
              style={{
                padding: '4px 10px',
                borderRadius: 999,
                background: `${p.amber}24`,
                color: p.amber,
                fontFamily: LG.font.display,
                fontSize: 11.5,
                fontWeight: 800,
              }}
            >
              3 / 2
            </span>
          </div>

          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              padding: '8px 10px',
              borderRadius: 12,
              background: p.glassFillSubtle,
              marginBottom: 10,
            }}
          >
            <Sparkles size={13} color={p.cyan} />
            <span style={{ fontFamily: LG.font.display, fontSize: 11.5, fontWeight: 700, color: p.textPrimary }}>
              Эквивалент 2 авиабилетов в Алматы
            </span>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 10,
                padding: '8px 10px',
                borderRadius: 13,
                background: p.glassFillSubtle,
              }}
            >
              <div
                style={{
                  width: 30,
                  height: 30,
                  borderRadius: '50%',
                  background: `${p.purple}28`,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: p.purple,
                }}
              >
                <Repeat size={13} />
              </div>
              <div style={{ flex: 1 }}>
                <div style={{ fontFamily: LG.font.display, fontSize: 12.5, fontWeight: 700, color: p.textPrimary }}>
                  Apple One & YouTube
                </div>
                <div style={{ fontSize: 10.5, color: p.textSecondary }}>Ежемесячно • 6×</div>
              </div>
              <span style={{ fontFamily: LG.font.display, fontSize: 12.5, fontWeight: 800, color: p.textPrimary }}>
                6 490 ₸
              </span>
            </div>

            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 10,
                padding: '8px 10px',
                borderRadius: 13,
                background: p.glassFillSubtle,
              }}
            >
              <div
                style={{
                  width: 30,
                  height: 30,
                  borderRadius: '50%',
                  background: `${p.amber}28`,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: p.amber,
                }}
              >
                <Flame size={13} />
              </div>
              <div style={{ flex: 1 }}>
                <div style={{ fontFamily: LG.font.display, fontSize: 12.5, fontWeight: 700, color: p.textPrimary }}>
                  Кофе с собой
                </div>
                <div style={{ fontSize: 10.5, color: p.textSecondary }}>14× в месяц • микро-утечка</div>
              </div>
              <span style={{ fontFamily: LG.font.display, fontSize: 12.5, fontWeight: 800, color: p.crimson }}>
                26 400 ₸
              </span>
            </div>
          </div>
        </LiquidGlassCard>
      </div>

      <LiquidGlassTabBar activeIndex={tabIndex} isLight={isLight} />
    </div>
  );
};
