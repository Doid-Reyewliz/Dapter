import React from 'react';
import { AbsoluteFill, interpolate, useCurrentFrame } from 'remotion';
import { M3 } from '../theme';

interface StudioBackgroundProps {
  accentPrimary?: string;
  accentSecondary?: string;
  intensity?: number;
  lightWash?: number; // 0..1 subtle studio brightening during Light Theme demo
}

const PARTICLES = [
  { x: 96, y: 170, r: 3.2, speed: 0.65, phase: 0.3, color: M3.brand.iris },
  { x: 970, y: 230, r: 4.0, speed: 0.55, phase: 1.5, color: M3.brand.cyan },
  { x: 165, y: 590, r: 2.6, speed: 0.8, phase: 2.2, color: M3.brand.blue },
  { x: 925, y: 530, r: 3.1, speed: 0.6, phase: 3.1, color: M3.brand.emerald },
  { x: 88, y: 1010, r: 3.8, speed: 0.5, phase: 4.1, color: M3.brand.cyan },
  { x: 985, y: 970, r: 2.9, speed: 0.85, phase: 5.0, color: M3.brand.iris },
  { x: 540, y: 110, r: 2.4, speed: 0.72, phase: 0.8, color: '#FFFFFF' },
  { x: 310, y: 1245, r: 3.3, speed: 0.58, phase: 2.7, color: M3.brand.emerald },
  { x: 775, y: 1195, r: 2.5, speed: 0.78, phase: 3.6, color: M3.brand.violet },
  { x: 245, y: 330, r: 2.0, speed: 0.95, phase: 1.9, color: '#FFFFFF' },
];

export const StudioBackground: React.FC<StudioBackgroundProps> = ({
  accentPrimary = M3.brand.blue,
  accentSecondary = M3.brand.cyan,
  intensity = 1,
  lightWash = 0,
}) => {
  const frame = useCurrentFrame();
  const t = frame / 60;

  const orb1X = Math.sin(t * 0.42) * 85;
  const orb1Y = Math.cos(t * 0.34) * 65;
  const orb2X = Math.cos(t * 0.36) * 105;
  const orb2Y = Math.sin(t * 0.4) * 80;
  const orb3X = Math.sin(t * 0.28 + 1.4) * 90;
  const orb3Y = Math.cos(t * 0.3 + 1.1) * 60;

  const sweepX = interpolate(frame % 360, [0, 360], [-480, 1560]);

  return (
    <AbsoluteFill
      style={{
        background: `linear-gradient(168deg, #060913 0%, ${M3.dark.background} 44%, #0D1528 80%, #050811 100%)`,
        overflow: 'hidden',
      }}
    >
      {/* Subtle architectural M3 dot grid */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          backgroundImage:
            'radial-gradient(rgba(143, 163, 249, 0.16) 1px, transparent 1px)',
          backgroundSize: '34px 34px',
          opacity: 0.32,
          maskImage:
            'radial-gradient(ellipse 76% 66% at 50% 48%, rgba(0,0,0,0.95) 0%, transparent 100%)',
          WebkitMaskImage:
            'radial-gradient(ellipse 76% 66% at 50% 48%, rgba(0,0,0,0.95) 0%, transparent 100%)',
        }}
      />

      {/* Dynamic Material You Tonal Studio Orbs */}
      <div
        style={{
          position: 'absolute',
          left: 110 + orb1X,
          top: 70 + orb1Y,
          width: 780,
          height: 780,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${accentPrimary}66 0%, ${accentPrimary}1E 45%, transparent 72%)`,
          filter: 'blur(96px)',
          opacity: 0.72 * intensity,
        }}
      />
      <div
        style={{
          position: 'absolute',
          right: -130 + orb2X,
          top: 430 + orb2Y,
          width: 740,
          height: 740,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${accentSecondary}54 0%, ${accentSecondary}16 45%, transparent 72%)`,
          filter: 'blur(96px)',
          opacity: 0.66 * intensity,
        }}
      />
      <div
        style={{
          position: 'absolute',
          left: 150 + orb3X,
          bottom: -170 + orb3Y,
          width: 820,
          height: 600,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${M3.brand.iris}40 0%, ${M3.brand.emerald}18 52%, transparent 75%)`,
          filter: 'blur(104px)',
          opacity: 0.58 * intensity,
        }}
      />

      {/* Optional Frost Light ambient wash when showing Light Theme */}
      {lightWash > 0.01 && (
        <div
          style={{
            position: 'absolute',
            inset: 0,
            background:
              'radial-gradient(ellipse 80% 70% at 50% 56%, rgba(222, 233, 253, 0.24) 0%, transparent 70%)',
            opacity: lightWash,
          }}
        />
      )}

      {/* Subtle volumetric sweep */}
      <div
        style={{
          position: 'absolute',
          top: -240,
          left: sweepX,
          width: 320,
          height: 1900,
          background:
            'linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.03) 50%, transparent 100%)',
          transform: 'rotate(22deg)',
          pointerEvents: 'none',
        }}
      />

      {/* Floating ambient bokeh specks */}
      {PARTICLES.map((p, idx) => {
        const dy = Math.sin(t * p.speed + p.phase) * 24;
        const dx = Math.cos(t * (p.speed * 0.7) + p.phase) * 14;
        const pulse = 0.3 + 0.55 * (0.5 + 0.5 * Math.sin(t * 1.7 + p.phase));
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
              opacity: pulse * 0.6,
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
            'radial-gradient(ellipse 92% 86% at 50% 46%, transparent 56%, rgba(4, 7, 15, 0.72) 100%)',
          pointerEvents: 'none',
        }}
      />
    </AbsoluteFill>
  );
};
