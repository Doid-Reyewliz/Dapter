import React from 'react';
import {
  TrendingUp,
  Landmark,
  ArrowDown,
  ArrowUp,
  ChevronRight,
  Plus,
  Pencil,
  Trash2,
  Sparkles,
  ArrowRight,
  CheckCircle2,
} from 'lucide-react';
import { interpolate } from 'remotion';
import { M3, M3Palette, formatTenge } from '../theme';
import {
  BankLogo,
  DapterTopHeader,
  ExpressiveBottomNav,
  M3ProgressTrack,
} from '../components/M3ExpressiveUI';

interface DashboardScreenProps {
  isDark?: boolean;
  scrollY?: number;
  balanceProgress?: number; // 0..1 count-up
  notificationDelta?: number; // 0..1 after live Kaspi purchase (-4850 ₸)
  activeNavTab?: number;
  dapyGlow?: number;
}

export const DashboardScreen: React.FC<DashboardScreenProps> = ({
  isDark = true,
  scrollY = 0,
  balanceProgress = 1,
  notificationDelta = 0,
  activeNavTab = 0,
  dapyGlow = 0,
}) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;

  const baseBalance = 1279530 - Math.round(4850 * notificationDelta);
  const currentBalance = Math.round(baseBalance * balanceProgress);
  const currentExpense = 65310 + Math.round(4850 * notificationDelta);
  const currentNet = 384690 - Math.round(4850 * notificationDelta);
  const savingsPct = Math.round(85 * balanceProgress);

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
      {/* Scrollable Main Content */}
      <div
        style={{
          transform: `translateY(${-scrollY}px)`,
          paddingBottom: 112,
        }}
      >
        <DapterTopHeader
          eyebrow="ДОБРЫЙ ДЕНЬ"
          title="Alihan"
          isDark={isDark}
          dapyGlow={dapyGlow}
        />

        <div style={{ padding: '4px 16px', display: 'flex', flexDirection: 'column', gap: 15 }}>
          {/* ==========================================================
           * HERO BALANCE CARD (Exact match to HomeBalanceHeroCard.kt)
           * ========================================================== */}
          <div
            style={{
              borderRadius: 28,
              backgroundColor: c.primaryContainer,
              color: c.onPrimaryContainer,
              padding: '18px 18px 16px',
            }}
          >
            {/* Header Row */}
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                marginBottom: 8,
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                <div
                  style={{
                    width: 7,
                    height: 7,
                    borderRadius: '50%',
                    backgroundColor: c.onPrimaryContainer,
                  }}
                />
                <span
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 11,
                    fontWeight: 700,
                    letterSpacing: '0.09em',
                  }}
                >
                  ОБЩИЙ БАЛАНС
                </span>
              </div>

              <div
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 4,
                  padding: '4px 9px',
                  borderRadius: 999,
                  backgroundColor: c.tertiaryContainer,
                  color: c.onTertiaryContainer,
                  fontFamily: M3.font.display,
                  fontSize: 11.5,
                  fontWeight: 700,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                <TrendingUp size={12} strokeWidth={2.5} />
                <span>{savingsPct}%</span>
              </div>
            </div>

            {/* Hero Balance Amount */}
            <div
              style={{
                fontFamily: M3.font.display,
                fontSize: 34,
                fontWeight: 800,
                letterSpacing: '-0.025em',
                lineHeight: 1.1,
                fontVariantNumeric: 'tabular-nums',
                marginBottom: 4,
              }}
            >
              {formatTenge(currentBalance)}
            </div>

            {/* Net flow + bank icon circle */}
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                marginBottom: 12,
              }}
            >
              <span
                style={{
                  fontSize: 12.5,
                  fontWeight: 600,
                  opacity: 0.9,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                {formatTenge(currentNet, true)} в этом месяце
              </span>
              <div
                style={{
                  width: 34,
                  height: 34,
                  borderRadius: '50%',
                  backgroundColor: c.secondaryContainer,
                  color: c.onSecondaryContainer,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <Landmark size={17} strokeWidth={2.2} />
              </div>
            </div>

            {/* M3 Expressive 14dp Savings Rate Progress Track */}
            <div style={{ marginBottom: 13 }}>
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  marginBottom: 5,
                  fontSize: 11.5,
                }}
              >
                <span style={{ opacity: 0.9, fontWeight: 500 }}>Сбережения</span>
                <span
                  style={{
                    color: c.primary,
                    fontWeight: 700,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {savingsPct}%
                </span>
              </div>
              <M3ProgressTrack
                progress={0.85 * balanceProgress}
                fillColor={c.primary}
                trackColor={isDark ? 'rgba(7, 10, 18, 0.36)' : 'rgba(29, 78, 216, 0.14)'}
                height={12}
              />
            </div>

            {/* Dual Nested Income / Expense Tonal Sub-Cards */}
            <div style={{ display: 'flex', gap: 10, marginBottom: 10 }}>
              {/* Income */}
              <div
                style={{
                  flex: 1,
                  borderRadius: 20,
                  backgroundColor: isDark ? c.surfaceContainerHigh : c.surfaceContainerLowest,
                  padding: '11px 12px',
                }}
              >
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: 9,
                  }}
                >
                  <div
                    style={{
                      width: 26,
                      height: 26,
                      borderRadius: '50%',
                      backgroundColor: c.mintBadge,
                      color: c.onMintBadge,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <ArrowDown size={14} strokeWidth={2.5} />
                  </div>
                  <span
                    style={{
                      fontSize: 10,
                      fontWeight: 700,
                      letterSpacing: '0.07em',
                      color: c.onSurfaceVariant,
                    }}
                  >
                    ДОХОД
                  </span>
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 16.5,
                    fontWeight: 800,
                    color: c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  450 000 ₸
                </div>
              </div>

              {/* Expense */}
              <div
                style={{
                  flex: 1,
                  borderRadius: 20,
                  backgroundColor: isDark ? c.surfaceContainerHigh : c.surfaceContainerLowest,
                  padding: '11px 12px',
                }}
              >
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: 9,
                  }}
                >
                  <div
                    style={{
                      width: 26,
                      height: 26,
                      borderRadius: '50%',
                      backgroundColor: c.peachBadge,
                      color: c.onPeachBadge,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <ArrowUp size={14} strokeWidth={2.5} />
                  </div>
                  <span
                    style={{
                      fontSize: 10,
                      fontWeight: 700,
                      letterSpacing: '0.07em',
                      color: c.onSurfaceVariant,
                    }}
                  >
                    РАСХОД
                  </span>
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 16.5,
                    fontWeight: 800,
                    color: c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {formatTenge(currentExpense)}
                </div>
              </div>
            </div>

            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 3,
                color: c.primary,
                fontSize: 12.5,
                fontWeight: 700,
              }}
            >
              <span>Подробнее</span>
              <ChevronRight size={14} strokeWidth={2.5} />
            </div>
          </div>

          {/* ==========================================================
           * ACCOUNTS CAROUSEL (Kaspi Bank + Halyk Bank + Add)
           * ========================================================== */}
          <div>
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                marginBottom: 10,
              }}
            >
              <span
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 11,
                  fontWeight: 700,
                  letterSpacing: '0.09em',
                  color: c.onSurfaceVariant,
                }}
              >
                СЧЕТА И КАРТЫ
              </span>
              <span
                style={{
                  padding: '4px 11px',
                  borderRadius: 999,
                  backgroundColor: c.primaryContainer,
                  color: c.onPrimaryContainer,
                  fontSize: 11.5,
                  fontWeight: 700,
                }}
              >
                Все
              </span>
            </div>

            <div style={{ display: 'flex', gap: 9 }}>
              {/* Kaspi Bank Active Expanded Card */}
              <div
                style={{
                  flex: 1,
                  height: 112,
                  borderRadius: 24,
                  backgroundColor: isDark ? M3.banks.kaspi.tintDark : M3.banks.kaspi.tintLight,
                  padding: '13px 14px',
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                  <BankLogo brand="kaspi" size={32} />
                  <div>
                    <div
                      style={{
                        fontFamily: M3.font.display,
                        fontSize: 12,
                        fontWeight: 800,
                        letterSpacing: '0.04em',
                        color: c.onSurface,
                      }}
                    >
                      KASPI BANK
                    </div>
                    <div
                      style={{
                        fontSize: 11.5,
                        color: c.onSurfaceVariant,
                        fontVariantNumeric: 'tabular-nums',
                      }}
                    >
                      •••• 4412
                    </div>
                  </div>
                </div>

                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                  }}
                >
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 17.5,
                      fontWeight: 800,
                      color: c.onSurface,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    {formatTenge(377530 - Math.round(4850 * notificationDelta))}
                  </span>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <div
                      style={{
                        width: 26,
                        height: 26,
                        borderRadius: 8,
                        backgroundColor: isDark ? 'rgba(0,0,0,0.28)' : 'rgba(255,255,255,0.75)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        color: c.onSurfaceVariant,
                      }}
                    >
                      <Pencil size={12} />
                    </div>
                    <div
                      style={{
                        width: 26,
                        height: 26,
                        borderRadius: 8,
                        backgroundColor: isDark ? 'rgba(0,0,0,0.28)' : 'rgba(255,255,255,0.75)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        color: c.onSurfaceVariant,
                      }}
                    >
                      <Trash2 size={12} />
                    </div>
                  </div>
                </div>
              </div>

              {/* Halyk Collapsed Pill */}
              <div
                style={{
                  width: 54,
                  height: 112,
                  borderRadius: 24,
                  backgroundColor: isDark ? M3.banks.halyk.tintDark : M3.banks.halyk.tintLight,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }}
              >
                <BankLogo brand="halyk" size={32} />
              </div>

              {/* Add Account Pill */}
              <div
                style={{
                  width: 54,
                  height: 112,
                  borderRadius: 24,
                  backgroundColor: c.primaryContainer,
                  color: c.onPrimaryContainer,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }}
              >
                <Plus size={20} strokeWidth={2.5} />
              </div>
            </div>
          </div>

          {/* ==========================================================
           * INBOX ZERO BANNER (Exact match to dashboard.png)
           * ========================================================== */}
          <div
            style={{
              borderRadius: 24,
              backgroundColor: c.tertiaryContainer,
              color: c.onTertiaryContainer,
              padding: '15px 16px',
              display: 'flex',
              flexDirection: 'column',
              gap: 10,
            }}
          >
            <div style={{ display: 'flex', alignItems: 'flex-start', gap: 12 }}>
              <div
                style={{
                  width: 40,
                  height: 40,
                  borderRadius: '50%',
                  backgroundColor: c.tertiary,
                  color: c.onTertiary,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }}
              >
                <Sparkles size={19} strokeWidth={2.3} />
              </div>
              <div style={{ flex: 1 }}>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 15,
                    fontWeight: 700,
                    color: isDark ? '#F1F5F9' : '#023E5E',
                    marginBottom: 4,
                  }}
                >
                  Сортировка расходов (Inbox Zero)
                </div>
                <div
                  style={{
                    display: 'inline-block',
                    padding: '2px 8px',
                    borderRadius: 999,
                    backgroundColor: c.peachBadge,
                    color: c.onPeachBadge,
                    fontSize: 10.5,
                    fontWeight: 700,
                    marginBottom: 5,
                  }}
                >
                  Требуется разбор
                </div>
                <div style={{ fontSize: 12, opacity: 0.9, lineHeight: 1.35 }}>
                  20 операций ожидают подтверждения смахиванием
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
              <div
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 6,
                  padding: '8px 14px',
                  borderRadius: 999,
                  backgroundColor: c.primary,
                  color: c.onPrimary,
                  fontFamily: M3.font.display,
                  fontSize: 12.5,
                  fontWeight: 700,
                }}
              >
                <span>Разобрать</span>
                <ArrowRight size={14} strokeWidth={2.5} />
              </div>
            </div>
          </div>

          {/* ==========================================================
           * CASHFLOW FORECAST & RUNWAY CARD (Revealed on scroll)
           * ========================================================== */}
          <div
            style={{
              borderRadius: 24,
              backgroundColor: c.surfaceContainer,
              padding: '16px',
              display: 'flex',
              flexDirection: 'column',
              gap: 12,
            }}
          >
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
                <div
                  style={{
                    width: 30,
                    height: 30,
                    borderRadius: '50%',
                    backgroundColor: c.mintBadge,
                    color: c.onMintBadge,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  <CheckCircle2 size={16} strokeWidth={2.4} />
                </div>
                <span
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 11,
                    fontWeight: 700,
                    letterSpacing: '0.07em',
                    color: c.onSurfaceVariant,
                  }}
                >
                  ПРОГНОЗ И ЗАПАС ХОДА
                </span>
              </div>

              <span
                style={{
                  padding: '4px 9px',
                  borderRadius: 999,
                  backgroundColor: c.mintBadge,
                  color: c.onMintBadge,
                  fontSize: 11,
                  fontWeight: 700,
                }}
              >
                Запас &gt; 1 года
              </span>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
              <div>
                <div
                  style={{
                    fontSize: 10.5,
                    fontWeight: 600,
                    letterSpacing: '0.06em',
                    color: c.onSurfaceVariant,
                    marginBottom: 4,
                  }}
                >
                  СКОРОСТЬ ТРАТ
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 18,
                    fontWeight: 800,
                    color: c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  2 177 ₸ / д
                </div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div
                  style={{
                    fontSize: 10.5,
                    fontWeight: 600,
                    letterSpacing: '0.06em',
                    color: c.onSurfaceVariant,
                    marginBottom: 4,
                  }}
                >
                  СРЕДНИЙ ДОХОД
                </div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 18,
                    fontWeight: 800,
                    color: c.income,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  +15 000 ₸ / д
                </div>
              </div>
            </div>

            <div
              style={{
                borderRadius: 16,
                backgroundColor: c.surfaceContainerHigh,
                padding: '10px 12px',
                fontSize: 12,
                color: c.onSurfaceVariant,
                lineHeight: 1.35,
              }}
            >
              Доходы превышают расходы (+12 823 ₸/день). Баланс к концу месяца: <strong style={{ color: c.income }}>1 369 290 ₸</strong>
            </div>
          </div>
        </div>
      </div>

      {/* v2.0.1 Compact Floating Bottom Nav */}
      <ExpressiveBottomNav
        activeTab={activeNavTab}
        isDark={isDark}
        fabPress={interpolate(notificationDelta, [0, 0.5, 1], [0, 0, 0])}
      />
    </div>
  );
};
