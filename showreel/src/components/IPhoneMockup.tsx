import React from 'react';
import { Wifi, BatteryFull, Signal, CheckCircle2, Sparkles } from 'lucide-react';
import { interpolate } from 'remotion';
import { LG } from '../theme';

export interface DynamicIslandToast {
  title: string;
  amount?: string;
  accentColor?: string;
  progress: number; // 0..1 expanded
}

interface IPhoneMockupProps {
  children: React.ReactNode;
  rotateX?: number;
  rotateY?: number;
  rotateZ?: number;
  scale?: number;
  translateX?: number;
  translateY?: number;
  accentGlow?: string;
  glintProgress?: number; // -0.3 .. 1.3
  isLightStatusBar?: boolean;
  dynamicIslandToast?: DynamicIslandToast;
  opacity?: number;
}

export const IPHONE_WIDTH = 414;
export const IPHONE_HEIGHT = 862;
const BEZEL = 12;

export const IPhoneMockup: React.FC<IPhoneMockupProps> = ({
  children,
  rotateX = 0,
  rotateY = 0,
  rotateZ = 0,
  scale = 1,
  translateX = 0,
  translateY = 0,
  accentGlow = LG.dark.cyan,
  glintProgress = -0.5,
  isLightStatusBar = false,
  dynamicIslandToast,
  opacity = 1,
}) => {
  const islandProg = dynamicIslandToast ? dynamicIslandToast.progress : 0;
  const islandW = interpolate(islandProg, [0, 1], [116, 336]);
  const islandH = interpolate(islandProg, [0, 1], [32, 60]);
  const islandRadius = interpolate(islandProg, [0, 1], [18, 28]);

  const rimShift = interpolate(rotateY, [-25, 25], [20, 80], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const statusColor = isLightStatusBar ? '#0F172A' : '#FFFFFF';

  return (
    <div
      style={{
        perspective: 1800,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        opacity,
      }}
    >
      <div
        style={{
          position: 'relative',
          width: IPHONE_WIDTH + BEZEL * 2,
          height: IPHONE_HEIGHT + BEZEL * 2,
          transform: `translate3d(${translateX}px, ${translateY}px, 0) scale(${scale}) rotateX(${rotateX}deg) rotateY(${rotateY}deg) rotateZ(${rotateZ}deg)`,
          transformStyle: 'preserve-3d',
        }}
      >
        {/* Floor Ambient Halo under iPhone */}
        <div
          style={{
            position: 'absolute',
            inset: -24,
            borderRadius: 76,
            background: `radial-gradient(ellipse at 50% 55%, ${accentGlow}44 0%, ${LG.dark.indigo}24 45%, transparent 72%)`,
            filter: 'blur(38px)',
            transform: 'translateZ(-40px) translateY(24px)',
            pointerEvents: 'none',
          }}
        />

        {/* Hardware Side Buttons (Titanium) */}
        {/* Action button */}
        <div
          style={{
            position: 'absolute',
            left: -4,
            top: 158,
            width: 4,
            height: 30,
            borderRadius: '3px 0 0 3px',
            background: 'linear-gradient(180deg, #94A3B8, #334155, #64748B)',
          }}
        />
        {/* Volume Up */}
        <div
          style={{
            position: 'absolute',
            left: -4,
            top: 214,
            width: 4,
            height: 54,
            borderRadius: '3px 0 0 3px',
            background: 'linear-gradient(180deg, #94A3B8, #334155, #64748B)',
          }}
        />
        {/* Volume Down */}
        <div
          style={{
            position: 'absolute',
            left: -4,
            top: 282,
            width: 4,
            height: 54,
            borderRadius: '3px 0 0 3px',
            background: 'linear-gradient(180deg, #94A3B8, #334155, #64748B)',
          }}
        />
        {/* Power Button */}
        <div
          style={{
            position: 'absolute',
            right: -4,
            top: 238,
            width: 4,
            height: 82,
            borderRadius: '0 3px 3px 0',
            background: 'linear-gradient(180deg, #94A3B8, #334155, #64748B)',
          }}
        />

        {/* Outer Brushed Titanium Chassis */}
        <div
          style={{
            position: 'relative',
            width: '100%',
            height: '100%',
            borderRadius: 62,
            padding: 3.5,
            background: `linear-gradient(135deg, rgba(226,232,240,0.68) 0%, rgba(71,85,105,0.92) ${rimShift}%, rgba(15,23,42,0.98) 65%, rgba(148,163,184,0.55) 100%)`,
            boxShadow: `
              0 46px 96px rgba(0, 0, 0, 0.72),
              0 16px 36px rgba(0, 0, 0, 0.55),
              0 0 0 1px rgba(255, 255, 255, 0.14),
              inset 0 1px 2px rgba(255, 255, 255, 0.45)
            `,
          }}
        >
          {/* Inner Jet-Black Glass Bezel */}
          <div
            style={{
              position: 'relative',
              width: '100%',
              height: '100%',
              borderRadius: 58.5,
              backgroundColor: '#05070C',
              padding: BEZEL - 3.5,
              boxShadow: 'inset 0 0 0 1.5px rgba(255,255,255,0.08)',
            }}
          >
            {/* Actual Display Viewport */}
            <div
              style={{
                position: 'relative',
                width: IPHONE_WIDTH,
                height: IPHONE_HEIGHT,
                borderRadius: 50,
                overflow: 'hidden',
                backgroundColor: LG.dark.midnightBase,
              }}
            >
              {/* App Screen Content */}
              {children}

              {/* iOS Status Bar */}
              <div
                style={{
                  position: 'absolute',
                  top: 0,
                  left: 0,
                  right: 0,
                  height: 52,
                  padding: '0 26px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  zIndex: 50,
                  pointerEvents: 'none',
                  opacity: interpolate(islandProg, [0, 0.45], [1, 0], {
                    extrapolateRight: 'clamp',
                  }),
                }}
              >
                <span
                  style={{
                    fontFamily: LG.font.display,
                    fontSize: 15,
                    fontWeight: 700,
                    color: statusColor,
                    letterSpacing: '-0.02em',
                  }}
                >
                  9:41
                </span>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: statusColor }}>
                  <Signal size={15} strokeWidth={2.4} />
                  <Wifi size={15} strokeWidth={2.4} />
                  <BatteryFull size={19} strokeWidth={2.2} />
                </div>
              </div>

              {/* Animated Dynamic Island */}
              <div
                style={{
                  position: 'absolute',
                  top: 11,
                  left: '50%',
                  transform: 'translateX(-50%)',
                  width: islandW,
                  height: islandH,
                  borderRadius: islandRadius,
                  backgroundColor: '#020306',
                  boxShadow:
                    islandProg > 0.05
                      ? `0 12px 32px rgba(0,0,0,0.68), 0 0 0 1px ${dynamicIslandToast?.accentColor ?? LG.dark.emerald}66`
                      : 'inset 0 0 0 1px rgba(255,255,255,0.06)',
                  zIndex: 60,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  padding: islandProg > 0.2 ? '0 14px' : '0 10px',
                  overflow: 'hidden',
                }}
              >
                {islandProg < 0.2 ? (
                  <div
                    style={{
                      marginLeft: 'auto',
                      width: 11,
                      height: 11,
                      borderRadius: '50%',
                      background:
                        'radial-gradient(circle at 35% 35%, #3B82F6 0%, #1E1B4B 45%, #020617 100%)',
                      border: '1px solid rgba(255,255,255,0.12)',
                    }}
                  />
                ) : (
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      width: '100%',
                      opacity: interpolate(islandProg, [0.35, 0.85], [0, 1], {
                        extrapolateLeft: 'clamp',
                        extrapolateRight: 'clamp',
                      }),
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                      <div
                        style={{
                          width: 34,
                          height: 34,
                          borderRadius: '50%',
                          background: `${dynamicIslandToast?.accentColor ?? LG.dark.emerald}26`,
                          border: `1px solid ${dynamicIslandToast?.accentColor ?? LG.dark.emerald}77`,
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center',
                          color: dynamicIslandToast?.accentColor ?? LG.dark.emerald,
                        }}
                      >
                        {dynamicIslandToast?.amount ? (
                          <CheckCircle2 size={18} />
                        ) : (
                          <Sparkles size={17} />
                        )}
                      </div>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
                        <span
                          style={{
                            fontFamily: LG.font.display,
                            fontSize: 12.5,
                            fontWeight: 700,
                            color: '#FFFFFF',
                            whiteSpace: 'nowrap',
                          }}
                        >
                          {dynamicIslandToast?.title}
                        </span>
                        <span
                          style={{
                            fontFamily: LG.font.body,
                            fontSize: 10.5,
                            color: '#94A3B8',
                            whiteSpace: 'nowrap',
                          }}
                        >
                          Dapter • Авто-распознавание
                        </span>
                      </div>
                    </div>
                    {dynamicIslandToast?.amount && (
                      <span
                        style={{
                          fontFamily: LG.font.display,
                          fontSize: 13.5,
                          fontWeight: 800,
                          color: dynamicIslandToast.accentColor ?? LG.dark.emerald,
                          fontVariantNumeric: 'tabular-nums',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {dynamicIslandToast.amount}
                      </span>
                    )}
                  </div>
                )}
              </div>

              {/* Home Indicator Bar */}
              <div
                style={{
                  position: 'absolute',
                  bottom: 8,
                  left: '50%',
                  transform: 'translateX(-50%)',
                  width: 136,
                  height: 5,
                  borderRadius: 999,
                  backgroundColor: isLightStatusBar
                    ? 'rgba(15, 23, 42, 0.35)'
                    : 'rgba(255, 255, 255, 0.42)',
                  zIndex: 55,
                  pointerEvents: 'none',
                }}
              />

              {/* Moving Optical Glass Glint Sweep */}
              <div
                style={{
                  position: 'absolute',
                  inset: 0,
                  pointerEvents: 'none',
                  zIndex: 70,
                  overflow: 'hidden',
                  borderRadius: 50,
                }}
              >
                <div
                  style={{
                    position: 'absolute',
                    top: -120,
                    left: interpolate(glintProgress, [0, 1], [-280, 560]),
                    width: 180,
                    height: 1120,
                    background:
                      'linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.14) 48%, rgba(255,255,255,0.03) 65%, transparent 100%)',
                    transform: 'rotate(24deg)',
                  }}
                />
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
