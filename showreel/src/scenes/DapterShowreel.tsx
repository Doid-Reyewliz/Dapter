import React from 'react';
import {
  AbsoluteFill,
  Easing,
  Img,
  Sequence,
  interpolate,
  spring,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {
  Sparkles,
  ShieldCheck,
  Landmark,
  Cpu,
  Globe,
  Layers,
  QrCode,
  TrendingUp,
  SunMoon,
  Lock,
  Mic,
  FileText,
  Zap,
  Target,
} from 'lucide-react';
import { FONT_FACE_CSS, M3 } from '../theme';
import { StudioBackground } from '../components/StudioBackground';
import { PixelMockup } from '../components/PixelMockup';
import { DapyMascot } from '../components/M3ExpressiveUI';
import {
  EyebrowPill,
  FloatingCalloutBadge,
  KineticHeadline,
} from '../components/KineticText';
import { DashboardScreen } from '../screens/DashboardScreen';
import { TransactionsScreen } from '../screens/TransactionsScreen';
import { AiChatScreen } from '../screens/AiChatScreen';
import { AnalyticsScreen } from '../screens/AnalyticsScreen';
import { BudgetsScreen } from '../screens/BudgetsScreen';

// Smooth scene opacity envelope with entrance & exit cross-dissolve
const useSceneEnvelope = (duration: number, fadeIn = 18, fadeOut = 20) => {
  const frame = useCurrentFrame();
  const inOp =
    fadeIn > 0
      ? interpolate(frame, [0, fadeIn], [0, 1], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
        })
      : 1;
  const outOp =
    fadeOut > 0
      ? interpolate(frame, [duration - fadeOut, duration], [1, 0], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
        })
      : 1;
  return inOp * outOp;
};

/* ============================================================================
 * SCENE 1: KINETIC BRAND INTRO (0 .. 205)
 * ============================================================================ */
