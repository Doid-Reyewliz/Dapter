import React from 'react';
import { interpolate, spring, useCurrentFrame, useVideoConfig } from 'remotion';
import { LG } from '../theme';

interface EyebrowPillProps {
  text: string;
  accentColor?: string;
  delay?: number;
  icon?: React.ReactNode;
}

export const EyebrowPill: React.FC<EyebrowPillProps> = ({
  text,
  accentColor = LG.dark.cyan,
  delay = 0,
  icon,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const prog = spring({
    frame: Math.max(0, frame - delay),
    fps,
    config: { damping: 16, stiffness: 150, mass: 0.7 },
  });

  const translateY = interpolate(prog, [0, 1], [18, 0]);
  const opacity = interpolate(prog, [0, 0.7], [0, 1], { extrapolateRight: 'clamp' });

  return (
    <div
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 9,
        padding: '9px 20px',
        borderRadius: 999,
        background: 'rgba(15, 23, 42, 0.62)',
        backdropFilter: 'blur(18px)',
        border: `1px solid ${accentColor}55`,
        boxShadow: `0 8px 28px rgba(0,0,0,0.35), inset 0 1px 0 rgba(255,255,255,0.22), 0 0 24px ${accentColor}26`,
        transform: `translateY(${translateY}px) scale(${0.94 + prog * 0.06})`,
        opacity,
      }}
    >
      {icon ?? (
        <span
          style={{
            width: 8,
            height: 8,
            borderRadius: '50%',
            backgroundColor: accentColor,
            boxShadow: `0 0 10px ${accentColor}`,
          }}
        />
      )}
      <span
        style={{
          fontFamily: LG.font.display,
          fontSize: 16,
          fontWeight: 700,
          letterSpacing: '0.09em',
          textTransform: 'uppercase',
          color: '#E2E8F0',
        }}
      >
        {text}
      </span>
    </div>
  );
};

interface KineticHeadlineProps {
  lines: Array<{ text: string; gradient?: boolean }>;
  subtitle?: string;
  align?: 'center' | 'left';
  delay?: number;
  fontSize?: number;
  gradientColors?: [string, string];
}

export const KineticHeadline: React.FC<KineticHeadlineProps> = ({
  lines,
  subtitle,
  align = 'center',
  delay = 4,
  fontSize = 58,
  gradientColors = [LG.dark.cyan, LG.dark.indigo],
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const subProg = spring({
    frame: Math.max(0, frame - delay - lines.length * 6 - 4),
    fps,
    config: { damping: 18, stiffness: 130 },
  });

  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        alignItems: align === 'center' ? 'center' : 'flex-start',
        textAlign: align,
        gap: 6,
      }}
    >
      {lines.map((line, i) => {
        const lineProg = spring({
          frame: Math.max(0, frame - delay - i * 6),
          fps,
          config: { damping: 17, stiffness: 135, mass: 0.8 },
        });
        const y = interpolate(lineProg, [0, 1], [62, 0]);
        const op = interpolate(lineProg, [0, 0.5], [0, 1], { extrapolateRight: 'clamp' });

        return (
          <div key={i} style={{ overflow: 'hidden', paddingBottom: 4 }}>
            <div
              style={{
                fontFamily: LG.font.display,
                fontSize,
                fontWeight: 800,
                lineHeight: 1.07,
                letterSpacing: '-0.03em',
                transform: `translateY(${y}px)`,
                opacity: op,
                ...(line.gradient
                  ? {
                      background: `linear-gradient(105deg, #FFFFFF 0%, ${gradientColors[0]} 45%, ${gradientColors[1]} 100%)`,
                      WebkitBackgroundClip: 'text',
                      WebkitTextFillColor: 'transparent',
                    }
                  : {
                      color: '#FFFFFF',
                      textShadow: '0 8px 32px rgba(0,0,0,0.45)',
                    }),
              }}
            >
              {line.text}
            </div>
          </div>
        );
      })}

      {subtitle && (
        <div
          style={{
            marginTop: 8,
            fontFamily: LG.font.body,
            fontSize: 22,
            fontWeight: 500,
            lineHeight: 1.38,
            color: '#94A3B8',
            maxWidth: 820,
            transform: `translateY(${interpolate(subProg, [0, 1], [20, 0])}px)`,
            opacity: interpolate(subProg, [0, 0.8], [0, 1], { extrapolateRight: 'clamp' }),
          }}
        >
          {subtitle}
        </div>
      )}
    </div>
  );
};

interface FloatingCalloutBadgeProps {
  title: string;
  subtitle?: string;
  icon: React.ReactNode;
  accentColor: string;
  delay?: number;
  style?: React.CSSProperties;
  floatPhase?: number;
}

export const FloatingCalloutBadge: React.FC<FloatingCalloutBadgeProps> = ({
  title,
  subtitle,
  icon,
  accentColor,
  delay = 18,
  style,
  floatPhase = 0,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame: Math.max(0, frame - delay),
    fps,
    config: { damping: 14, stiffness: 120, mass: 0.75 },
  });

  const hoverY = Math.sin((frame / 60) * 2.1 + floatPhase) * 6;
  const scale = interpolate(enter, [0, 1], [0.78, 1]);
  const opacity = interpolate(enter, [0, 0.65], [0, 1], { extrapolateRight: 'clamp' });

  return (
    <div
      style={{
        position: 'absolute',
        display: 'flex',
        alignItems: 'center',
        gap: 12,
        padding: '13px 18px',
        borderRadius: 22,
        background: 'rgba(15, 23, 42, 0.76)',
        backdropFilter: 'blur(24px)',
        border: `1px solid ${accentColor}55`,
        boxShadow: `0 18px 40px rgba(0, 0, 0, 0.5), 0 0 28px ${accentColor}26, inset 0 1px 0 rgba(255,255,255,0.28)`,
        transform: `translateY(${hoverY + interpolate(enter, [0, 1], [24, 0])}px) scale(${scale})`,
        opacity,
        zIndex: 30,
        ...style,
      }}
    >
      <div
        style={{
          width: 40,
          height: 40,
          borderRadius: 14,
          background: `${accentColor}26`,
          border: `1px solid ${accentColor}55`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: accentColor,
          flexShrink: 0,
        }}
      >
        {icon}
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
        <div
          style={{
            fontFamily: LG.font.display,
            fontSize: 16,
            fontWeight: 700,
            color: '#FFFFFF',
            whiteSpace: 'nowrap',
          }}
        >
          {title}
        </div>
        {subtitle && (
          <div
            style={{
              fontFamily: LG.font.body,
              fontSize: 13,
              fontWeight: 500,
              color: '#94A3B8',
              whiteSpace: 'nowrap',
            }}
          >
            {subtitle}
          </div>
        )}
      </div>
    </div>
  );
};
