import React from 'react';
import {
  X,
  PencilLine,
  ShoppingCart,
  Car,
  Coffee,
  Home,
  CreditCard,
  Check,
  Sparkles,
} from 'lucide-react';
import { interpolate, spring, useVideoConfig } from 'remotion';
import { LG, formatKZT } from '../theme';
import { DashboardScreen } from './DashboardScreen';

interface RapidAddScreenProps {
  localFrame: number;
}

export const RapidAddScreen: React.FC<RapidAddScreenProps> = ({ localFrame }) => {
  const { fps } = useVideoConfig();

  // Sheet slides up starting at frame 42 (after Dynamic Island bank capture toast!)
  const sheetEnter = spring({
    frame: Math.max(0, localFrame - 42),
    fps,
    config: { damping: 18, stiffness: 120, mass: 0.9 },
  });

  // Step-by-step animated entry inside RapidTransactionSheet
  const step1Tap = spring({ frame: Math.max(0, localFrame - 82), fps, config: { damping: 16, stiffness: 180 } });
  const step2Tap = spring({ frame: Math.max(0, localFrame - 115), fps, config: { damping: 16, stiffness: 180 } });
  const merchantSelect = spring({ frame: Math.max(0, localFrame - 145), fps, config: { damping: 16, stiffness: 180 } });
  const saveTrigger = spring({ frame: Math.max(0, localFrame - 196), fps, config: { damping: 14, stiffness: 150 } });

  const amount = Math.round(step1Tap * 5000 + step2Tap * 2450);
  const merchantText = merchantSelect > 0.35 ? 'Magnum Super' : '';
  const activeChip = merchantSelect > 0.35 ? 'Magnum' : '';

  const categories = [
    { name: 'Продукты', icon: ShoppingCart, color: '#10B981', active: true },
    { name: 'Транспорт', icon: Car, color: '#06B6D4', active: false },
    { name: 'Кофе', icon: Coffee, color: '#F59E0B', active: false },
    { name: 'Дом', icon: Home, color: '#8B5CF6', active: false },
  ];

  const merchants = ['Magnum', 'Coffee Boom', 'Yandex Go', 'Wolt'];

  const sheetTranslateY = interpolate(sheetEnter, [0, 1], [760, 0]);
  const backdropDim = interpolate(sheetEnter, [0, 1], [0, 0.58]);

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden' }}>
      {/* Dimmed Dashboard underneath */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          transform: `scale(${interpolate(sheetEnter, [0, 1], [1, 0.94])})`,
          filter: `brightness(${1 - backdropDim * 0.55})`,
        }}
      >
        <DashboardScreen localFrame={localFrame + 180} scrollY={0} />
      </div>

      {/* Liquid Glass Modal Bottom Sheet */}
      <div
        style={{
          position: 'absolute',
          left: 0,
          right: 0,
          bottom: 0,
          height: 752,
          borderRadius: '30px 30px 0 0',
          background:
            'linear-gradient(175deg, rgba(18, 28, 48, 0.94) 0%, rgba(9, 13, 22, 0.97) 100%)',
          backdropFilter: 'blur(28px)',
          borderTop: '1px solid rgba(255, 255, 255, 0.32)',
          boxShadow: '0 -24px 60px rgba(0, 0, 0, 0.65)',
          transform: `translateY(${sheetTranslateY}px)`,
          padding: '12px 18px 30px 18px',
          display: 'flex',
          flexDirection: 'column',
          gap: 14,
          zIndex: 30,
        }}
      >
        {/* Drag Indicator */}
        <div
          style={{
            width: 40,
            height: 4.5,
            borderRadius: 999,
            background: 'rgba(255,255,255,0.28)',
            alignSelf: 'center',
          }}
        />

        {/* Sheet Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <span style={{ fontFamily: LG.font.display, fontSize: 19, fontWeight: 800, color: '#FFFFFF' }}>
            Новая операция
          </span>
          <div
            style={{
              width: 28,
              height: 28,
              borderRadius: '50%',
              background: 'rgba(255,255,255,0.1)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#94A3B8',
            }}
          >
            <X size={15} />
          </div>
        </div>

        {/* 1. Transaction Type Segmented Capsule */}
        <div
          style={{
            display: 'flex',
            gap: 4,
            padding: 4,
            borderRadius: 999,
            background: LG.dark.glassFillSubtle,
            border: `1px solid ${LG.dark.specularSecondary}`,
          }}
        >
          {[
            { label: 'Расход', active: true },
            { label: 'Доход', active: false },
            { label: 'Перевод', active: false },
          ].map((t) => (
            <div
              key={t.label}
              style={{
                flex: 1,
                height: 34,
                borderRadius: 999,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontFamily: LG.font.display,
                fontSize: 12.5,
                fontWeight: t.active ? 800 : 600,
                color: t.active ? '#FFFFFF' : '#94A3B8',
                background: t.active
                  ? `linear-gradient(135deg, ${LG.dark.crimson}, ${LG.dark.amber})`
                  : 'transparent',
                boxShadow: t.active ? `0 4px 14px ${LG.dark.crimson}55` : 'none',
              }}
            >
              {t.label}
            </div>
          ))}
        </div>

        {/* 2. Giant Amount Display */}
        <div
          style={{
            padding: '16px 14px',
            borderRadius: 22,
            background: 'rgba(255, 255, 255, 0.06)',
            border: `1px solid ${LG.dark.crimson}66`,
            boxShadow: `inset 0 1px 0 rgba(255,255,255,0.18), 0 0 26px ${LG.dark.crimson}1A`,
            display: 'flex',
            alignItems: 'baseline',
            justifyContent: 'center',
            gap: 6,
          }}
        >
          <span style={{ fontFamily: LG.font.display, fontSize: 30, fontWeight: 800, color: LG.dark.crimson }}>
            −
          </span>
          <span
            style={{
              fontFamily: LG.font.display,
              fontSize: 40,
              fontWeight: 800,
              color: '#FFFFFF',
              fontVariantNumeric: 'tabular-nums',
              letterSpacing: '-0.02em',
            }}
          >
            {amount === 0 ? '0' : amount.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ')}
          </span>
          <span style={{ fontFamily: LG.font.display, fontSize: 28, fontWeight: 700, color: '#94A3B8' }}>
            ₸
          </span>
        </div>

        {/* 3. Quick Amount Increments */}
        <div style={{ display: 'flex', gap: 7 }}>
          {[
            { label: '+1 000', pressed: false },
            { label: '+5 000', pressed: localFrame >= 80 && localFrame < 104 },
            { label: '+2 450', pressed: localFrame >= 113 && localFrame < 136 },
            { label: '+10 000', pressed: false },
          ].map((inc) => (
            <div
              key={inc.label}
              style={{
                flex: 1,
                padding: '7px 4px',
                borderRadius: 999,
                textAlign: 'center',
                fontFamily: LG.font.display,
                fontSize: 11.5,
                fontWeight: 700,
                color: inc.pressed ? '#FFFFFF' : '#E2E8F0',
                background: inc.pressed ? `${LG.dark.cyan}44` : LG.dark.glassFillSubtle,
                border: `1px solid ${inc.pressed ? LG.dark.cyan : LG.dark.specularSecondary}`,
                transform: `scale(${inc.pressed ? 0.93 : 1})`,
              }}
            >
              {inc.label}
            </div>
          ))}
        </div>

        {/* 4. Merchant Input & Chips */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 10,
              padding: '11px 14px',
              borderRadius: 16,
              background: 'rgba(255,255,255,0.06)',
              border: `1px solid ${merchantText ? `${LG.dark.cyan}66` : LG.dark.specularSecondary}`,
            }}
          >
            <PencilLine size={15} color={LG.dark.cyan} />
            <span
              style={{
                fontFamily: LG.font.body,
                fontSize: 14,
                fontWeight: 600,
                color: merchantText ? '#FFFFFF' : '#64748B',
              }}
            >
              {merchantText || 'Название или магазин...'}
            </span>
          </div>

          <div style={{ display: 'flex', gap: 7 }}>
            {merchants.map((m) => {
              const isSelected = activeChip === m;
              return (
                <div
                  key={m}
                  style={{
                    padding: '6px 11px',
                    borderRadius: 999,
                    fontFamily: LG.font.display,
                    fontSize: 11.5,
                    fontWeight: 700,
                    color: isSelected ? '#FFFFFF' : '#94A3B8',
                    background: isSelected ? `${LG.dark.emerald}33` : LG.dark.glassFillSubtle,
                    border: `1px solid ${isSelected ? LG.dark.emerald : LG.dark.specularSecondary}`,
                  }}
                >
                  {m}
                </div>
              );
            })}
          </div>
        </div>

        {/* 5. Category Selector */}
        <div>
          <div style={{ fontFamily: LG.font.display, fontSize: 11.5, fontWeight: 700, color: '#94A3B8', marginBottom: 8 }}>
            КАТЕГОРИЯ (АВТО-ПОДБОР)
          </div>
          <div style={{ display: 'flex', gap: 8 }}>
            {categories.map((cat) => {
              const Icon = cat.icon;
              return (
                <div
                  key={cat.name}
                  style={{
                    flex: 1,
                    padding: '10px 4px',
                    borderRadius: 16,
                    background: cat.active ? `${cat.color}24` : LG.dark.glassFillSubtle,
                    border: `1px solid ${cat.active ? cat.color : LG.dark.specularSecondary}`,
                    display: 'flex',
                    flexDirection: 'column',
                    alignItems: 'center',
                    gap: 5,
                    boxShadow: cat.active ? `0 0 18px ${cat.color}33` : 'none',
                  }}
                >
                  <div
                    style={{
                      width: 32,
                      height: 32,
                      borderRadius: '50%',
                      background: `${cat.color}28`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: cat.color,
                    }}
                  >
                    <Icon size={15} />
                  </div>
                  <span style={{ fontFamily: LG.font.display, fontSize: 10, fontWeight: 700, color: '#FFFFFF' }}>
                    {cat.name}
                  </span>
                </div>
              );
            })}
          </div>
        </div>

        {/* 6. Account Row */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '11px 14px',
            borderRadius: 16,
            background: LG.dark.glassFillSubtle,
            border: `1px solid ${LG.dark.specularSecondary}`,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <div
              style={{
                width: 30,
                height: 30,
                borderRadius: '50%',
                background: '#EF444426',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: '#EF4444',
              }}
            >
              <CreditCard size={15} />
            </div>
            <div>
              <div style={{ fontFamily: LG.font.display, fontSize: 13, fontWeight: 700, color: '#FFFFFF' }}>
                Kaspi Gold •• 4821
              </div>
              <div style={{ fontSize: 10.5, color: '#94A3B8' }}>Баланс: 642 300 ₸</div>
            </div>
          </div>
          <span
            style={{
              padding: '4px 9px',
              borderRadius: 999,
              background: `${LG.dark.emerald}24`,
              color: LG.dark.emerald,
              fontSize: 10.5,
              fontWeight: 700,
            }}
          >
            Выбран
          </span>
        </div>

        {/* 7. Save Action Button */}
        <div
          style={{
            marginTop: 'auto',
            height: 50,
            borderRadius: 18,
            background: `linear-gradient(135deg, ${LG.dark.indigo}, ${LG.dark.cyan})`,
            boxShadow: `0 12px 26px ${LG.dark.cyan}55, inset 0 1px 0 rgba(255,255,255,0.4)`,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 8,
            fontFamily: LG.font.display,
            fontSize: 15,
            fontWeight: 800,
            color: '#FFFFFF',
            transform: `scale(${saveTrigger > 0.05 && saveTrigger < 0.6 ? 0.95 : 1})`,
          }}
        >
          <Sparkles size={16} />
          <span>Сохранить {amount > 0 ? formatKZT(-amount) : ''}</span>
        </div>

        {/* Success Overlay Burst */}
        {saveTrigger > 0.02 && (
          <div
            style={{
              position: 'absolute',
              inset: 0,
              borderRadius: '30px 30px 0 0',
              background: 'rgba(9, 13, 22, 0.86)',
              backdropFilter: 'blur(16px)',
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 14,
              opacity: interpolate(saveTrigger, [0, 0.5], [0, 1], { extrapolateRight: 'clamp' }),
            }}
          >
            <div
              style={{
                width: 82,
                height: 82,
                borderRadius: '50%',
                background: `linear-gradient(135deg, ${LG.dark.emerald}, ${LG.dark.cyan})`,
                boxShadow: `0 0 42px ${LG.dark.emerald}88`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                transform: `scale(${interpolate(saveTrigger, [0, 1], [0.4, 1])})`,
              }}
            >
              <Check size={42} color="#FFFFFF" strokeWidth={3} />
            </div>
            <div style={{ fontFamily: LG.font.display, fontSize: 21, fontWeight: 800, color: '#FFFFFF' }}>
              Записано мгновенно
            </div>
            <div style={{ fontFamily: LG.font.body, fontSize: 14, color: '#94A3B8' }}>
              Magnum Super • −7 450 ₸ • Продукты
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
