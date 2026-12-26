import React from 'react';
import {
  Bell,
  Check,
  ArrowLeftRight,
  Calendar,
  Plus,
  Plane,
  CircleDot,
} from 'lucide-react';
import { M3, M3Palette, formatTenge } from '../theme';
import {
  DapterTopHeader,
  ExpressiveBottomNav,
  M3ProgressTrack,
} from '../components/M3ExpressiveUI';

interface BudgetsScreenProps {
  isDark?: boolean;
  progressAnim?: number; // 0..1 progress fill
  activeNavTab?: number;
}

export const BudgetsScreen: React.FC<BudgetsScreenProps> = ({
  isDark = true,
  progressAnim = 1,
  activeNavTab = 3,
}) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;

  const savedAmount = Math.round(640000 * progressAnim);
  const goalPct = Math.round(71 * progressAnim);

  const limits = [
    {
      name: 'Кафе и рестораны',
      pct: Math.round(60 * progressAnim),
      spent: '30 400 из 50 000 ₸',
      color: M3.categories.cafe,
      pacePct: 72,
    },
    {
      name: 'Продукты',
      pct: Math.round(17 * progressAnim),
      spent: '14 200 из 80 000 ₸',
      color: M3.categories.groceries,
      pacePct: 72,
    },
    {
      name: 'Транспорт',
      pct: Math.round(42 * progressAnim),
      spent: '12 600 из 30 000 ₸',
      color: M3.categories.transport,
      pacePct: 72,
    },
    {
      name: 'Подписки',
      pct: Math.round(88 * progressAnim),
      spent: '8 800 из 10 000 ₸',
      color: M3.categories.shopping,
      pacePct: 72,
    },
  ];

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
      <DapterTopHeader
        eyebrow="DAPTER ФИНАНСЫ"
        title="Бюджет и Копилка"
        isDark={isDark}
        rightSlot={
          <div
            style={{
              width: 36,
              height: 36,
              borderRadius: '50%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: c.onSurface,
            }}
          >
            <Bell size={19} strokeWidth={2.2} />
          </div>
        }
      />

      <div style={{ padding: '4px 16px', display: 'flex', flexDirection: 'column', gap: 13 }}>
        {/* Filter Chips (exact match to docs/screenshots/budgets.png) */}
        <div style={{ display: 'flex', gap: 8, overflow: 'hidden' }}>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '8px 13px',
              borderRadius: 14,
              backgroundColor: c.primaryContainer,
              color: c.onPrimaryContainer,
              fontFamily: M3.font.display,
              fontSize: 12,
              fontWeight: 700,
              flexShrink: 0,
            }}
          >
            <Check size={14} strokeWidth={2.6} />
            <span>Копилка и Цели</span>
          </div>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '8px 12px',
              borderRadius: 14,
              backgroundColor: c.surfaceContainerHigh,
              color: c.onSurfaceVariant,
              fontFamily: M3.font.display,
              fontSize: 12,
              fontWeight: 700,
              flexShrink: 0,
            }}
          >
            <ArrowLeftRight size={13} />
            <span>Лимиты и Подписки</span>
          </div>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 5,
              padding: '8px 11px',
              borderRadius: 14,
              backgroundColor: c.surfaceContainerHigh,
              color: c.onSurfaceVariant,
              fontFamily: M3.font.display,
              fontSize: 12,
              fontWeight: 700,
              flexShrink: 0,
            }}
          >
            <Calendar size={13} />
          </div>
        </div>

        {/* Goals Overview Hero Card */}
        <div
          style={{
            borderRadius: 26,
            backgroundColor: c.primaryContainer,
            color: c.onPrimaryContainer,
            padding: '16px',
            display: 'flex',
            flexDirection: 'column',
            gap: 11,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
            <div>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 10,
                  fontWeight: 700,
                  letterSpacing: '0.09em',
                  opacity: 0.85,
                  marginBottom: 4,
                }}
              >
                ФИНАНСОВЫЕ ЦЕЛИ И КОПИЛКА
              </div>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15.5,
                  fontWeight: 800,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                {formatTenge(savedAmount)}{' '}
                <span style={{ fontWeight: 500, opacity: 0.8 }}>из 900 000 ₸</span>
              </div>
            </div>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 4,
                padding: '8px 12px',
                borderRadius: 999,
                backgroundColor: c.primary,
                color: c.onPrimary,
                fontFamily: M3.font.display,
                fontSize: 11.5,
                fontWeight: 700,
                flexShrink: 0,
              }}
            >
              <Plus size={14} strokeWidth={2.5} />
              <span>Цель</span>
            </div>
          </div>

          <M3ProgressTrack
            progress={0.71 * progressAnim}
            fillColor={c.primary}
            trackColor={isDark ? 'rgba(7, 10, 18, 0.36)' : 'rgba(29, 78, 216, 0.14)'}
            height={11}
          />

          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              fontSize: 11.5,
            }}
          >
            <span style={{ opacity: 0.85 }}>Общий прогресс целей</span>
            <span style={{ color: c.primary, fontWeight: 700, fontVariantNumeric: 'tabular-nums' }}>
              {goalPct}% выполнено
            </span>
          </div>
        </div>

        {/* Active Goal Card: Japan Trip */}
        <div
          style={{
            borderRadius: 24,
            backgroundColor: c.surfaceContainer,
            padding: '14px 15px',
            display: 'flex',
            alignItems: 'center',
            gap: 12,
          }}
        >
          <div
            style={{
              width: 44,
              height: 44,
              borderRadius: '50%',
              backgroundColor: c.tertiaryContainer,
              color: c.onTertiaryContainer,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0,
            }}
          >
            <Plane size={20} strokeWidth={2.2} />
          </div>
          <div style={{ flex: 1, minWidth: 0 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <span style={{ fontFamily: M3.font.display, fontSize: 15, fontWeight: 700 }}>
                Отпуск в Японию
              </span>
              <span
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 13.5,
                  fontWeight: 800,
                  color: c.primary,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                {goalPct}%
              </span>
            </div>
            <div style={{ fontSize: 11.5, color: c.onSurfaceVariant, marginTop: 2 }}>
              Токио и Киото • Осталось 260 000 ₸
            </div>
          </div>
        </div>

        {/* Monthly Limits Section Header (exact match to budgets.png) */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            marginTop: 2,
          }}
        >
          <div>
            <div
              style={{
                fontFamily: M3.font.display,
                fontSize: 11,
                fontWeight: 700,
                letterSpacing: '0.07em',
                color: c.onSurface,
              }}
            >
              МЕСЯЧНЫЕ ЛИМИТЫ И БЮДЖЕТ
            </div>
            <div style={{ fontSize: 11, color: c.onSurfaceVariant }}>
              Контроль темпа трат по категориям
            </div>
          </div>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 4,
              padding: '6px 11px',
              borderRadius: 999,
              backgroundColor: c.surfaceContainerHigh,
              color: c.onSurface,
              fontFamily: M3.font.display,
              fontSize: 11.5,
              fontWeight: 700,
            }}
          >
            <Plus size={13} />
            <span>Лимит</span>
          </div>
        </div>

        {/* 2x2 Category Budget Pace Cards */}
        <div
          style={{
            borderRadius: 24,
            backgroundColor: c.surfaceContainer,
            padding: '13px',
            display: 'flex',
            flexDirection: 'column',
            gap: 11,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
            <div
              style={{
                width: 30,
                height: 30,
                borderRadius: '50%',
                backgroundColor: c.primaryContainer,
                color: c.primary,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              <CircleDot size={15} />
            </div>
            <span style={{ fontSize: 12, color: c.onSurfaceVariant, lineHeight: 1.3 }}>
              Метка на шкале показывает идеальный темп трат на 24 декабря
            </span>
          </div>

          <div
            style={{
              display: 'grid',
              gridTemplateColumns: '1fr 1fr',
              gap: 9,
            }}
          >
            {limits.map((lim) => (
              <div
                key={lim.name}
                style={{
                  borderRadius: 18,
                  backgroundColor: c.surfaceContainerLow,
                  padding: '11px 11px',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 7,
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 4 }}>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 12,
                      fontWeight: 700,
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                    }}
                  >
                    {lim.name}
                  </span>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 12,
                      fontWeight: 800,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    {lim.pct}%
                  </span>
                </div>

                {/* Progress Track with Pace Marker Tick */}
                <div
                  style={{
                    position: 'relative',
                    height: 7,
                    borderRadius: 999,
                    backgroundColor: c.surfaceContainerHighest,
                  }}
                >
                  <div
                    style={{
                      width: `${lim.pct}%`,
                      height: '100%',
                      borderRadius: 999,
                      backgroundColor: lim.color,
                    }}
                  />
                  <div
                    style={{
                      position: 'absolute',
                      top: -2.5,
                      left: `${lim.pacePct}%`,
                      width: 2.5,
                      height: 12,
                      borderRadius: 2,
                      backgroundColor: isDark ? '#F8FAFC' : '#0F172A',
                    }}
                  />
                </div>

                <div
                  style={{
                    fontSize: 10.5,
                    color: c.onSurfaceVariant,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {lim.spent}
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      <ExpressiveBottomNav activeTab={activeNavTab} isDark={isDark} />
    </div>
  );
};
