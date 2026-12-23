import React from 'react';
import {
  ArrowDownLeft,
  ArrowUpRight,
  Clock,
  PlusCircle,
  Landmark,
  QrCode,
  Inbox,
  Gauge,
  HeartPulse,
  Shield,
  Sparkles,
  CreditCard,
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

interface DashboardScreenProps {
  localFrame: number;
  isLight?: boolean;
  scrollY?: number;
  tabIndex?: number;
  isPrivate?: boolean;
  langBadge?: string;
}

export const DashboardScreen: React.FC<DashboardScreenProps> = ({
  localFrame,
  isLight = false,
  scrollY = 0,
  tabIndex = 0,
  isPrivate = false,
  langBadge = 'RU',
}) => {
  const { fps } = useVideoConfig();
  const p = getPalette(isLight);

  const countProg = spring({
    frame: Math.max(0, localFrame - 6),
    fps,
    config: { damping: 22, stiffness: 80 },
  });

  const balanceVal = Math.round(interpolate(countProg, [0, 1], [940_000, 1_284_560]));
  const incomeVal = Math.round(interpolate(countProg, [0, 1], [310_000, 486_400]));
  const expenseVal = Math.round(interpolate(countProg, [0, 1], [120_000, 198_240]));

  const paceProg = spring({
    frame: Math.max(0, localFrame - 45),
    fps,
    config: { damping: 18, stiffness: 90 },
  });

  const healthProg = spring({
    frame: Math.max(0, localFrame - 95),
    fps,
    config: { damping: 20, stiffness: 75 },
  });
  const healthScore = Math.round(healthProg * 86);
  const ringR = 28;
  const ringC = 2 * Math.PI * ringR;
  const ringOffset = ringC * (1 - (healthProg * 0.86));

  const quickActions = [
    {
      icon: PlusCircle,
      label: 'Добавить',
      grad: `linear-gradient(135deg, ${LG.dark.indigo}, ${LG.dark.cyan})`,
      badge: 0,
    },
    {
      icon: Landmark,
      label: 'Банки',
      grad: `linear-gradient(135deg, ${LG.dark.cyan}, ${LG.dark.emerald})`,
      badge: 0,
    },
    {
      icon: QrCode,
      label: 'Чеки QR',
      grad: `linear-gradient(135deg, ${LG.dark.purple}, ${LG.dark.indigo})`,
      badge: 0,
    },
    {
      icon: Inbox,
      label: 'Inbox Zero',
      grad: `linear-gradient(135deg, ${LG.dark.amber}, ${LG.dark.crimson})`,
      badge: 3,
    },
  ];

  const accounts = [
    { name: 'Kaspi Gold', digits: '•• 4821', amount: 642_300, color: '#EF4444' },
    { name: 'Freedom Card', digits: '•• 9014', amount: 418_260, color: '#10B981' },
    { name: 'Halyk Bonus', digits: '•• 2270', amount: 224_000, color: '#06B6D4' },
  ];

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden' }}>
      <LiquidMeshScreenBg isLight={isLight} frame={localFrame} />

      {/* Scrollable Body */}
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
        {/* 1. Top Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
            <span style={{ fontFamily: LG.font.body, fontSize: 11.5, fontWeight: 500, color: p.textSecondary }}>
              Добрый день
            </span>
            <span style={{ fontFamily: LG.font.display, fontSize: 18, fontWeight: 800, color: p.textPrimary }}>
              Аружан
            </span>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <div
              style={{
                padding: '6px 9px',
                borderRadius: 999,
                background: p.glassFillSubtle,
                border: `1px solid ${p.specularSecondary}`,
                fontFamily: LG.font.display,
                fontSize: 10.5,
                fontWeight: 700,
                color: p.textPrimary,
              }}
            >
              {langBadge}
            </div>
            <DapterHeaderUtilityButtons isLight={isLight} isPrivate={isPrivate} />
          </div>
        </div>

        {/* 2. Liquid Glass Hero Balance Card + Time-Cost Lens */}
        <LiquidGlassCard isLight={isLight} cornerRadius={24} padding={16}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 10 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <span
                style={{
                  width: 7,
                  height: 7,
                  borderRadius: '50%',
                  background: p.emerald,
                  boxShadow: `0 0 8px ${p.emerald}`,
                }}
              />
              <span
                style={{
                  fontFamily: LG.font.display,
                  fontSize: 10.5,
                  fontWeight: 700,
                  letterSpacing: '0.06em',
                  color: p.textSecondary,
                }}
              >
                ОБЩИЙ БАЛАНС
              </span>
            </div>

            {/* Time-Cost Lens Pill */}
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 4,
                padding: '4px 9px',
                borderRadius: 999,
                background: `${p.cyan}22`,
                border: `1px solid ${p.cyan}55`,
                color: p.cyan,
                fontFamily: LG.font.display,
                fontSize: 10,
                fontWeight: 700,
              }}
            >
              <Clock size={10.5} strokeWidth={2.5} />
              <span>14.5 ч. жизни</span>
            </div>
          </div>

          <div
            style={{
              fontFamily: LG.font.display,
              fontSize: 31,
              fontWeight: 800,
              color: p.textPrimary,
              letterSpacing: '-0.02em',
              fontVariantNumeric: 'tabular-nums',
              marginBottom: 14,
            }}
          >
            {isPrivate ? '•••••••• ₸' : formatKZT(balanceVal)}
          </div>

          {/* Monthly Income vs Expense Capsules */}
          <div style={{ display: 'flex', gap: 9 }}>
            <div
              style={{
                flex: 1,
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '9px 10px',
                borderRadius: 15,
                background: p.glassFillSubtle,
                border: `1px solid ${p.emerald}44`,
              }}
            >
              <div
                style={{
                  width: 28,
                  height: 28,
                  borderRadius: '50%',
                  background: `${p.emerald}26`,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: p.emerald,
                  flexShrink: 0,
                }}
              >
                <ArrowDownLeft size={14} strokeWidth={2.6} />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column' }}>
                <span style={{ fontFamily: LG.font.body, fontSize: 10, color: p.textSecondary }}>
                  Доход
                </span>
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 12.5,
                    fontWeight: 800,
                    color: p.emerald,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {isPrivate ? '••••' : `+${formatKZT(incomeVal)}`}
                </span>
              </div>
            </div>

            <div
              style={{
                flex: 1,
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '9px 10px',
                borderRadius: 15,
                background: p.glassFillSubtle,
                border: `1px solid ${p.crimson}44`,
              }}
            >
              <div
                style={{
                  width: 28,
                  height: 28,
                  borderRadius: '50%',
                  background: `${p.crimson}26`,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  color: p.crimson,
                  flexShrink: 0,
                }}
              >
                <ArrowUpRight size={14} strokeWidth={2.6} />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column' }}>
                <span style={{ fontFamily: LG.font.body, fontSize: 10, color: p.textSecondary }}>
                  Расход
                </span>
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 12.5,
                    fontWeight: 800,
                    color: p.crimson,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  {isPrivate ? '••••' : `−${formatKZT(expenseVal)}`}
                </span>
              </div>
            </div>
          </div>
        </LiquidGlassCard>

        {/* 3. Quick Action Bar */}
        <div style={{ display: 'flex', gap: 8 }}>
          {quickActions.map((qa) => {
            const Icon = qa.icon;
            return (
              <div
                key={qa.label}
                style={{
                  position: 'relative',
                  flex: 1,
                  padding: '10px 4px',
                  borderRadius: 17,
                  background: isLight ? 'rgba(255,255,255,0.82)' : 'rgba(255,255,255,0.07)',
                  border: `1px solid ${p.specularSecondary}`,
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  gap: 6,
                }}
              >
                <div
                  style={{
                    width: 34,
                    height: 34,
                    borderRadius: 12,
                    background: qa.grad,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: '#FFFFFF',
                    boxShadow: '0 6px 14px rgba(0,0,0,0.28)',
                  }}
                >
                  <Icon size={17} strokeWidth={2.2} />
                </div>
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 10,
                    fontWeight: 700,
                    color: p.textPrimary,
                    whiteSpace: 'nowrap',
                  }}
                >
                  {qa.label}
                </span>
                {qa.badge > 0 && (
                  <div
                    style={{
                      position: 'absolute',
                      top: 5,
                      right: 8,
                      minWidth: 16,
                      height: 16,
                      borderRadius: 999,
                      background: LG.dark.crimson,
                      color: '#FFFFFF',
                      fontSize: 9.5,
                      fontWeight: 800,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      padding: '0 4px',
                      boxShadow: `0 0 8px ${LG.dark.crimson}`,
                    }}
                  >
                    {qa.badge}
                  </div>
                )}
              </div>
            );
          })}
        </div>

        {/* 4. Safe-to-Spend & Pace Card */}
        <LiquidGlassCard isLight={isLight} accentColor={p.emerald}>
          <LiquidCardHeader
            title="Можно потратить"
            subtitle="Дневной лимит на 16 дней"
            icon={<Gauge size={16} />}
            iconColor={p.emerald}
            actionTitle="Бюджеты"
            isLight={isLight}
          />
          <div style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', marginBottom: 10 }}>
            <div>
              <div
                style={{
                  fontFamily: LG.font.display,
                  fontSize: 22,
                  fontWeight: 800,
                  color: p.textPrimary,
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                {isPrivate ? '•••• ₸' : '18 450 ₸ / день'}
              </div>
              <div style={{ fontFamily: LG.font.body, fontSize: 11, color: p.textSecondary }}>
                Остаток лимита: 295 200 ₸
              </div>
            </div>
            <span
              style={{
                padding: '4px 9px',
                borderRadius: 999,
                background: `${p.emerald}22`,
                border: `1px solid ${p.emerald}55`,
                color: p.emerald,
                fontFamily: LG.font.display,
                fontSize: 10.5,
                fontWeight: 700,
              }}
            >
              В графике
            </span>
          </div>

          {/* Honest Gradient Progress Track */}
          <div
            style={{
              height: 8,
              borderRadius: 999,
              background: p.glassFillSubtle,
              overflow: 'hidden',
              marginBottom: 8,
            }}
          >
            <div
              style={{
                width: `${paceProg * 54}%`,
                height: '100%',
                borderRadius: 999,
                background: `linear-gradient(90deg, ${p.cyan}, ${p.emerald})`,
                boxShadow: `0 0 12px ${p.emerald}77`,
              }}
            />
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 10.5 }}>
            <span style={{ color: p.textSecondary }}>Потрачено: 198 240 ₸</span>
            <span style={{ color: p.emerald, fontWeight: 700 }}>54%</span>
          </div>
        </LiquidGlassCard>

        {/* 5. Financial Health Bento Card */}
        <LiquidGlassCard isLight={isLight} accentColor={p.cyan}>
          <LiquidCardHeader
            title="Финансовое здоровье"
            subtitle="Оценка стабильности"
            icon={<HeartPulse size={16} />}
            iconColor={p.emerald}
            actionTitle="Подробнее"
            isLight={isLight}
          />
          <div style={{ display: 'flex', alignItems: 'center', gap: 16, marginBottom: 12 }}>
            <div style={{ position: 'relative', width: 68, height: 68, flexShrink: 0 }}>
              <svg width={68} height={68} viewBox="0 0 68 68">
                <defs>
                  <linearGradient id="healthGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stopColor={LG.dark.cyan} />
                    <stop offset="100%" stopColor={LG.dark.emerald} />
                  </linearGradient>
                </defs>
                <circle
                  cx={34}
                  cy={34}
                  r={ringR}
                  fill="none"
                  stroke={p.glassFillSubtle}
                  strokeWidth={6.5}
                />
                <circle
                  cx={34}
                  cy={34}
                  r={ringR}
                  fill="none"
                  stroke="url(#healthGrad)"
                  strokeWidth={6.5}
                  strokeLinecap="round"
                  strokeDasharray={ringC}
                  strokeDashoffset={ringOffset}
                  transform="rotate(-90 34 34)"
                />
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
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 19,
                    fontWeight: 800,
                    color: p.textPrimary,
                    lineHeight: 1,
                  }}
                >
                  {healthScore}
                </span>
                <span style={{ fontSize: 9, color: p.textSecondary }}>/100</span>
              </div>
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                <span style={{ fontFamily: LG.font.display, fontSize: 16, fontWeight: 800, color: p.emerald }}>
                  Отлично
                </span>
                <span style={{ width: 6, height: 6, borderRadius: '50%', background: p.emerald }} />
              </div>
              <span style={{ fontFamily: LG.font.body, fontSize: 11.5, color: p.textSecondary, lineHeight: 1.3 }}>
                Норма сбережений 59% и подушка на 4.2 месяца
              </span>
            </div>
          </div>

          <div style={{ display: 'flex', gap: 7 }}>
            {[
              { icon: Sparkles, val: '59%', sub: 'Сбережения', color: p.emerald },
              { icon: Shield, val: '4.2 мес', sub: 'Подушка', color: p.cyan },
            ].map((chip) => {
              const Icon = chip.icon;
              return (
                <div
                  key={chip.sub}
                  style={{
                    flex: 1,
                    padding: '8px 10px',
                    borderRadius: 13,
                    background: p.glassFillSubtle,
                    border: `1px solid ${p.specularSecondary}`,
                    display: 'flex',
                    alignItems: 'center',
                    gap: 8,
                  }}
                >
                  <Icon size={14} color={chip.color} />
                  <div>
                    <div style={{ fontFamily: LG.font.display, fontSize: 12.5, fontWeight: 800, color: p.textPrimary }}>
                      {chip.val}
                    </div>
                    <div style={{ fontSize: 9.5, color: p.textSecondary }}>{chip.sub}</div>
                  </div>
                </div>
              );
            })}
          </div>
        </LiquidGlassCard>

        {/* 6. Accounts & Cards Carousel */}
        <div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
            <span style={{ fontFamily: LG.font.display, fontSize: 14, fontWeight: 800, color: p.textPrimary }}>
              Счета и карты
            </span>
            <span
              style={{
                padding: '2px 8px',
                borderRadius: 999,
                background: `${p.cyan}20`,
                color: p.cyan,
                fontSize: 11,
                fontWeight: 700,
              }}
            >
              3
            </span>
          </div>
          <div style={{ display: 'flex', gap: 10 }}>
            {accounts.map((acc) => (
              <div
                key={acc.name}
                style={{
                  minWidth: 146,
                  padding: 12,
                  borderRadius: 18,
                  background: isLight ? 'rgba(255,255,255,0.85)' : 'rgba(15, 23, 42, 0.72)',
                  border: `1px solid ${acc.color}4A`,
                  boxShadow: `inset 0 1px 0 rgba(255,255,255,0.22)`,
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 8,
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <div
                    style={{
                      width: 26,
                      height: 26,
                      borderRadius: '50%',
                      background: `${acc.color}26`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: acc.color,
                    }}
                  >
                    <CreditCard size={13} />
                  </div>
                  <span style={{ fontSize: 10, color: p.textTertiary }}>{acc.digits}</span>
                </div>
                <div>
                  <div style={{ fontFamily: LG.font.display, fontSize: 11.5, fontWeight: 700, color: p.textSecondary }}>
                    {acc.name}
                  </div>
                  <div
                    style={{
                      fontFamily: LG.font.display,
                      fontSize: 14,
                      fontWeight: 800,
                      color: p.textPrimary,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    {formatKZT(acc.amount)}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Floating 4-Tab Liquid Glass Dock */}
      <LiquidGlassTabBar activeIndex={tabIndex} isLight={isLight} />
    </div>
  );
};
