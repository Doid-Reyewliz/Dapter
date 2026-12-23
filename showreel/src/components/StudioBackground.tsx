import React from 'react';
import { AbsoluteFill, interpolate, useCurrentFrame } from 'remotion';
import { LG } from '../theme';

interface StudioBackgroundProps {
  accentPrimary?: string;
  accentSecondary?: string;
  intensity?: number;
}

const PARTICLES = [
  { x: 110, y: 180, r: 3.5, speed: 0.7, phase: 0.2, color: '#06B6D4' },
  { x: 960, y: 240, r: 4.5, speed: 0.55, phase: 1.4, color: '#6366F1' },
  { x: 180, y: 610, r: 2.8, speed: 0.85, phase: 2.1, color: '#8B5CF6' },
  { x: 910, y: 540, r: 3.2, speed: 0.65, phase: 3.0, color: '#10B981' },
  { x: 85, y: 1020, r: 4.0, speed: 0.5, phase: 4.2, color: '#06B6D4' },
  { x: 990, y: 980, r: 3.0, speed: 0.9, phase: 5.1, color: '#6366F1' },
  { x: 540, y: 120, r: 2.5, speed: 0.75, phase: 0.9, color: '#FFFFFF' },
  { x: 320, y: 1240, r: 3.6, speed: 0.6, phase: 2.8, color: '#10B981' },
  { x: 780, y: 1190, r: 2.6, speed: 0.8, phase: 3.7, color: '#8B5CF6' },
  { x: 240, y: 340, r: 2.2, speed: 1.0, phase: 1.7, color: '#FFFFFF' },
  { x: 840, y: 360, r: 2.4, speed: 0.95, phase: 4.8, color: '#06B6D4' },
  { x: 500, y: 1290, r: 3.1, speed: 0.7, phase: 5.6, color: '#6366F1' },
];

export const StudioBackground: React.FC<StudioBackgroundProps> = ({
  accentPrimary = LG.dark.indigo,
  accentSecondary = LG.dark.cyan,
  intensity = 1,
}) => {
  const frame = useCurrentFrame();
  const t = frame / 60;

  const orb1X = Math.sin(t * 0.45) * 90;
  const orb1Y = Math.cos(t * 0.35) * 70;
  const orb2X = Math.cos(t * 0.38) * 110;
  const orb2Y = Math.sin(t * 0.42) * 85;
  const orb3X = Math.sin(t * 0.3 + 1.5) * 95;
  const orb3Y = Math.cos(t * 0.32 + 1.2) * 65;

  const sweepX = interpolate(frame % 360, [0, 360], [-500, 1580]);

  return (
    <AbsoluteFill
      style={{
        background: `linear-gradient(170deg, #070A13 0%, ${LG.dark.midnightBase} 42%, #0B1224 78%, #04060B 100%)`,
        overflow: 'hidden',
      }}
    >
      {/* Architectural micro-dot matrix */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          backgroundImage:
            'radial-gradient(rgba(148, 163, 184, 0.14) 1px, transparent 1px)',
          backgroundSize: '36px 36px',
          opacity: 0.35,
          maskImage:
            'radial-gradient(ellipse 75% 65% at 50% 48%, rgba(0,0,0,0.95) 0%, transparent 100%)',
          WebkitMaskImage:
            'radial-gradient(ellipse 75% 65% at 50% 48%, rgba(0,0,0,0.95) 0%, transparent 100%)',
        }}
      />

      {/* Ambient Liquid Mesh Orbs */}
      <div
        style={{
          position: 'absolute',
          left: 120 + orb1X,
          top: 90 + orb1Y,
          width: 760,
          height: 760,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${accentPrimary}66 0%, ${accentPrimary}1F 45%, transparent 72%)`,
          filter: 'blur(90px)',
          opacity: 0.72 * intensity,
        }}
      />
      <div
        style={{
          position: 'absolute',
          right: -120 + orb2X,
          top: 420 + orb2Y,
          width: 720,
          height: 720,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${accentSecondary}59 0%, ${accentSecondary}1A 45%, transparent 72%)`,
          filter: 'blur(95px)',
          opacity: 0.68 * intensity,
        }}
      />
      <div
        style={{
          position: 'absolute',
          left: 140 + orb3X,
          bottom: -160 + orb3Y,
          width: 820,
          height: 620,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${LG.dark.purple}4D 0%, ${LG.dark.emerald}22 50%, transparent 75%)`,
          filter: 'blur(100px)',
          opacity: 0.62 * intensity,
        }}
      />

      {/* Subtle diagonal volumetric light beam */}
      <div
        style={{
          position: 'absolute',
          top: -240,
          left: sweepX,
          width: 340,
          height: 1900,
          background:
            'linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.035) 50%, transparent 100%)',
          transform: 'rotate(22deg)',
          pointerEvents: 'none',
        }}
      />

      {/* Floating ambient bokeh dust particles */}
      {PARTICLES.map((p, idx) => {
        const dy = Math.sin(t * p.speed + p.phase) * 28;
        const dx = Math.cos(t * (p.speed * 0.7) + p.phase) * 16;
        const pulse = 0.35 + 0.55 * (0.5 + 0.5 * Math.sin(t * 1.8 + p.phase));
        return (
          <div
            key={idx}
            style={{
              position: 'absolute',
              left: p.x + dx,
              top: p.y + dy,
              width: p.r * 2,
              height: p.r * 2,
              borderRadius: '50%',
              backgroundColor: p.color,
              opacity: pulse * 0.65,
              boxShadow: `0 0 ${p.r * 5}px ${p.color}`,
            }}
          />
        );
      })}

      {/* Soft cinematic vignette */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse 90% 85% at 50% 45%, transparent 55%, rgba(2, 4, 10, 0.72) 100%)',
          pointerEvents: 'none',
        }}
      />
    </AbsoluteFill>
  );
};
