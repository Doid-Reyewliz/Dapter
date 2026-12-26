import React from 'react';
import {
  Search,
  Coffee,
  ShoppingCart,
  Car,
  Briefcase,
  Layers,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Sparkles,
} from 'lucide-react';
import { interpolate } from 'remotion';
import { M3, M3Palette, blendCategoryContainer } from '../theme';
import {
  BankBrandId,
  BankLogo,
  DapterTopHeader,
  ExpressiveBottomNav,
} from '../components/M3ExpressiveUI';

interface TransactionsScreenProps {
  isDark?: boolean;
  newTxProgress?: number; // 0..1 slide in Coffee Boom newly auto-captured card
  groupExpandProgress?: number; // 0..1 expand Magnum 1+2 grouped transaction
  selectedBankIndex?: number; // 0=All, 1=Kaspi
  activeNavTab?: number;
}

export const TransactionsScreen: React.FC<TransactionsScreenProps> = ({
  isDark = true,
  newTxProgress = 1,
  groupExpandProgress = 0,
  selectedBankIndex = 0,
  activeNavTab = 1,
}) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;

  const bankChips: Array<{ id: string; label: string; brand?: BankBrandId }> = [
    { id: 'all', label: 'Все счета' },
    { id: 'kaspi', label: 'Kaspi Gold', brand: 'kaspi' },
    { id: 'halyk', label: 'Halyk Bonus', brand: 'halyk' },
    { id: 'freedom', label: 'Freedom', brand: 'freedom' },
  ];

  // M3 Expressive SegmentedListItem radii (24px outer, 6px inner, 2.5px gap)
  const segShape = (idx: number, total: number): string => {
    if (total === 1) return '24px';
    if (idx === 0) return '24px 24px 6px 6px';
    if (idx === total - 1) return '6px 6px 24px 24px';
    return '6px';
  };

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
      <DapterTopHeader eyebrow="ЛЕНТА ОПЕРАЦИЙ" title="Операции" isDark={isDark} />

      <div style={{ padding: '2px 16px', display: 'flex', flexDirection: 'column', gap: 12 }}>
        {/* M3 Search Pill */}
        <div
          style={{
            height: 44,
            borderRadius: 999,
            backgroundColor: c.surfaceContainerHigh,
            padding: '0 15px',
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            color: c.onSurfaceVariant,
          }}
        >
          <Search size={17} strokeWidth={2.2} />
          <span style={{ fontSize: 13.5, fontWeight: 500 }}>
            Поиск мерчанта, банка, тегов…
          </span>
        </div>

        {/* v2.0.1 Bank Brand Filter Chips with Real Bank Logos */}
        <div style={{ display: 'flex', gap: 7, overflow: 'hidden' }}>
          {bankChips.map((chip, idx) => {
            const active = idx === selectedBankIndex;
            return (
              <div
                key={chip.id}
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 6,
                  padding: '7px 12px',
                  borderRadius: 999,
                  backgroundColor: active ? c.primary : c.surfaceContainer,
                  color: active ? c.onPrimary : c.onSurface,
                  fontFamily: M3.font.display,
                  fontSize: 12,
                  fontWeight: 700,
                  whiteSpace: 'nowrap',
                  flexShrink: 0,
                }}
              >
                {chip.brand && <BankLogo brand={chip.brand} size={17} />}
                <span>{chip.label}</span>
              </div>
            );
          })}
        </div>

        {/* Date Group Header */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '4px 2px 0',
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
            СЕГОДНЯ • 24 ДЕКАБРЯ
          </span>
          <span
            style={{
              fontFamily: M3.font.display,
              fontSize: 12,
              fontWeight: 700,
              color: c.onSurfaceVariant,
              fontVariantNumeric: 'tabular-nums',
            }}
          >
            -25 610 ₸
          </span>
        </div>

        {/* SegmentedListItem Group (Exact v2.0.1 clean ActivityTransactionCard!) */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
          {/* Row 0: Newly Auto-Captured Coffee Boom */}
          <div
            style={{
              borderRadius: segShape(0, 4),
              backgroundColor: c.surfaceContainer,
              padding: '12px 13px',
              boxShadow:
                newTxProgress > 0.05 && newTxProgress < 0.98
                  ? `inset 0 0 0 1.8px ${c.primary}`
                  : 'none',
              transform: `translateY(${interpolate(newTxProgress, [0, 1], [-18, 0])}px)`,
              opacity: interpolate(newTxProgress, [0, 0.45], [0, 1], {
                extrapolateRight: 'clamp',
              }),
              display: 'flex',
              alignItems: 'center',
              gap: 11,
            }}
          >
            <div
              style={{
                width: 42,
                height: 42,
                borderRadius: '50%',
                backgroundColor: blendCategoryContainer(M3.categories.cafe, isDark),
                color: M3.categories.cafe,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              <Coffee size={20} strokeWidth={2.2} />
            </div>

            <div style={{ flex: 1, minWidth: 0 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 4 }}>
                <span
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 15,
                    fontWeight: 700,
                    color: c.onSurface,
                  }}
                >
                  Coffee Boom
                </span>
                <span
                  style={{
                    padding: '1.5px 6px',
                    borderRadius: 6,
                    backgroundColor: c.primary,
                    color: c.onPrimary,
                    fontSize: 9.5,
                    fontWeight: 800,
                    letterSpacing: '0.04em',
                  }}
                >
                  NEW
                </span>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                <BankPill label="Kaspi Gold" brand="kaspi" isDark={isDark} />
                <CategoryChip label="Кафе" color={M3.categories.cafe} isDark={isDark} />
              </div>
            </div>

            <div style={{ textAlign: 'right' }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15,
                  fontWeight: 800,
                  color: c.onSurface,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                -4 850 ₸
              </div>
              <div style={{ fontSize: 11, color: c.onSurfaceVariant, marginTop: 2 }}>12:00</div>
            </div>
          </div>

          {/* Row 1: Grouped Transaction Card (Magnum Super + Cashback Offset, expandable!) */}
          <div
            style={{
              borderRadius: segShape(1, 4),
              backgroundColor: c.surfaceContainer,
              overflow: 'hidden',
            }}
          >
            <div
              style={{
                padding: '12px 13px',
                display: 'flex',
                alignItems: 'center',
                gap: 11,
              }}
            >
              <div
                style={{
                  width: 42,
                  height: 42,
                  borderRadius: '50%',
                  backgroundColor: blendCategoryContainer(M3.categories.groceries, isDark),
                  color: M3.categories.groceries,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }}
              >
                <ShoppingCart size={20} strokeWidth={2.2} />
              </div>

              <div style={{ flex: 1, minWidth: 0 }}>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 15,
                    fontWeight: 700,
                    color: c.onSurface,
                    marginBottom: 4,
                  }}
                >
                  Magnum Super
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 5, marginBottom: 4 }}>
                  <BankPill label="Kaspi Gold" brand="kaspi" isDark={isDark} />
                  <CategoryChip label="Продукты" color={M3.categories.groceries} isDark={isDark} />
                </div>
                <div
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                    padding: '2px 7px',
                    borderRadius: 8,
                    backgroundColor: c.secondaryContainer,
                    color: c.onSecondaryContainer,
                    fontSize: 10.5,
                    fontWeight: 700,
                  }}
                >
                  <Layers size={10.5} />
                  <span>Группа 1+2</span>
                </div>
              </div>

              <div style={{ textAlign: 'right' }}>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 15,
                    fontWeight: 800,
                    color: c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  -18 420 ₸
                </div>
                <div
                  style={{
                    fontSize: 11,
                    color: c.onSurfaceVariant,
                    textDecoration: 'line-through',
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  -21 000 ₸
                </div>
                <div
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 3,
                    fontSize: 11,
                    color: c.onSurfaceVariant,
                    marginTop: 1,
                  }}
                >
                  <span>11:15</span>
                  {groupExpandProgress > 0.5 ? (
                    <ChevronUp size={13} />
                  ) : (
                    <ChevronDown size={13} />
                  )}
                </div>
              </div>
            </div>

            {/* Animated Expandable Group Composition Drawer */}
            {groupExpandProgress > 0.02 && (
              <div
                style={{
                  maxHeight: interpolate(groupExpandProgress, [0, 1], [0, 126]),
                  opacity: interpolate(groupExpandProgress, [0.15, 0.85], [0, 1], {
                    extrapolateLeft: 'clamp',
                    extrapolateRight: 'clamp',
                  }),
                  backgroundColor: c.surfaceContainerHigh,
                  padding: '8px 12px 10px',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 6,
                }}
              >
                <div
                  style={{
                    fontSize: 10.5,
                    fontWeight: 700,
                    color: c.primary,
                    letterSpacing: '0.03em',
                  }}
                >
                  Состав группы (2)
                </div>
                <div
                  style={{
                    borderRadius: 14,
                    backgroundColor: c.surfaceContainerHighest,
                    padding: '7px 10px',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                    <Sparkles size={13} color={c.income} />
                    <span style={{ fontSize: 12, fontWeight: 600 }}>Кэшбэк Kaspi Бонус</span>
                  </div>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 12.5,
                      fontWeight: 800,
                      color: c.income,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    +1 080 ₸
                  </span>
                </div>
                <div
                  style={{
                    borderRadius: 14,
                    backgroundColor: c.surfaceContainerHighest,
                    padding: '7px 10px',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                    <Layers size={13} color={c.primary} />
                    <span style={{ fontSize: 12, fontWeight: 600 }}>Сплит от Армана</span>
                  </div>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 12.5,
                      fontWeight: 800,
                      color: c.income,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    +1 500 ₸
                  </span>
                </div>
              </div>
            )}
          </div>

          {/* Row 2: Yandex Go */}
          <div
            style={{
              borderRadius: segShape(2, 4),
              backgroundColor: c.surfaceContainer,
              padding: '12px 13px',
              display: 'flex',
              alignItems: 'center',
              gap: 11,
            }}
          >
            <div
              style={{
                width: 42,
                height: 42,
                borderRadius: '50%',
                backgroundColor: blendCategoryContainer(M3.categories.transport, isDark),
                color: M3.categories.transport,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              <Car size={20} strokeWidth={2.2} />
            </div>

            <div style={{ flex: 1, minWidth: 0 }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15,
                  fontWeight: 700,
                  color: c.onSurface,
                  marginBottom: 4,
                }}
              >
                Яндекс Go
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                <BankPill label="Halyk Bonus" brand="halyk" isDark={isDark} />
                <CategoryChip label="Транспорт" color={M3.categories.transport} isDark={isDark} />
              </div>
            </div>

            <div style={{ textAlign: 'right' }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15,
                  fontWeight: 800,
                  color: c.onSurface,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                -2 340 ₸
              </div>
              <div style={{ fontSize: 11, color: c.onSurfaceVariant, marginTop: 2 }}>09:42</div>
            </div>
          </div>

          {/* Row 3: Salary Income Verified from PDF Statement */}
          <div
            style={{
              borderRadius: segShape(3, 4),
              backgroundColor: c.surfaceContainer,
              padding: '12px 13px',
              display: 'flex',
              alignItems: 'center',
              gap: 11,
            }}
          >
            <div
              style={{
                width: 42,
                height: 42,
                borderRadius: '50%',
                backgroundColor: blendCategoryContainer(M3.categories.salary, isDark),
                color: c.income,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              <Briefcase size={19} strokeWidth={2.2} />
            </div>

            <div style={{ flex: 1, minWidth: 0 }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15,
                  fontWeight: 700,
                  color: c.onSurface,
                  marginBottom: 4,
                }}
              >
                Зарплата • Tech Corp
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                <BankPill label="Freedom" brand="freedom" isDark={isDark} />
                <CategoryChip label="Доход" color={M3.categories.salary} isDark={isDark} />
              </div>
            </div>

            <div style={{ textAlign: 'right' }}>
              <div
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 15,
                  fontWeight: 800,
                  color: c.income,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                +450 000 ₸
              </div>
              <div
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 3,
                  fontSize: 11,
                  color: c.onSurfaceVariant,
                  marginTop: 2,
                }}
              >
                <CheckCircle2 size={11} color={c.income} />
                <span>09:00</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* v2.0.1 Bottom Nav — notice FAB morphs to ChevronUp Quick Filters on Transactions! */}
      <ExpressiveBottomNav activeTab={activeNavTab} isDark={isDark} />
    </div>
  );
};

const BankPill: React.FC<{ label: string; brand: BankBrandId; isDark: boolean }> = ({
  label,
  brand,
  isDark,
}) => {
  const c = isDark ? M3.dark : M3.light;
  return (
    <div
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 4,
        padding: '2px 7px 2px 3px',
        borderRadius: 999,
        backgroundColor: c.surfaceContainerHigh,
        fontSize: 10.5,
        fontWeight: 600,
        color: c.onSurfaceVariant,
      }}
    >
      <BankLogo brand={brand} size={13} />
      <span>{label}</span>
    </div>
  );
};

const CategoryChip: React.FC<{ label: string; color: string; isDark: boolean }> = ({
  label,
  color,
  isDark,
}) => {
  const c = isDark ? M3.dark : M3.light;
  return (
    <div
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 4,
        padding: '2px 7px',
        borderRadius: 8,
        backgroundColor: c.surfaceContainerLow,
        fontSize: 10.5,
        fontWeight: 700,
        color: c.onSurface,
      }}
    >
      <span
        style={{
          width: 5,
          height: 5,
          borderRadius: '50%',
          backgroundColor: color,
        }}
      />
      <span>{label}</span>
    </div>
  );
};