const Scene1Intro: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(205, 0, 22);

  const logoSpring = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: { damping: 14, stiffness: 120, mass: 0.88 },
  });

  const dapySpring = spring({
    frame: Math.max(0, frame - 26),
    fps,
    config: { damping: 12, stiffness: 130, mass: 0.75 },
  });

  const ring1Scale = interpolate(frame, [8, 125], [0.65, 1.5], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });
  const ring1Op = interpolate(frame, [8, 42, 130], [0, 0.55, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const ring2Scale = interpolate(frame, [24, 150], [0.55, 1.85], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });
  const ring2Op = interpolate(frame, [24, 60, 150], [0, 0.35, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const exitZoom = interpolate(frame, [170, 205], [1, 1.15], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.in(Easing.cubic),
  });

  const pillsSpring = spring({
    frame: Math.max(0, frame - 58),
    fps,
    config: { damping: 17, stiffness: 125 },
  });

  return (
    <AbsoluteFill
      style={{
        opacity,
        transform: `scale(${exitZoom})`,
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '0 64px',
      }}
    >
      {/* Expanding M3 Expressive Pulse Rings */}
      <div
        style={{
          position: 'absolute',
          width: 400,
          height: 400,
          borderRadius: '50%',
          border: `1.5px solid ${M3.brand.iris}77`,
          boxShadow: `0 0 80px ${M3.brand.blue}44`,
          transform: `scale(${ring1Scale})`,
          opacity: ring1Op,
        }}
      />
      <div
        style={{
          position: 'absolute',
          width: 440,
          height: 440,
          borderRadius: '50%',
          border: `1.5px solid ${M3.brand.cyan}55`,
          transform: `scale(${ring2Scale})`,
          opacity: ring2Op,
        }}
      />

      {/* Eyebrow Pill */}
      <div style={{ marginBottom: 42 }}>
        <EyebrowPill
          text="Android 16 • Material 3 Expressive"
          accentColor={M3.brand.iris}
          delay={4}
          icon={<Sparkles size={16} color={M3.brand.cyan} />}
        />
      </div>

      {/* App Icon Lockup + Dapy Mascot Peek */}
      <div
        style={{
          position: 'relative',
          marginBottom: 40,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        <div
          style={{
            width: 178,
            height: 178,
            borderRadius: 44,
            background: '#FFFFFF',
            boxShadow: `
              0 32px 72px rgba(0, 0, 0, 0.62),
              0 0 72px ${M3.brand.blue}55
            `,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            overflow: 'hidden',
            transform: `scale(${interpolate(logoSpring, [0, 1], [0.42, 1])}) translateY(${interpolate(
              logoSpring,
              [0, 1],
              [38, 0]
            )}px)`,
          }}
        >
          <Img
            src={staticFile('ic_dapter_logo.png')}
            style={{
              width: 192,
              height: 192,
              objectFit: 'cover',
            }}
          />
        </div>

        {/* Dapy Mascot bouncing on top-right corner */}
        <div
          style={{
            position: 'absolute',
            right: -46,
            top: -28,
            transform: `scale(${interpolate(dapySpring, [0, 1], [0.2, 1])}) rotate(${interpolate(
              dapySpring,
              [0, 1],
              [-22, 8]
            )}deg)`,
            opacity: interpolate(dapySpring, [0, 0.5], [0, 1], { extrapolateRight: 'clamp' }),
          }}
        >
          <DapyMascot mood="happy" size={88} floatOffset={Math.sin(frame / 14) * 4} />
        </div>
      </div>

      {/* Kinetic Headline */}
      <KineticHeadline
        lines={[
          { text: 'Dapter 2.0', gradient: true },
          { text: 'Умные финансы' },
          { text: 'на вашем Pixel', gradient: true },
        ]}
        subtitle="Обновлённый дизайн Material 3 Expressive, локальный ИИ Gemma 4 и автозахват банков Казахстана"
        delay={20}
        fontSize={72}
        gradientColors={[M3.brand.cyan, M3.brand.iris]}
      />

      {/* Bottom Mini Tonal Feature Pills */}
      <div
        style={{
          marginTop: 46,
          display: 'flex',
          gap: 12,
          opacity: interpolate(pillsSpring, [0, 0.7], [0, 1], { extrapolateRight: 'clamp' }),
          transform: `translateY(${interpolate(pillsSpring, [0, 1], [24, 0])}px)`,
        }}
      >
        {[
          { icon: ShieldCheck, text: '100% Офлайн', color: M3.brand.emerald },
          { icon: Cpu, text: 'Gemma 4 / Qwen3', color: M3.brand.iris },
          { icon: Globe, text: 'RU • KK • EN', color: M3.brand.cyan },
        ].map((item) => {
          const Icon = item.icon;
          return (
            <div
              key={item.text}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '10px 18px',
                borderRadius: 999,
                background: '#161F33EB',
                boxShadow: `0 10px 26px rgba(0,0,0,0.4), 0 0 0 1px ${item.color}44`,
                color: '#E2E8F0',
                fontFamily: M3.font.display,
                fontSize: 16,
                fontWeight: 700,
              }}
            >
              <Icon size={16} color={item.color} />
              <span>{item.text}</span>
            </div>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 2: HERO DASHBOARD + LIVE BANK NOTIFICATION CAPTURE (182 .. 525)
 * ============================================================================ */
const Scene2Dashboard: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(343, 18, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 92, mass: 0.98 },
  });

  const balanceProg = interpolate(frame, [10, 68], [0.22, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });

  // Live Kaspi Bank notification arrives at frame 82 and settles out at frame 178
  const notifIn = spring({
    frame: Math.max(0, frame - 82),
    fps,
    config: { damping: 15, stiffness: 135, mass: 0.78 },
  });
  const notifOut = interpolate(frame, [168, 192], [1, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.in(Easing.cubic),
  });
  const notifProg = frame >= 82 ? notifIn * notifOut : 0;

  // Balance & expense react smoothly right as the bank push lands
  const notifDelta = interpolate(frame, [96, 128], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });

  // Virtual scroll to reveal Inbox Zero & Cashflow Forecast
  const scrollY = interpolate(frame, [175, 295], [0, 295], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const rotateX = interpolate(phoneEnter, [0, 1], [20, 3.5]) - Math.sin(frame / 54) * 1.4;
  const rotateY =
    interpolate(phoneEnter, [0, 1], [-24, -6]) +
    interpolate(frame, [50, 320], [0, 13], {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    });
  const translateY = interpolate(phoneEnter, [0, 1], [260, 0]) + Math.sin(frame / 42) * 5;
  const glint = interpolate(frame, [16, 135], [-0.35, 1.35], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      {/* Top Kinetic Copy */}
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill text="Обновлённый обзор v2.0.1" accentColor={M3.brand.cyan} delay={2} />
        <KineticHeadline
          lines={[
            { text: 'Единый баланс' },
            { text: 'и автозахват банков', gradient: true },
          ]}
          delay={8}
          fontSize={56}
          gradientColors={[M3.brand.cyan, M3.brand.iris]}
        />
      </div>

      {/* Hero Google Pixel 10 Pro */}
      <div
        style={{
          position: 'absolute',
          top: 298,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <PixelMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={M3.brand.blue}
          glintProgress={glint}
          notification={
            notifProg > 0.01
              ? {
                  bank: 'kaspi',
                  title: 'Kaspi Gold • Coffee Boom',
                  subtitle: 'Покупка • Категория: Кафе',
                  amount: '-4 850 ₸',
                  badgeText: 'Автозахват',
                  progress: notifProg,
                }
              : undefined
          }
        >
          <DashboardScreen
            isDark={true}
            scrollY={scrollY}
            balanceProgress={balanceProg}
            notificationDelta={notifDelta}
            activeNavTab={0}
          />
        </PixelMockup>
      </div>

      {/* Floating Feature Callouts */}
      <FloatingCalloutBadge
        title="Автозахват Push и PDF"
        subtitle="Kaspi • Halyk • Freedom • Forte"
        icon={<Landmark size={20} />}
        accentColor={M3.brand.cyan}
        delay={38}
        floatPhase={0.4}
        style={{ left: 32, top: 650 }}
      />
      <FloatingCalloutBadge
        title="Прогноз запаса хода"
        subtitle="Расчёт темпа трат в реальном времени"
        icon={<TrendingUp size={20} />}
        accentColor={M3.brand.emerald}
        delay={180}
        floatPhase={2.2}
        style={{ right: 28, bottom: 138 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 3: CLEAN TRANSACTIONS & SMART GROUPING (505 .. 815)
 * ============================================================================ */
const Scene3Transactions: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(310, 18, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 95, mass: 0.95 },
  });

  // Nav pill smoothly glides from tab 0 -> tab 1 as scene begins
  const navProg = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: { damping: 16, stiffness: 120 },
  });

  const newTxProg = spring({
    frame: Math.max(0, frame - 24),
    fps,
    config: { damping: 15, stiffness: 125 },
  });

  // Touch ripple taps the Magnum group card at frame 98
  const tapGroup = interpolate(frame, [94, 126], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  // Magnum 1+2 group expands cleanly on tap
  const expandProg = spring({
    frame: Math.max(0, frame - 106),
    fps,
    config: { damping: 15, stiffness: 115, mass: 0.9 },
  });

  const rotateY =
    interpolate(phoneEnter, [0, 1], [22, 7]) -
    interpolate(frame, [30, 290], [0, 14], {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    });
  const rotateX = interpolate(phoneEnter, [0, 1], [14, 3]);
  const translateY = interpolate(phoneEnter, [0, 1], [200, 0]) + Math.cos(frame / 44) * 5;
  const glint = interpolate(frame, [65, 195], [-0.35, 1.35], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text="Операции • Segmented List"
          accentColor={M3.brand.emerald}
          delay={2}
          icon={<Layers size={15} color={M3.brand.emerald} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Чистые карточки' },
            { text: 'и умная группировка', gradient: true },
          ]}
          delay={8}
          fontSize={56}
          gradientColors={[M3.brand.emerald, M3.brand.cyan]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 298,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <PixelMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={M3.brand.emerald}
          glintProgress={glint}
          touchPoint={
            tapGroup > 0.01 && tapGroup < 0.99
              ? { x: 255, y: 386, progress: tapGroup, color: M3.brand.emerald }
              : undefined
          }
        >
          <TransactionsScreen
            isDark={true}
            newTxProgress={newTxProg}
            groupExpandProgress={expandProg}
            selectedBankIndex={0}
            activeNavTab={navProg}
          />
        </PixelMockup>
      </div>

      <FloatingCalloutBadge
        title="Кэшбэк и сплит чека"
        subtitle="Точная математика BigDecimal"
        icon={<Layers size={20} />}
        accentColor={M3.brand.iris}
        delay={112}
        floatPhase={1.1}
        style={{ left: 30, top: 615 }}
      />
      <FloatingCalloutBadge
        title="Сканер ОФД QR и PDF"
        subtitle="Выписки и чеки без интернета"
        icon={<QrCode size={20} />}
        accentColor={M3.brand.emerald}
        delay={42}
        floatPhase={2.8}
        style={{ right: 28, bottom: 142 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 4: GEMMA 4 ON-DEVICE MULTIMODAL AI + DAPY MASCOT (795 .. 1215)
 * ============================================================================ */
const Scene4AiAssistant: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(420, 18, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 95, mass: 0.96 },
  });

  const promptProg = spring({
    frame: Math.max(0, frame - 18),
    fps,
    config: { damping: 16, stiffness: 130 },
  });

  const thinkingIn = interpolate(frame, [40, 56], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  // Streaming prose from frame 88 to 198
  const streamProg = interpolate(frame, [88, 198], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.quad),
  });

  // Grounded fact card appears right as stream finishes
  const factProg = spring({
    frame: Math.max(0, frame - 188),
    fps,
    config: { damping: 15, stiffness: 120 },
  });

  // Gemini Intelligence energy perimeter glow: active during thinking & streaming, fades out smoothly when settled!
  const glowUp = interpolate(frame, [38, 62], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const glowDown = interpolate(frame, [196, 232], [1, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const aiEdgeGlow = glowUp * glowDown;

  // Local AI Model Catalog Bottom Sheet slides up at frame 270
  const sheetProg = spring({
    frame: Math.max(0, frame - 268),
    fps,
    config: { damping: 17, stiffness: 112, mass: 0.95 },
  });

  const rotateX = interpolate(phoneEnter, [0, 1], [16, 2.5]);
  const rotateY =
    interpolate(phoneEnter, [0, 1], [-18, -3]) +
    interpolate(frame, [40, 380], [0, 7], {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    });
  const translateY = interpolate(phoneEnter, [0, 1], [220, 0]) + Math.sin(frame / 46) * 4.5;

  return (
    <AbsoluteFill style={{ opacity }}>
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text="Gemma 4 • Локальный ИИ без облака"
          accentColor={M3.gemini.blue}
          delay={2}
          icon={<Sparkles size={15} color={M3.gemini.cyan} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Мультимодальный ИИ' },
            { text: 'прямо на устройстве', gradient: true },
          ]}
          delay={8}
          fontSize={54}
          gradientColors={[M3.gemini.cyan, M3.gemini.violet]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 298,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <PixelMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={M3.gemini.indigo}
          aiEdgeGlow={aiEdgeGlow}
          aiGlowPhase={(frame * 3.8) % 360}
        >
          <AiChatScreen
            isDark={true}
            userPromptProgress={promptProg}
            thinkingProgress={thinkingIn}
            streamProgress={streamProg}
            factCardProgress={factProg}
            modelSheetProgress={sheetProg}
            frame={frame}
          />
        </PixelMockup>
      </div>

      <FloatingCalloutBadge
        title="Vision + Audio офлайн"
        subtitle="Фото чеков и голосовой ввод"
        icon={<Mic size={20} />}
        accentColor={M3.gemini.cyan}
        delay={42}
        floatPhase={0.6}
        style={{ left: 28, top: 560 }}
      />
      <FloatingCalloutBadge
        title="Speculative Decoding"
        subtitle="+72% скорости на Pixel 10 Pro"
        icon={<Zap size={20} />}
        accentColor={M3.gemini.violet}
        delay={175}
        floatPhase={2.4}
        style={{ right: 26, bottom: 146 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 5: DEEP ANALYTICS + TRAJECTORY + 26-WEEK HEATMAP (1195 .. 1495)
 * ============================================================================ */
const Scene5Analytics: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(300, 18, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 95, mass: 0.95 },
  });

  const chartDraw = interpolate(frame, [26, 132], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });

  const scrollY = interpolate(frame, [135, 245], [0, 225], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const heatmapProg = interpolate(frame, [155, 255], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const rotateX = interpolate(phoneEnter, [0, 1], [16, 3]);
  const rotateY =
    interpolate(phoneEnter, [0, 1], [20, 6]) -
    interpolate(frame, [35, 280], [0, 13], {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    });
  const translateY = interpolate(phoneEnter, [0, 1], [210, 0]) + Math.sin(frame / 44) * 5;
  const glint = interpolate(frame, [40, 170], [-0.35, 1.35], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text="Аналитика и Monthly Recap"
          accentColor={M3.brand.iris}
          delay={2}
          icon={<TrendingUp size={15} color={M3.brand.iris} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Привычки трат' },
            { text: 'и карта кэшфлоу', gradient: true },
          ]}
          delay={8}
          fontSize={56}
          gradientColors={[M3.brand.iris, M3.brand.cyan]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 298,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <PixelMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={M3.brand.iris}
          glintProgress={glint}
        >
          <AnalyticsScreen
            isDark={true}
            chartDrawProgress={chartDraw}
            scrollY={scrollY}
            heatmapProgress={heatmapProg}
            activeNavTab={2}
          />
        </PixelMockup>
      </div>

      <FloatingCalloutBadge
        title="Итоги месяца"
        subtitle="Экспорт сторис в PNG и PDF"
        icon={<FileText size={20} />}
        accentColor={M3.brand.iris}
        delay={34}
        floatPhase={0.9}
        style={{ left: 30, top: 530 }}
      />
      <FloatingCalloutBadge
        title="26-недельный ритм"
        subtitle="Тепловая карта и пики трат"
        icon={<TrendingUp size={20} />}
        accentColor={M3.brand.emerald}
        delay={150}
        floatPhase={2.5}
        style={{ right: 28, bottom: 138 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 6: BUDGETS, GOALS & LIGHT/DARK THEME MORPH (1475 .. 1780)
 * ============================================================================ */
const Scene6BudgetsThemeMorph: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(305, 18, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 95, mass: 0.95 },
  });

  const barsProg = interpolate(frame, [16, 86], [0.15, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });

  // Diagonal Light <-> Dark Theme Curtain Wipe across Pixel OLED display!
  const themeWipe = interpolate(frame, [96, 174], [0, 100], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const isMostlyLight = themeWipe > 52;
  const rotateX = interpolate(phoneEnter, [0, 1], [15, 3]);
  const rotateY =
    interpolate(phoneEnter, [0, 1], [-18, -4]) +
    interpolate(frame, [60, 285], [0, 11], {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    });
  const translateY = interpolate(phoneEnter, [0, 1], [200, 0]) + Math.cos(frame / 44) * 5;

  // Diagonal clip polygon sweeping smoothly from top-left to bottom-right
  // Pixel screen aspect is 412 x 892 -> 18% horizontal tilt over 892px height = atan2(74.16, 892) = 4.75deg
  const edgeTop = interpolate(themeWipe, [0, 100], [-6, 124]);
  const edgeBottom = edgeTop - 18;
  const beamCenterPct = edgeTop - 9;

  return (
    <AbsoluteFill style={{ opacity }}>
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text={isMostlyLight ? 'Frost Light • Material You' : 'Obsidian Dark • Бюджет и Цели'}
          accentColor={isMostlyLight ? M3.brand.cyan : M3.brand.amber}
          delay={2}
          icon={<SunMoon size={15} color={M3.brand.cyan} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Цели, лимиты' },
            { text: 'и адаптивные темы', gradient: true },
          ]}
          delay={8}
          fontSize={56}
          gradientColors={[M3.brand.cyan, M3.brand.emerald]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 298,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <PixelMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={isMostlyLight ? M3.brand.cyan : M3.brand.blue}
          isLightStatusBar={isMostlyLight}
          frameColor={isMostlyLight ? 'porcelain' : 'obsidian'}
        >
          {/* Base Obsidian Dark Layer */}
          <div style={{ position: 'absolute', inset: 0 }}>
            <BudgetsScreen isDark={true} progressAnim={barsProg} activeNavTab={3} />
          </div>

          {/* Animated Diagonal Frost Light Layer */}
          {themeWipe > 0.2 && (
            <div
              style={{
                position: 'absolute',
                inset: 0,
                clipPath: `polygon(0% 0%, ${edgeTop}% 0%, ${edgeBottom}% 100%, 0% 100%)`,
              }}
            >
              <BudgetsScreen isDark={false} progressAnim={barsProg} activeNavTab={3} />
            </div>
          )}

          {/* Crisp Luminous Divider Beam aligned to exact diagonal seam */}
          {themeWipe > 2 && themeWipe < 96 && (
            <div
              style={{
                position: 'absolute',
                top: -40,
                bottom: -40,
                left: `calc(${beamCenterPct}% - 2px)`,
                width: 4,
                background: `linear-gradient(180deg, ${M3.brand.cyan}, #FFFFFF, ${M3.brand.iris})`,
                boxShadow: `0 0 24px ${M3.brand.cyan}`,
                transform: 'rotate(4.75deg)',
                transformOrigin: 'center center',
                zIndex: 45,
                pointerEvents: 'none',
              }}
            />
          )}
        </PixelMockup>
      </div>

      <FloatingCalloutBadge
        title="Контроль темпа"
        subtitle="Лимиты и цели-копилки"
        icon={<Target size={20} />}
        accentColor={M3.brand.amber}
        delay={32}
        floatPhase={0.5}
        style={{ left: 24, top: 615 }}
      />
      <FloatingCalloutBadge
        title="Dark & Light Theme"
        subtitle="Динамические цвета Android 16"
        icon={<SunMoon size={20} />}
        accentColor={M3.brand.cyan}
        delay={116}
        floatPhase={2.2}
        style={{ right: 26, bottom: 138 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 7: DUAL-PIXEL SHOWCASE & BRAND FINALE (1755 .. 1980)
 * ============================================================================ */
const Scene7Finale: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(225, 22, 0);

  const phonesEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 86, mass: 1.0 },
  });

  const lockupEnter = spring({
    frame: Math.max(0, frame - 24),
    fps,
    config: { damping: 15, stiffness: 112 },
  });

  const badgeEnter = spring({
    frame: Math.max(0, frame - 52),
    fps,
    config: { damping: 17, stiffness: 120 },
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      {/* Dual Fanned Google Pixel 10 Pro Hardware Showcase (Top Stage) */}
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 0,
          right: 0,
          height: 670,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        {/* Left Obsidian Pixel — Dashboard Dark */}
        <div
          style={{
            position: 'absolute',
            transform: `translateX(${interpolate(phonesEnter, [0, 1], [-240, -148])}px) translateY(${interpolate(
              phonesEnter,
              [0, 1],
              [120, 18]
            )}px)`,
          }}
        >
          <PixelMockup
            scale={0.68}
            rotateY={18}
            rotateZ={-7}
            rotateX={4}
            accentGlow={M3.brand.blue}
            frameColor="obsidian"
          >
            <DashboardScreen isDark={true} balanceProgress={1} activeNavTab={0} />
          </PixelMockup>
        </div>

        {/* Center-Right Porcelain Pixel — Budgets Light */}
        <div
          style={{
            position: 'absolute',
            transform: `translateX(${interpolate(phonesEnter, [0, 1], [240, 148])}px) translateY(${interpolate(
              phonesEnter,
              [0, 1],
              [120, -6]
            )}px)`,
          }}
        >
          <PixelMockup
            scale={0.68}
            rotateY={-18}
            rotateZ={7}
            rotateX={4}
            accentGlow={M3.brand.cyan}
            isLightStatusBar={true}
            frameColor="porcelain"
          >
            <BudgetsScreen isDark={false} progressAnim={1} activeNavTab={3} />
          </PixelMockup>
        </div>
      </div>

      {/* Bottom Cinematic Brand Lockup */}
      <div
        style={{
          position: 'absolute',
          left: 56,
          right: 56,
          bottom: 74,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 18,
          zIndex: 25,
          transform: `translateY(${interpolate(lockupEnter, [0, 1], [36, 0])}px)`,
          opacity: interpolate(lockupEnter, [0, 0.7], [0, 1], { extrapolateRight: 'clamp' }),
        }}
      >
        {/* Logo + Dapy Pair */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
          <div
            style={{
              width: 84,
              height: 84,
              borderRadius: 22,
              background: '#FFFFFF',
              boxShadow: `0 18px 40px rgba(0,0,0,0.55), 0 0 40px ${M3.brand.blue}55`,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              overflow: 'hidden',
            }}
          >
            <Img
              src={staticFile('ic_dapter_logo.png')}
              style={{ width: 92, height: 92, objectFit: 'cover' }}
            />
          </div>
          <DapyMascot mood="happy" size={82} floatOffset={Math.sin(frame / 14) * 3.5} />
        </div>

        <KineticHeadline
          lines={[
            { text: 'Dapter 2.0', gradient: true },
            { text: 'Финансы под контролем' },
          ]}
          subtitle="Локальный ИИ Gemma 4 • Автозахват банков РК • Material 3 Expressive"
          delay={24}
          fontSize={54}
          gradientColors={[M3.brand.cyan, M3.brand.iris]}
        />

        {/* Security & Tech Pill Strip */}
        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            justifyContent: 'center',
            gap: 10,
            marginTop: 6,
            opacity: interpolate(badgeEnter, [0, 0.75], [0, 1], { extrapolateRight: 'clamp' }),
            transform: `translateY(${interpolate(badgeEnter, [0, 1], [18, 0])}px)`,
          }}
        >
          {[
            { icon: Lock, text: 'AES-256-GCM', color: M3.brand.emerald },
            { icon: Cpu, text: 'Gemma 4 Offline', color: M3.brand.iris },
            { icon: ShieldCheck, text: 'Без облака и телеметрии', color: M3.brand.cyan },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.text}
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 8,
                  padding: '10px 18px',
                  borderRadius: 999,
                  backgroundColor: '#161F33F2',
                  boxShadow: `0 12px 28px rgba(0,0,0,0.45), 0 0 0 1px ${item.color}48`,
                  color: '#F1F5F9',
                  fontFamily: M3.font.display,
                  fontSize: 15.5,
                  fontWeight: 700,
                }}
              >
                <Icon size={16} color={item.color} />
                <span>{item.text}</span>
              </div>
            );
          })}
        </div>
      </div>
    </AbsoluteFill>
  );
};

/* ============================================================================
 * ROOT MASTER COMPOSITION (1080 × 1350, 60 fps, 1980 frames = 33.0 sec)
 * ============================================================================ */
export const DapterShowreel: React.FC = () => {
  const frame = useCurrentFrame();

  // Dynamic studio palette shifts smoothly with each act
  const isAiAct = frame >= 795 && frame < 1210;
  const isTxAct = frame >= 505 && frame < 810;
  const isThemeLightPhase = frame >= 1575 && frame < 1780;

  const accentPrimary = isAiAct
    ? M3.gemini.indigo
    : isTxAct
      ? M3.brand.emerald
      : M3.brand.blue;

  const accentSecondary = isAiAct
    ? M3.gemini.violet
    : isThemeLightPhase
      ? M3.brand.cyan
      : M3.brand.iris;

  const lightWash = interpolate(frame, [1565, 1650, 1765, 1795], [0, 0.85, 0.85, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ backgroundColor: '#060913', fontFamily: M3.font.body }}>
      <style>{FONT_FACE_CSS}</style>

      {/* Persistent Animated Studio Canvas */}
      <StudioBackground
        accentPrimary={accentPrimary}
        accentSecondary={accentSecondary}
        intensity={1}
        lightWash={lightWash}
      />

      {/* Act 1: Kinetic Brand Intro */}
      <Sequence from={0} durationInFrames={205}>
        <Scene1Intro />
      </Sequence>

      {/* Act 2: Hero Dashboard + Live Kaspi Bank Push Auto-Capture */}
      <Sequence from={182} durationInFrames={343}>
        <Scene2Dashboard />
      </Sequence>

      {/* Act 3: Clean v2.0.1 Transactions & Expandable Group Card */}
      <Sequence from={505} durationInFrames={310}>
        <Scene3Transactions />
      </Sequence>

      {/* Act 4: Gemma 4 On-Device Multimodal AI + Dapy Mascot + Model Sheet */}
      <Sequence from={795} durationInFrames={420}>
        <Scene4AiAssistant />
      </Sequence>

      {/* Act 5: Deep Analytics + Spending Trajectory + 26-Week Heatmap */}
      <Sequence from={1195} durationInFrames={300}>
        <Scene5Analytics />
      </Sequence>

      {/* Act 6: Budgets, Goals & Obsidian Dark <-> Frost Light Theme Morph */}
      <Sequence from={1475} durationInFrames={305}>
        <Scene6BudgetsThemeMorph />
      </Sequence>

      {/* Act 7: Dual-Pixel Finale & Brand Outro */}
      <Sequence from={1755} durationInFrames={225}>
        <Scene7Finale />
      </Sequence>
    </AbsoluteFill>
  );
};
