import React from 'react';
import { Car, Coffee, Check, X, Tag, Sparkles } from 'lucide-react';
import { interpolate, spring, useVideoConfig } from 'remotion';
import { LG } from '../theme';
import { LiquidGlassCard, LiquidMeshScreenBg } from '../components/LiquidGlassUI';

interface InboxZeroScreenProps {
  localFrame: number;
}

export const InboxZeroScreen: React.FC<InboxZeroScreenProps> = ({ localFrame }) => {
  const { fps } = useVideoConfig();

  // Swipe right gesture starts around frame 52
  const swipeProg = spring({
    frame: Math.max(0, localFrame - 52),
    fps,
    config: { damping: 16, stiffness: 85, mass: 0.9 },
  });

  // Learned Category Banner enters right after swipe finishes (~frame 92)
  const bannerProg = spring({
    frame: Math.max(0, localFrame - 92),
    fps,
    config: { damping: 16, stiffness: 130 },
  });

  // Second card gently tilts slightly near end (~frame 145)
  const card2Nudge = Math.sin(Math.max(0, localFrame - 140) * 0.08) * 10;

  const card1X = interpolate(swipeProg, [0, 1], [0, 440]);
  const card1Rot = interpolate(swipeProg, [0, 1], [0, 22]);
  const card1Opacity = interpolate(swipeProg, [0.55, 1], [1, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const confirmStampOpacity = interpolate(swipeProg, [0.06, 0.35], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const card2Scale = interpolate(swipeProg, [0, 1], [0.93, 1]);
  const card2Y = interpolate(swipeProg, [0, 1], [18, 0]);

  const remainingCount = swipeProg > 0.6 ? 2 : 3;

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden' }}>
      <LiquidMeshScreenBg frame={localFrame + 400} />

      <div
        style={{
          position: 'relative',
          zIndex: 10,
          height: '100%',
          padding: '60px 18px 34px 18px',
          display: 'flex',
          flexDirection: 'column',
          gap: 14,
        }}
      >
        {/* Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div>
            <div style={{ fontFamily: LG.font.display, fontSize: 23, fontWeight: 800, color: '#FFFFFF' }}>
              Inbox Zero
            </div>
            <div style={{ fontFamily: LG.font.body, fontSize: 12.5, color: '#94A3B8' }}>
              Осталось проверить: {remainingCount}
            </div>
          </div>
          <div
            style={{
              width: 30,
              height: 30,
              borderRadius: '50%',
              background: 'rgba(255,255,255,0.1)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#94A3B8',
            }}
          >
            <X size={16} />
          </div>
        </div>

        {/* 2-Tier Smart Learning Undo Banner */}
        <div
          style={{
            height: interpolate(bannerProg, [0, 1], [0, 86]),
            overflow: 'hidden',
            opacity: interpolate(bannerProg, [0, 0.5], [0, 1], { extrapolateRight: 'clamp' }),
            transform: `translateY(${interpolate(bannerProg, [0, 1], [-12, 0])}px)`,
          }}
        >
          <LiquidGlassCard accentColor={LG.dark.cyan} cornerRadius={18} padding={12}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8 }}>
              <Sparkles size={15} color={LG.dark.cyan} />
              <span style={{ fontFamily: LG.font.display, fontSize: 12, fontWeight: 700, color: '#FFFFFF' }}>
                Yandex Go → Транспорт (+ ещё 4 прошлых)
              </span>
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <span
                style={{
                  padding: '5px 11px',
                  borderRadius: 999,
                  background: `${LG.dark.cyan}24`,
                  color: LG.dark.cyan,
                  fontFamily: LG.font.display,
                  fontSize: 11,
                  fontWeight: 700,
                }}
              >
                Только эту
              </span>
              <span
                style={{
                  padding: '5px 11px',
                  borderRadius: 999,
                  background: `${LG.dark.crimson}24`,
                  color: LG.dark.crimson,
                  fontFamily: LG.font.display,
                  fontSize: 11,
                  fontWeight: 700,
                }}
              >
                Отменить
              </span>
            </div>
          </LiquidGlassCard>
        </div>

        {/* Swipe Card Stack */}
        <div
          style={{
            position: 'relative',
            flex: 1,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {/* Back Placeholder Card (3rd card) */}
          <div
            style={{
              position: 'absolute',
              width: '100%',
              height: 365,
              borderRadius: 28,
              background: 'rgba(255,255,255,0.04)',
              border: '1px solid rgba(255,255,255,0.1)',
              transform: `scale(${interpolate(swipeProg, [0, 1], [0.87, 0.93])}) translateY(${interpolate(
                swipeProg,
                [0, 1],
                [34, 18]
              )}px)`,
            }}
          />

          {/* Card 2: Coffee Boom (rises to front!) */}
          <div
            style={{
              position: 'absolute',
              width: '100%',
              height: 365,
              transform: `translateY(${card2Y}px) translateX(${swipeProg > 0.8 ? card2Nudge : 0}px) scale(${card2Scale})`,
            }}
          >
            <LiquidGlassCard
              cornerRadius={28}
              padding={22}
              accentColor={LG.dark.amber}
              style={{
                height: '100%',
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                justifyContent: 'space-between',
              }}
            >
              <div style={{ width: '100%', display: 'flex', justifyContent: 'space-between', fontSize: 11.5 }}>
                <span style={{ color: '#94A3B8' }}>Сегодня, 11:24</span>
                <span style={{ color: LG.dark.cyan, fontWeight: 700 }}>Kaspi Gold</span>
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12 }}>
                <div
                  style={{
                    width: 68,
                    height: 68,
                    borderRadius: '50%',
                    background: `${LG.dark.amber}28`,
                    border: `1px solid ${LG.dark.amber}66`,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: LG.dark.amber,
                  }}
                >
                  <Coffee size={30} />
                </div>
                <div style={{ fontFamily: LG.font.display, fontSize: 22, fontWeight: 800, color: '#FFFFFF' }}>
                  Coffee Boom
                </div>
                <div
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 30,
                    fontWeight: 800,
                    color: '#FFFFFF',
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  −2 450 ₸
                </div>
                <div style={{ display: 'flex', gap: 7 }}>
                  <span
                    style={{
                      padding: '5px 12px',
                      borderRadius: 999,
                      background: `${LG.dark.emerald}26`,
                      color: LG.dark.emerald,
                      fontFamily: LG.font.display,
                      fontSize: 12,
                      fontWeight: 700,
                    }}
                  >
                    Продукты и Еда
                  </span>
                  <span
                    style={{
                      padding: '5px 10px',
                      borderRadius: 999,
                      background: LG.dark.glassFillSubtle,
                      color: '#94A3B8',
                      fontSize: 11.5,
                    }}
                  >
                    Кофейни
                  </span>
                </div>
              </div>

              <div style={{ fontSize: 11, color: '#64748B', textAlign: 'center' }}>
                Покупка: 2 450 ₸ COFFEE BOOM ALMATY • Доступно: 642 300 ₸
              </div>
            </LiquidGlassCard>
          </div>

          {/* Card 1: Yandex Go (Swipes RIGHT with Emerald Confirm Glow!) */}
          {card1Opacity > 0.01 && (
            <div
              style={{
                position: 'absolute',
                width: '100%',
                height: 365,
                transform: `translateX(${card1X}px) rotate(${card1Rot}deg)`,
                opacity: card1Opacity,
              }}
            >
              <LiquidGlassCard
                cornerRadius={28}
                padding={22}
                accentColor={confirmStampOpacity > 0.2 ? LG.dark.emerald : LG.dark.cyan}
                style={{
                  height: '100%',
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  boxShadow:
                    confirmStampOpacity > 0.1
                      ? `0 20px 50px rgba(0,0,0,0.5), 0 0 38px ${LG.dark.emerald}55`
                      : undefined,
                }}
              >
                {/* Emerald Confirm Stamp */}
                {confirmStampOpacity > 0.02 && (
                  <div
                    style={{
                      position: 'absolute',
                      top: 26,
                      left: 20,
                      padding: '6px 14px',
                      borderRadius: 12,
                      border: `2px solid ${LG.dark.emerald}`,
                      background: `${LG.dark.emerald}26`,
                      color: LG.dark.emerald,
                      fontFamily: LG.font.display,
                      fontSize: 13,
                      fontWeight: 800,
                      letterSpacing: '0.06em',
                      transform: 'rotate(-10deg)',
                      opacity: confirmStampOpacity,
                    }}
                  >
                    ПОДТВЕРДИТЬ ✓
                  </div>
                )}

                <div style={{ width: '100%', display: 'flex', justifyContent: 'space-between', fontSize: 11.5 }}>
                  <span style={{ color: '#94A3B8' }}>Сегодня, 09:15</span>
                  <span style={{ color: LG.dark.cyan, fontWeight: 700 }}>Freedom Card</span>
                </div>

                <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12 }}>
                  <div
                    style={{
                      width: 68,
                      height: 68,
                      borderRadius: '50%',
                      background: `${LG.dark.cyan}28`,
                      border: `1px solid ${LG.dark.cyan}66`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: LG.dark.cyan,
                    }}
                  >
                    <Car size={30} />
                  </div>
                  <div style={{ fontFamily: LG.font.display, fontSize: 22, fontWeight: 800, color: '#FFFFFF' }}>
                    Yandex Go
                  </div>
                  <div
                    style={{
                      fontFamily: LG.font.display,
                      fontSize: 30,
                      fontWeight: 800,
                      color: '#FFFFFF',
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    −1 850 ₸
                  </div>
                  <div style={{ display: 'flex', gap: 7 }}>
                    <span
                      style={{
                        padding: '5px 12px',
                        borderRadius: 999,
                        background: `${LG.dark.cyan}26`,
                        color: LG.dark.cyan,
                        fontFamily: LG.font.display,
                        fontSize: 12,
                        fontWeight: 700,
                      }}
                    >
                      Транспорт
                    </span>
                    <span
                      style={{
                        padding: '5px 10px',
                        borderRadius: 999,
                        background: LG.dark.glassFillSubtle,
                        color: '#94A3B8',
                        fontSize: 11.5,
                      }}
                    >
                      Такси
                    </span>
                  </div>
                </div>

                <div style={{ fontSize: 11, color: '#64748B', textAlign: 'center' }}>
                  Списание 1 850 KZT • YANDEX.GO ALMATY
                </div>
              </LiquidGlassCard>
            </div>
          )}
        </div>

        {/* Bottom Triage Action Bar */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 18 }}>
          <div
            style={{
              width: 54,
              height: 54,
              borderRadius: '50%',
              background: `${LG.dark.crimson}22`,
              border: `1px solid ${LG.dark.crimson}66`,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: LG.dark.crimson,
            }}
          >
            <X size={24} strokeWidth={2.6} />
          </div>

          <div
            style={{
              padding: '13px 20px',
              borderRadius: 999,
              background: LG.dark.glassFillStandard,
              border: `1px solid ${LG.dark.specularSecondary}`,
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              color: '#FFFFFF',
              fontFamily: LG.font.display,
              fontSize: 13,
              fontWeight: 700,
            }}
          >
            <Tag size={15} color={LG.dark.cyan} />
            <span>Категория</span>
          </div>

          <div
            style={{
              width: 54,
              height: 54,
              borderRadius: '50%',
              background: `linear-gradient(135deg, ${LG.dark.emerald}, ${LG.dark.cyan})`,
              boxShadow: `0 0 24px ${LG.dark.emerald}66`,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#FFFFFF',
              transform: `scale(${swipeProg > 0.1 && swipeProg < 0.7 ? 1.12 : 1})`,
            }}
          >
            <Check size={24} strokeWidth={2.8} />
          </div>
        </div>
      </div>
    </div>
  );
};
