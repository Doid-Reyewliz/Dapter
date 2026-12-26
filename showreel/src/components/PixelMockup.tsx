import React from 'react';
import { Wifi, Signal, Sparkles } from 'lucide-react';
import { Img, interpolate, staticFile } from 'remotion';
import { M3 } from '../theme';

export interface PixelHeadsUpNotification {
  bank: 'kaspi' | 'halyk' | 'freedom';
  title: string;
  subtitle: string;
  amount: string;
  badgeText?: string;
  progress: number; // 0..1 slide-in
}

export interface PixelTouchPoint {
  x: number; // 0..PIXEL_WIDTH
  y: number; // 0..PIXEL_HEIGHT
  progress: number; // 0..1 pulse
  color?: string;
}

interface PixelMockupProps {
  children: React.ReactNode;
  rotateX?: number;
  rotateY?: number;
  rotateZ?: number;
  scale?: number;
  translateX?: number;
  translateY?: number;
  accentGlow?: string;
  glintProgress?: number; // -0.4 .. 1.4
  isLightStatusBar?: boolean;
  notification?: PixelHeadsUpNotification;
  aiEdgeGlow?: number; // 0..1 Gemini Intelligence energy perimeter
  aiGlowPhase?: number; // animated angle in degrees
  touchPoint?: PixelTouchPoint;
  opacity?: number;
  frameColor?: 'obsidian' | 'porcelain';
}

export const PIXEL_WIDTH = 412;
export const PIXEL_HEIGHT = 892;
const BEZEL = 10;

const BANK_ASSETS: Record<'kaspi' | 'halyk' | 'freedom', string> = {
  kaspi: 'assets/ic_bank_kaspi.webp',
  halyk: 'assets/ic_bank_halyk.webp',
  freedom: 'assets/ic_bank_freedom.webp',
};

