import React from 'react';
import {
  Calendar,
  ChevronDown,
  Sparkles,
  TrendingUp,
  BarChart2,
} from 'lucide-react';
import { interpolate } from 'remotion';
import { M3, M3Palette } from '../theme';
import {
  BankLogo,
  DapyMascot,
  ExpressiveBottomNav,
} from '../components/M3ExpressiveUI';

interface AnalyticsScreenProps {
  isDark?: boolean;
  chartDrawProgress?: number; // 0..1 animated SVG trajectory
  scrollY?: number;
  heatmapProgress?: number; // 0..1 cascade cells
  activeNavTab?: number;
}

// Deterministic 14x5 cashflow heatmap intensities for visual polish
const HEATMAP_CELLS = [
  1, 2, 0, 3, 2, 1, 2, 3, 1, 0, 2, 3, 2, 1,
  2, 1, 3, 2, 0, 2, 1, 2, 3, 2, 1, 2, 0, 3,
  0, 2, 1, 3, 2, 2, 0, 1, 2, 3, 2, 1, 2, 2,
  1, 3, 2, 1, 2, 0, 3, 2, 1, 2, 3, 1, 2, 0,
  2, 1, 0, 2, 3, 2, 1, 0, 2, 1, 2, 3, 2, 3,
];

export const AnalyticsScreen: React.FC<AnalyticsScreenProps> = ({
  isDark = true,
  chartDrawProgress = 1,
  scrollY = 0,
  heatmapProgress = 1,
  activeNavTab = 2,
}) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;

  // Smooth bell/wave trajectory curve matching docs/screenshots/analytics.png
  const curvePath =
    'M 18 110 L 96 110 C 122 110, 134 26, 166 26 C 198 26, 210 110, 236 110 L 316 110';
  const areaPath = `${curvePath} L 316 124 L 18 124 Z`;
  const pathLength = 420;
  const dashOffset = interpolate(chartDrawProgress, [0, 1], [pathLength, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const peakDotScale = interpolate(chartDrawProgress, [0.42, 0.62], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <div
      style={{
        position: 'relative',
        width: '100%',
        height: '100%',
        backgroundColor: c.background,
        color: c.onSurface,
        overflow: 'hidden',
        fontFamily: M3.font.body,
      }}
    >
      <div
        style={{
          transform: `translateY(${-scrollY}px)`,
          paddingBottom: 112,
        }}
      >
        {/* Top Bar matching docs/screenshots/analytics.png */}
        <div
          style={{
            padding: '54px 16px 12px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 8,
          }}
        >
          <span
            style={{
              fontFamily: M3.font.display,
              fontSize: 22,
              fontWeight: 800,
              letterSpacing: '-0.02em',
            }}
          >
            Аналитика
          </span>

          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '7px 11px',
              borderRadius: 999,
              backgroundColor: c.surfaceContainerHigh,
              fontFamily: M3.font.display,
              fontSize: 12,
              fontWeight: 700,
              color: c.onSurface,
            }}
          >
            <Calendar size={13} color={c.primary} />
            <span>декабрь 2026</span>
            <ChevronDown size={13} color={c.onSurfaceVariant} />
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
            <div
              style={{
                width: 36,
                height: 36,
                borderRadius: '50%',
                backgroundColor: c.secondaryContainer,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              <DapyMascot mood="idle" size={26} />
            </div>
            <div
              style={{
                width: 36,
                height: 36,
                borderRadius: '50%',
                backgroundColor: c.surfaceContainerHigh,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontFamily: M3.font.display,
                fontSize: 12.5,
                fontWeight: 700,
              }}
            >
              AL
            </div>
          </div>
        </div>

        <div style={{ padding: '0 16px', display: 'flex', flexDirection: 'column', gap: 12 }}>
          {/* Bank Filter Pills */}
          <div style={{ display: 'flex', gap: 8, overflow: 'hidden' }}>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 6,
                padding: '8px 13px',
                borderRadius: 999,
                backgroundColor: c.primary,
                color: c.onPrimary,
                fontFamily: M3.font.display,
                fontSize: 12,
                fontWeight: 700,
                flexShrink: 0,
              }}
            >
              <span
                style={{
                  width: 6,
                  height: 6,
                  borderRadius: '50%',
                  backgroundColor: c.onPrimary,
                }}
              />
              <span>Все счета</span>
            </div>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 6,
                padding: '7px 12px',
                borderRadius: 999,
                backgroundColor: isDark ? M3.banks.kaspi.tintDark : M3.banks.kaspi.tintLight,
                color: c.onSurface,
                fontFamily: M3.font.display,
                fontSize: 11.5,
                fontWeight: 700,
                flexShrink: 0,
                fontVariantNumeric: 'tabular-nums',
              }}
            >
              <BankLogo brand="kaspi" size={17} />
              <span>Kaspi Gold 377 530 ₸</span>
            </div>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 6,
                padding: '7px 12px',
                borderRadius: 999,
                backgroundColor: isDark ? M3.banks.halyk.tintDark : M3.banks.halyk.tintLight,
                color: c.onSurface,
                fontFamily: M3.font.display,
                fontSize: 11.5,
                fontWeight: 700,
                flexShrink: 0,
              }}
            >
              <BankLogo brand="halyk" size={17} />
              <span>Halyk</span>
            </div>
          </div>

          {/* Monthly Recap Banner (exact analytics.png) */}
          <div
            style={{
              borderRadius: 22,
              backgroundColor: c.primaryContainer,
              padding: '13px 14px',
              display: 'flex',
              alignItems: 'center',
              gap: 11,
            }}
          >
            <div
              style={{
                width: 38,
                height: 38,
                borderRadius: '50%',
                backgroundColor: c.primary,
                color: c.onPrimary,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              <Sparkles size={18} strokeWidth={2.3} />
            </div>
            <div style={{ flex: 1, minWidth: 0 }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 13.5,
                  fontWeight: 700,
                  color: c.onPrimaryContainer,
                }}
              >
                Итоги месяца
              </div>
              <div style={{ fontSize: 11, color: c.onPrimaryContainer, opacity: 0.85 }}>
                Карточки за декабрь + экспорт PNG и PDF
              </div>
            </div>
            <div
              style={{
                padding: '6px 12px',
                borderRadius: 999,
                backgroundColor: c.primary,
                color: c.onPrimary,
                fontFamily: M3.font.display,
                fontSize: 11.5,
                fontWeight: 700,
                flexShrink: 0,
              }}
            >
              Открыть
            </div>
          </div>

          {/* 3 KPI Bento Cards */}
          <div style={{ display: 'flex', gap: 8 }}>
            {[
              { label: 'Всего трат', val: '65 310 ₸', sub: '4 категории', accent: false },
              { label: 'В среднем/д', val: '2 840 ₸', sub: 'День 23', accent: false },
              { label: 'Топ расход', val: 'Кафе', sub: '47% от общего', accent: true },
            ].map((kpi) => (
              <div
                key={kpi.label}
                style={{
                  flex: 1,
                  borderRadius: 20,
                  backgroundColor: c.surfaceContainer,
                  padding: '11px 10px',
                }}
              >
                <div style={{ fontSize: 10.5, color: c.onSurfaceVariant, marginBottom: 4 }}>
                  {kpi.label}
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 15,
                    fontWeight: 800,
                    color: kpi.accent ? c.primary : c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                    marginBottom: 3,
                  }}
                >
                  {kpi.val}
                </div>
                <div style={{ fontSize: 10, color: c.onSurfaceVariant }}>{kpi.sub}</div>
              </div>
            ))}
          </div>

          {/* Daily Spending Habits Card (exact analytics.png) */}
          <div
            style={{
              borderRadius: 24,
              backgroundColor: c.surfaceContainer,
              padding: '15px 14px',
              display: 'flex',
              flexDirection: 'column',
              gap: 11,
            }}
          >
            {/* Header */}
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <div
                  style={{
                    width: 34,
                    height: 34,
                    borderRadius: '50%',
                    backgroundColor: c.primaryContainer,
                    color: c.primary,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  <TrendingUp size={17} strokeWidth={2.4} />
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 14.5,
                    fontWeight: 800,
                    lineHeight: 1.2,
                  }}
                >
                  Привычки
                  <br />
                  ежедневных трат
                </div>
              </div>

              <div
                style={{
                  display: 'flex',
                  padding: 3,
                  borderRadius: 12,
                  backgroundColor: c.surfaceContainerLow,
                  gap: 2,
                }}
              >
                <div
                  style={{
                    width: 30,
                    height: 28,
                    borderRadius: 9,
                    backgroundColor: c.surfaceContainerHigh,
                    color: c.primary,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  <TrendingUp size={14} />
                </div>
                <div
                  style={{
                    width: 30,
                    height: 28,
                    borderRadius: 9,
                    color: c.onSurfaceVariant,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  <BarChart2 size={14} />
                </div>
              </div>
            </div>

            {/* M3 Segmented Period Buttons */}
            <div style={{ display: 'flex', gap: 3 }}>
              <div
                style={{
                  flex: 1,
                  height: 36,
                  borderRadius: '18px 6px 6px 18px',
                  backgroundColor: c.primary,
                  color: c.onPrimary,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontFamily: M3.font.display,
                  fontSize: 12.5,
                  fontWeight: 700,
                }}
              >
                Неделя
              </div>
              <div
                style={{
                  flex: 1,
                  height: 36,
                  borderRadius: 6,
                  backgroundColor: c.secondaryContainer,
                  color: c.onSecondaryContainer,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontFamily: M3.font.display,
                  fontSize: 12.5,
                  fontWeight: 700,
                }}
              >
                Месяц
              </div>
              <div
                style={{
                  flex: 1,
                  height: 36,
                  borderRadius: '6px 18px 18px 6px',
                  backgroundColor: c.secondaryContainer,
                  color: c.onSecondaryContainer,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontFamily: M3.font.display,
                  fontSize: 12.5,
                  fontWeight: 700,
                }}
              >
                Свой
              </div>
            </div>

            {/* Mini Stat Tiles */}
            <div style={{ display: 'flex', gap: 7 }}>
              {[
                { label: 'СРЕДН. / ДЕНЬ', val: '2.6k ₸', color: c.onSurface },
                { label: 'ПИК ДНЯ', val: '18.5k ₸', color: c.primary },
                { label: 'БЕЗ ТРАТ', val: '6 дн', color: c.onSurface },
              ].map((s) => (
                <div
                  key={s.label}
                  style={{
                    flex: 1,
                    borderRadius: 16,
                    backgroundColor: c.surfaceContainerLow,
                    padding: '9px 9px',
                  }}
                >
                  <div
                    style={{
                      fontSize: 9,
                      fontWeight: 700,
                      letterSpacing: '0.05em',
                      color: c.onSurfaceVariant,
                      marginBottom: 4,
                    }}
                  >
                    {s.label}
                  </div>
                  <div
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 14,
                      fontWeight: 800,
                      color: s.color,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    {s.val}
                  </div>
                </div>
              ))}
            </div>

            {/* Spending Trajectory Animated Chart */}
            <div>
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  marginBottom: 7,
                }}
              >
                <span style={{ fontFamily: M3.font.display, fontSize: 12.5, fontWeight: 700 }}>
                  Траектория трат
                </span>
                <span
                  style={{
                    padding: '3px 9px',
                    borderRadius: 999,
                    backgroundColor: c.primaryContainer,
                    color: c.onPrimaryContainer,
                    fontSize: 10.5,
                    fontWeight: 700,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  СРЕДН: 2.6k ₸
                </span>
              </div>

              <div
                style={{
                  borderRadius: 18,
                  backgroundColor: c.surfaceContainerLow,
                  padding: '8px 6px 6px',
                }}
              >
                <svg width="100%" viewBox="0 0 334 142" style={{ display: 'block' }}>
                  <defs>
                    <linearGradient id="trajGrad" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor={c.primary} stopOpacity="0.45" />
                      <stop offset="100%" stopColor={c.primary} stopOpacity="0" />
                    </linearGradient>
                  </defs>

                  {/* Dashed Average Line */}
                  <line
                    x1="14"
                    y1="96"
                    x2="320"
                    y2="96"
                    stroke={c.outline}
                    strokeWidth="1.2"
                    strokeDasharray="4 4"
                    opacity="0.7"
                  />

                  {/* Area under curve */}
                  <path d={areaPath} fill="url(#trajGrad)" opacity={chartDrawProgress * 0.9} />

                  {/* Animated Trajectory Line */}
                  <path
                    d={curvePath}
                    fill="none"
                    stroke={c.primary}
                    strokeWidth="3.2"
                    strokeLinecap="round"
                    strokeDasharray={pathLength}
                    strokeDashoffset={dashOffset}
                  />

                  {/* Glowing Peak Marker */}
                  <g transform={`translate(166, 26) scale(${peakDotScale})`}>
                    <circle r="10" fill={c.primary} opacity="0.24" />
                    <circle r="5" fill={c.surfaceContainerLow} stroke={c.primary} strokeWidth="2.8" />
                  </g>

                  {/* Average badge */}
                  <g transform="translate(274, 70)">
                    <rect width="46" height="19" rx="6" fill={c.primaryContainer} />
                    <text
                      x="23"
                      y="13"
                      textAnchor="middle"
                      fill={c.onPrimaryContainer}
                      fontSize="10"
                      fontWeight="700"
                      fontFamily={M3.font.display}
                    >
                      2.6k
                    </text>
                  </g>

                  {/* X-axis dates */}
                  <text x="18" y="136" fill={c.onSurfaceVariant} fontSize="10" fontFamily={M3.font.display}>
                    17.12
                  </text>
                  <text
                    x="166"
                    y="136"
                    textAnchor="middle"
                    fill={c.onSurfaceVariant}
                    fontSize="10"
                    fontFamily={M3.font.display}
                  >
                    20.12
                  </text>
                  <text
                    x="316"
                    y="136"
                    textAnchor="end"
                    fill={c.onSurfaceVariant}
                    fontSize="10"
                    fontFamily={M3.font.display}
                  >
                    23.12
                  </text>
                </svg>
              </div>
            </div>
          </div>

          {/* 26-Week Cashflow Heatmap (Revealed cleanly on scroll!) */}
          <div
            style={{
              borderRadius: 24,
              backgroundColor: c.surfaceContainer,
              padding: '14px',
            }}
          >
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                marginBottom: 10,
              }}
            >
              <span style={{ fontFamily: M3.font.display, fontSize: 13.5, fontWeight: 700 }}>
                Тепловая карта кэшфлоу
              </span>
              <span style={{ fontSize: 11, color: c.income, fontWeight: 700 }}>26 недель</span>
            </div>
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(14, 1fr)',
                gap: 4.5,
              }}
            >
              {HEATMAP_CELLS.map((lvl, idx) => {
                const cellOp = interpolate(
                  heatmapProgress,
                  [(idx % 14) * 0.04, (idx % 14) * 0.04 + 0.35],
                  [0.15, 1],
                  { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
                );
                const bg =
                  lvl === 0
                    ? c.surfaceContainerHigh
                    : lvl === 1
                      ? `${c.primary}55`
                      : lvl === 2
                        ? `${c.primary}AA`
                        : c.income;
                return (
                  <div
                    key={idx}
                    style={{
                      height: 16,
                      borderRadius: 5,
                      backgroundColor: bg,
                      opacity: cellOp,
                    }}
                  />
                );
              })}
            </div>
          </div>
        </div>
      </div>

      <ExpressiveBottomNav activeTab={activeNavTab} isDark={isDark} />
    </div>
  );
};
