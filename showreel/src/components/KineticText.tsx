import React from 'react';
import { interpolate, spring, useCurrentFrame, useVideoConfig } from 'remotion';
import { M3 } from '../theme';

interface EyebrowPillProps {
  text: string;
  accentColor?: string;
  delay?: number;
  icon?: React.ReactNode;
}

export const EyebrowPill: React.FC<EyebrowPillProps> = ({
  text,
  accentColor = M3.brand.iris,
  delay = 0,
  icon,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const prog = spring({
    frame: Math.max(0, frame - delay),
    fps,
    config: { damping: 16, stiffness: 155, mass: 0.7 },
  });

  const translateY = interpolate(prog, [0, 1], [18, 0]);
  const opacity = interpolate(prog, [0, 0.65], [0, 1], { extrapolateRight: 'clamp' });

  return (
    <div
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 9,
        padding: '9px 20px',
        borderRadius: 999,
        background: '#161F33EB',
        boxShadow: `0 10px 28px rgba(0,0,0,0.42), 0 0 0 1px ${accentColor}44`,
        transform: `translateY(${translateY}px) scale(${0.92 + prog * 0.08})`,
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
          fontFamily: M3.font.display,
          fontSize: 15.5,
          fontWeight: 700,
          letterSpacing: '0.07em',
          textTransform: 'uppercase',
          color: M3.dark.onPrimaryContainer,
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
  fontSize = 56,
  gradientColors = [M3.brand.cyan, M3.brand.iris],
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const subProg = spring({
    frame: Math.max(0, frame - delay - lines.length * 6 - 3),
    fps,
    config: { damping: 18, stiffness: 135 },
  });

  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        alignItems: align === 'center' ? 'center' : 'flex-start',
        textAlign: align,
        gap: 4,
      }}
    >
      {lines.map((line, i) => {
        const lineProg = spring({
          frame: Math.max(0, frame - delay - i * 6),
          fps,
          config: { damping: 16, stiffness: 140, mass: 0.78 },
        });
        const y = interpolate(lineProg, [0, 1], [68, 0]);
        const op = interpolate(lineProg, [0, 0.45], [0, 1], { extrapolateRight: 'clamp' });

        return (
          <div key={i} style={{ overflow: 'hidden', paddingBottom: 4 }}>
            <div
              style={{
                fontFamily: M3.font.display,
                fontSize,
                fontWeight: 800,
                lineHeight: 1.07,
                letterSpacing: '-0.032em',
                transform: `translateY(${y}px)`,
                opacity: op,
                ...(line.gradient
                  ? {
                      background: `linear-gradient(100deg, #FFFFFF 0%, ${gradientColors[0]} 48%, ${gradientColors[1]} 100%)`,
                      WebkitBackgroundClip: 'text',
                      WebkitTextFillColor: 'transparent',
                    }
                  : {
                      color: '#F8FAFC',
                      textShadow: '0 8px 30px rgba(0,0,0,0.45)',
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
            fontFamily: M3.font.body,
            fontSize: 21.5,
            fontWeight: 500,
            lineHeight: 1.38,
            color: M3.dark.onSurfaceVariant,
            maxWidth: 840,
            transform: `translateY(${interpolate(subProg, [0, 1], [18, 0])}px)`,
            opacity: interpolate(subProg, [0, 0.75], [0, 1], { extrapolateRight: 'clamp' }),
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
    config: { damping: 14, stiffness: 125, mass: 0.72 },
  });

  const hoverY = Math.sin((frame / 60) * 2.1 + floatPhase) * 5.5;
  const scale = interpolate(enter, [0, 1], [0.76, 1]);
  const opacity = interpolate(enter, [0, 0.6], [0, 1], { extrapolateRight: 'clamp' });

  return (
    <div
      style={{
        position: 'absolute',
        display: 'flex',
        alignItems: 'center',
        gap: 12,
        padding: '13px 18px',
        borderRadius: 24,
        background: '#161F33F2',
        boxShadow: `0 20px 44px rgba(0, 0, 0, 0.54), 0 0 0 1px ${accentColor}4A`,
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
          borderRadius: '50%',
          background: `${accentColor}26`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: accentColor,
          flexShrink: 0,
        }}
      >
        {icon}
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 1.5 }}>
        <div
          style={{
            fontFamily: M3.font.display,
            fontSize: 16,
            fontWeight: 700,
            color: '#F1F5F9',
            whiteSpace: 'nowrap',
          }}
        >
          {title}
        </div>
        {subtitle && (
          <div
            style={{
              fontFamily: M3.font.body,
              fontSize: 13,
              fontWeight: 500,
              color: M3.dark.onSurfaceVariant,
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