export const PixelMockup: React.FC<PixelMockupProps> = ({
  children,
  rotateX = 0,
  rotateY = 0,
  rotateZ = 0,
  scale = 1,
  translateX = 0,
  translateY = 0,
  accentGlow = M3.brand.blue,
  glintProgress = -0.5,
  isLightStatusBar = false,
  notification,
  aiEdgeGlow = 0,
  aiGlowPhase = 0,
  touchPoint,
  opacity = 1,
  frameColor = 'obsidian',
}) => {
  const rimShift = interpolate(rotateY, [-28, 28], [18, 82], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const statusColor = isLightStatusBar ? '#0F172A' : '#F8FAFC';
  const gestureBarColor = isLightStatusBar
    ? 'rgba(15, 23, 42, 0.36)'
    : 'rgba(241, 245, 249, 0.85)';

  // Authentic Google Pixel 10 Pro satin aerospace aluminum rail gradient
  const chassisGradient =
    frameColor === 'porcelain'
      ? `linear-gradient(135deg, #F8FAFC 0%, #CBD5E1 ${rimShift}%, #94A3B8 68%, #E2E8F0 100%)`
      : `linear-gradient(135deg, #8B97AD 0%, #3A455A ${rimShift}%, #1A202E 62%, #596780 100%)`;

  const buttonGradient =
    frameColor === 'porcelain'
      ? 'linear-gradient(180deg, #E2E8F0, #94A3B8, #CBD5E1)'
      : 'linear-gradient(180deg, #7C89A0, #2E3748, #59667E)';

  // Side extrusion depth illusion when rotated on Y axis
  const sideDepth = interpolate(Math.abs(rotateY), [0, 26], [0, 12], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const sideOffset = rotateY > 0 ? -sideDepth : sideDepth;

  // Pixel Camera Bar edge silhouette peeking from behind during strong yaw
  const visorPeek = interpolate(Math.abs(rotateY), [6, 26], [0, 7], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <div
      style={{
        perspective: 1900,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        opacity,
      }}
    >
      <div
        style={{
          position: 'relative',
          width: PIXEL_WIDTH + BEZEL * 2,
          height: PIXEL_HEIGHT + BEZEL * 2,
          transform: `translate3d(${translateX}px, ${translateY}px, 0) scale(${scale}) rotateX(${rotateX}deg) rotateY(${rotateY}deg) rotateZ(${rotateZ}deg)`,
          transformStyle: 'preserve-3d',
        }}
      >
        {/* Dynamic Studio Floor Halo under Google Pixel */}
        <div
          style={{
            position: 'absolute',
            inset: -26,
            borderRadius: 72,
            background: `radial-gradient(ellipse at 50% 54%, ${accentGlow}4A 0%, ${M3.brand.violet}22 48%, transparent 74%)`,
            filter: 'blur(42px)',
            transform: 'translateZ(-44px) translateY(22px)',
            pointerEvents: 'none',
          }}
        />

        {/* Subtle 3D Backplate Depth Rail */}
        {sideDepth > 0.5 && (
          <div
            style={{
              position: 'absolute',
              inset: 0,
              borderRadius: 56,
              background: frameColor === 'porcelain' ? '#94A3B8' : '#1E2636',
              transform: `translateX(${sideOffset}px) translateZ(-6px)`,
              boxShadow: '0 24px 50px rgba(0,0,0,0.45)',
            }}
          />
        )}

        {/* Iconic Pixel Camera Bar Protrusion Hint on angled turns */}
        {visorPeek > 0.5 && (
          <div
            style={{
              position: 'absolute',
              top: 112,
              left: rotateY > 0 ? -visorPeek - 2 : undefined,
              right: rotateY <= 0 ? -visorPeek - 2 : undefined,
              width: visorPeek + 8,
              height: 114,
              borderRadius: 10,
              background:
                'linear-gradient(180deg, #64748B 0%, #334155 45%, #1E293B 100%)',
              boxShadow: '0 6px 18px rgba(0,0,0,0.5)',
              transform: 'translateZ(-8px)',
            }}
          />
        )}

        {/* Signature Google Pixel Right-Side Hardware Buttons (Power ABOVE Volume Rocker!) */}
        {/* Power Button (Top Right — Pixel signature!) */}
        <div
          style={{
            position: 'absolute',
            right: -4.5,
            top: 236,
            width: 4.5,
            height: 54,
            borderRadius: '0 4px 4px 0',
            background: buttonGradient,
            boxShadow: '1px 0 3px rgba(0,0,0,0.45)',
          }}
        />
        {/* Volume Rocker (Below Power — Pixel signature!) */}
        <div
          style={{
            position: 'absolute',
            right: -4.5,
            top: 316,
            width: 4.5,
            height: 108,
            borderRadius: '0 4px 4px 0',
            background: buttonGradient,
            boxShadow: '1px 0 3px rgba(0,0,0,0.45)',
          }}
        />
        {/* Subtle Antenna Band Lines */}
        <div
          style={{
            position: 'absolute',
            left: 0,
            top: 122,
            width: 3,
            height: 7,
            background: 'rgba(148,163,184,0.35)',
          }}
        />
        <div
          style={{
            position: 'absolute',
            right: 0,
            top: 122,
            width: 3,
            height: 7,
            background: 'rgba(148,163,184,0.35)',
          }}
        />

        {/* Outer Satin Aluminum Pixel 10 Pro Chassis */}
        <div
          style={{
            position: 'relative',
            width: '100%',
            height: '100%',
            borderRadius: 56,
            padding: 3.5,
            background: chassisGradient,
            boxShadow: `
              0 52px 104px rgba(0, 0, 0, 0.74),
              0 18px 40px rgba(0, 0, 0, 0.56),
              0 0 0 1px rgba(255, 255, 255, 0.16),
              inset 0 1px 2px rgba(255, 255, 255, 0.5)
            `,
          }}
        >
          {/* Inner Ultra-Slim Symmetrical Pixel Glass Bezel */}
          <div
            style={{
              position: 'relative',
              width: '100%',
              height: '100%',
              borderRadius: 52.5,
              padding: BEZEL - 3.5,
              background: '#05070B',
              boxShadow: 'inset 0 0 0 1px rgba(255,255,255,0.06)',
            }}
          >
            {/* Super Actua OLED Display Viewport */}
            <div
              style={{
                position: 'relative',
                width: PIXEL_WIDTH,
                height: PIXEL_HEIGHT,
                borderRadius: 46,
                overflow: 'hidden',
                backgroundColor: M3.dark.background,
              }}
            >
              {/* Live App Screen Content */}
              <div style={{ position: 'absolute', inset: 0 }}>{children}</div>

              {/* Gemini Intelligence Active Perimeter Energy Halo */}
              {aiEdgeGlow > 0.01 && (
                <div
                  style={{
                    position: 'absolute',
                    inset: 0,
                    borderRadius: 46,
                    pointerEvents: 'none',
                    zIndex: 42,
                    opacity: aiEdgeGlow,
                    padding: 4,
                    background: `conic-gradient(from ${aiGlowPhase}deg at 50% 50%, ${M3.gemini.blue}, ${M3.gemini.indigo}, ${M3.gemini.cyan}, ${M3.gemini.violet}, ${M3.gemini.blue})`,
                    WebkitMask:
                      'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
                    WebkitMaskComposite: 'xor',
                    maskComposite: 'exclude',
                    filter: 'blur(4px)',
                  }}
                />
              )}
              {aiEdgeGlow > 0.01 && (
                <div
                  style={{
                    position: 'absolute',
                    inset: -2,
                    borderRadius: 48,
                    pointerEvents: 'none',
                    zIndex: 41,
                    opacity: aiEdgeGlow * 0.65,
                    boxShadow: `inset 0 0 38px ${M3.gemini.blue}88, inset 0 0 72px ${M3.gemini.violet}55`,
                  }}
                />
              )}

              {/* Authentic Android 16 Status Bar */}
              <div
                style={{
                  position: 'absolute',
                  top: 0,
                  left: 0,
                  right: 0,
                  height: 46,
                  padding: '0 24px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  zIndex: 48,
                  pointerEvents: 'none',
                }}
              >
                {/* Left: Clock + Google G icon (matching real Pixel screenshots) */}
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 14,
                      fontWeight: 600,
                      letterSpacing: '-0.01em',
                      color: statusColor,
                      fontVariantNumeric: 'tabular-nums',
                    }}
                  >
                    12:00
                  </span>
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 13,
                      fontWeight: 800,
                      color: statusColor,
                      opacity: 0.9,
                    }}
                  >
                    G
                  </span>
                </div>

                {/* Right: Wi-Fi, 5G, Signal, Horizontal Battery Pill */}
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: statusColor }}>
                  <Wifi size={14} strokeWidth={2.4} />
                  <span
                    style={{
                      fontFamily: M3.font.display,
                      fontSize: 12,
                      fontWeight: 700,
                      letterSpacing: '-0.02em',
                    }}
                  >
                    5G
                  </span>
                  <Signal size={14} strokeWidth={2.4} />
                  {/* Android 16 Horizontal Pill Battery */}
                  <div style={{ display: 'flex', alignItems: 'center', gap: 1.5 }}>
                    <div
                      style={{
                        width: 23,
                        height: 12,
                        borderRadius: 4,
                        border: `1.5px solid ${statusColor}`,
                        padding: 1.5,
                        display: 'flex',
                        alignItems: 'center',
                      }}
                    >
                      <div
                        style={{
                          width: '86%',
                          height: '100%',
                          borderRadius: 2,
                          backgroundColor: statusColor,
                        }}
                      />
                    </div>
                    <div
                      style={{
                        width: 2,
                        height: 5,
                        borderRadius: '0 2px 2px 0',
                        backgroundColor: statusColor,
                        opacity: 0.75,
                      }}
                    />
                  </div>
                </div>
              </div>

              {/* Signature Google Pixel Center Punch-Hole Camera */}
              <div
                style={{
                  position: 'absolute',
                  top: 13,
                  left: '50%',
                  transform: 'translateX(-50%)',
                  width: 19,
                  height: 19,
                  borderRadius: '50%',
                  background: 'radial-gradient(circle at 38% 35%, #1E293B 0%, #030508 60%, #000000 100%)',
                  boxShadow: 'inset 0 0 2px rgba(255,255,255,0.22), 0 0 0 1px rgba(0,0,0,0.9)',
                  zIndex: 55,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  pointerEvents: 'none',
                }}
              >
                <div
                  style={{
                    width: 6,
                    height: 6,
                    borderRadius: '50%',
                    background: 'radial-gradient(circle at 35% 35%, #60A5FA 0%, #1E3A8A 55%, #020617 100%)',
                    opacity: 0.85,
                  }}
                />
              </div>

              {/* Android 16 Material 3 Expressive Heads-Up Bank Notification */}
              {notification && notification.progress > 0.01 && (
                <div
                  style={{
                    position: 'absolute',
                    top: 48,
                    left: 14,
                    right: 14,
                    zIndex: 60,
                    transform: `translateY(${interpolate(notification.progress, [0, 1], [-110, 0])}px) scale(${interpolate(notification.progress, [0, 1], [0.92, 1])})`,
                    opacity: interpolate(notification.progress, [0, 0.35], [0, 1], {
                      extrapolateRight: 'clamp',
                    }),
                    borderRadius: 26,
                    padding: '12px 14px',
                    background: isLightStatusBar ? '#FFFFFF' : '#1E2A44',
                    boxShadow:
                      '0 22px 44px rgba(0, 0, 0, 0.45), 0 0 0 1px rgba(143, 163, 249, 0.24)',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 12,
                  }}
                >
                  <div
                    style={{
                      width: 40,
                      height: 40,
                      borderRadius: '50%',
                      overflow: 'hidden',
                      flexShrink: 0,
                      background: '#FFFFFF',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <Img
                      src={staticFile(BANK_ASSETS[notification.bank])}
                      style={{ width: 40, height: 40, objectFit: 'cover' }}
                    />
                  </div>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'space-between',
                        gap: 8,
                      }}
                    >
                      <span
                        style={{
                          fontFamily: M3.font.display,
                          fontSize: 13.5,
                          fontWeight: 700,
                          color: isLightStatusBar ? '#0F172A' : '#F1F5F9',
                          whiteSpace: 'nowrap',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                        }}
                      >
                        {notification.title}
                      </span>
                      <span
                        style={{
                          fontFamily: M3.font.display,
                          fontSize: 13.5,
                          fontWeight: 800,
                          color: isLightStatusBar ? '#BE123C' : '#FDA4AF',
                          fontVariantNumeric: 'tabular-nums',
                          flexShrink: 0,
                        }}
                      >
                        {notification.amount}
                      </span>
                    </div>
                    <div
                      style={{
                        marginTop: 2,
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'space-between',
                        gap: 6,
                      }}
                    >
                      <span
                        style={{
                          fontFamily: M3.font.body,
                          fontSize: 11.5,
                          fontWeight: 500,
                          color: isLightStatusBar ? '#475569' : '#A5B4CF',
                        }}
                      >
                        {notification.subtitle}
                      </span>
                      {notification.badgeText && (
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 4,
                            padding: '2px 7px',
                            borderRadius: 999,
                            background: isLightStatusBar ? '#DEE9FD' : '#1E2F5E',
                            color: isLightStatusBar ? '#072054' : '#DEE9FD',
                            fontFamily: M3.font.display,
                            fontSize: 10,
                            fontWeight: 700,
                          }}
                        >
                          <Sparkles size={10} />
                          {notification.badgeText}
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {/* Interactive Touch Feedback Ring */}
              {touchPoint && touchPoint.progress > 0.01 && touchPoint.progress < 0.99 && (
                <div
                  style={{
                    position: 'absolute',
                    left: touchPoint.x,
                    top: touchPoint.y,
                    width: 46,
                    height: 46,
                    marginLeft: -23,
                    marginTop: -23,
                    borderRadius: '50%',
                    border: `2.5px solid ${touchPoint.color ?? M3.brand.iris}`,
                    background: `${touchPoint.color ?? M3.brand.iris}2E`,
                    transform: `scale(${interpolate(touchPoint.progress, [0, 0.5, 1], [0.4, 1.15, 1.55])})`,
                    opacity: interpolate(touchPoint.progress, [0, 0.25, 1], [0, 0.95, 0]),
                    pointerEvents: 'none',
                    zIndex: 62,
                  }}
                />
              )}

              {/* Diagonal OLED Glass Specular Glint */}
              {glintProgress > -0.3 && glintProgress < 1.3 && (
                <div
                  style={{
                    position: 'absolute',
                    top: -160,
                    left: interpolate(glintProgress, [-0.3, 1.3], [-320, 620]),
                    width: 170,
                    height: 1220,
                    background:
                      'linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.12) 48%, rgba(255,255,255,0.03) 65%, transparent 100%)',
                    transform: 'rotate(20deg)',
                    pointerEvents: 'none',
                    zIndex: 64,
                  }}
                />
              )}

              {/* Android 16 Bottom Gesture Handle */}
              <div
                style={{
                  position: 'absolute',
                  bottom: 8,
                  left: '50%',
                  transform: 'translateX(-50%)',
                  width: 124,
                  height: 4.5,
                  borderRadius: 999,
                  backgroundColor: gestureBarColor,
                  zIndex: 55,
                  pointerEvents: 'none',
                }}
              />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
