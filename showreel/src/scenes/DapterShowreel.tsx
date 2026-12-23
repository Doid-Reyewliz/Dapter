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
  QrCode,
  Landmark,
  Zap,
  Droplets,
  SunMoon,
  Globe,
  Lock,
  TrendingUp,
  Layers,
  Wallet,
} from 'lucide-react';
import { LG } from '../theme';
import { StudioBackground } from '../components/StudioBackground';
import { IPhoneMockup } from '../components/IPhoneMockup';
import {
  EyebrowPill,
  FloatingCalloutBadge,
  KineticHeadline,
} from '../components/KineticText';
import { DashboardScreen } from '../screens/DashboardScreen';
import { RapidAddScreen } from '../screens/RapidAddScreen';
import { InboxZeroScreen } from '../screens/InboxZeroScreen';
import { AnalyticsScreen } from '../screens/AnalyticsScreen';
import { BudgetsGoalsScreen } from '../screens/BudgetsGoalsScreen';

// Helper for smooth scene fade-in / fade-out envelopes
const useSceneEnvelope = (duration: number, fadeIn = 18, fadeOut = 20) => {
  const frame = useCurrentFrame();
  const inOp =
    fadeIn > 0
      ? interpolate(frame, [0, fadeIn], [0, 1], { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' })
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
 * SCENE 1: KINETIC BRAND INTRO (0 .. 210)
 * ============================================================================ */
const Scene1Intro: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(210, 0, 22);

  const logoSpring = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: { damping: 14, stiffness: 115, mass: 0.9 },
  });

  const ringExpand = interpolate(frame, [10, 120], [0.7, 1.35], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });
  const ringOpacity = interpolate(frame, [10, 45, 130], [0, 0.55, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const exitZoom = interpolate(frame, [175, 210], [1, 1.16], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.in(Easing.cubic),
  });

  const badgesSpring = spring({
    frame: Math.max(0, frame - 66),
    fps,
    config: { damping: 18, stiffness: 120 },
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
      {/* Expanding Refractive Halo Rings */}
      <div
        style={{
          position: 'absolute',
          width: 420,
          height: 420,
          borderRadius: '50%',
          border: `1.5px solid ${LG.dark.cyan}66`,
          boxShadow: `0 0 80px ${LG.dark.indigo}44`,
          transform: `scale(${ringExpand})`,
          opacity: ringOpacity,
        }}
      />

      {/* Eyebrow Pill */}
      <div style={{ marginBottom: 42 }}>
        <EyebrowPill
          text="Новый дизайн • Liquid Glass"
          accentColor={LG.dark.cyan}
          delay={4}
          icon={<Sparkles size={16} color={LG.dark.cyan} />}
        />
      </div>

      {/* Liquid Glass App Icon Tile */}
      <div
        style={{
          position: 'relative',
          width: 174,
          height: 174,
          borderRadius: 42,
          padding: 20,
          background:
            'linear-gradient(145deg, rgba(255,255,255,0.22) 0%, rgba(99,102,241,0.28) 45%, rgba(6,182,212,0.24) 100%)',
          backdropFilter: 'blur(26px)',
          border: '1.5px solid rgba(255,255,255,0.42)',
          boxShadow: `
            0 30px 70px rgba(0, 0, 0, 0.6),
            0 0 65px ${LG.dark.indigo}66,
            inset 0 2px 1px rgba(255,255,255,0.55)
          `,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          transform: `scale(${interpolate(logoSpring, [0, 1], [0.45, 1])}) translateY(${interpolate(
            logoSpring,
            [0, 1],
            [40, 0]
          )}px)`,
          marginBottom: 40,
        }}
      >
        <Img
          src={staticFile('ic_dapter_logo.png')}
          style={{
            width: 126,
            height: 126,
            objectFit: 'contain',
            filter: 'drop-shadow(0 12px 24px rgba(0,0,0,0.45))',
          }}
        />
      </div>

      {/* Hero Wordmark & Subtitle */}
      <KineticHeadline
        lines={[
          { text: 'Dapter', gradient: true },
          { text: 'Финансы в стиле' },
          { text: 'Liquid Glass', gradient: true },
        ]}
        subtitle="Умный учёт, аналитика утечек и контроль бюджета на iPhone"
        delay={24}
        fontSize={72}
        gradientColors={[LG.dark.cyan, LG.dark.indigo]}
      />

      {/* Bottom Mini Feature Pills */}
      <div
        style={{
          marginTop: 48,
          display: 'flex',
          gap: 14,
          opacity: interpolate(badgesSpring, [0, 0.7], [0, 1], { extrapolateRight: 'clamp' }),
          transform: `translateY(${interpolate(badgesSpring, [0, 1], [24, 0])}px)`,
        }}
      >
        {[
          { icon: ShieldCheck, text: '100% Офлайн', color: LG.dark.emerald },
          { icon: Landmark, text: '32 банка РК', color: LG.dark.cyan },
          { icon: Globe, text: 'RU • KK • EN', color: LG.dark.purple },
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
                background: 'rgba(15, 23, 42, 0.65)',
                border: `1px solid ${item.color}4A`,
                color: '#E2E8F0',
                fontFamily: LG.font.display,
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
 * SCENE 2: HERO DASHBOARD + SAFE-TO-SPEND + HEALTH SCORE (190 .. 520)
 * ============================================================================ */
const Scene2Dashboard: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(330, 20, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 17, stiffness: 90, mass: 1.0 },
  });

  // Virtual scroll down inside Dashboard to unveil Safe-to-Spend & Financial Health
  const scrollY = interpolate(frame, [95, 255], [0, 390], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const rotateX = interpolate(phoneEnter, [0, 1], [20, 4]) - Math.sin(frame / 55) * 1.5;
  const rotateY =
    interpolate(phoneEnter, [0, 1], [-22, -5]) +
    interpolate(frame, [60, 310], [0, 11], { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' });
  const translateY = interpolate(phoneEnter, [0, 1], [290, 0]) + Math.sin(frame / 42) * 5;
  const glint = interpolate(frame, [20, 165], [-0.2, 1.3], {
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
        <EyebrowPill text="Главный экран" accentColor={LG.dark.emerald} delay={4} />
        <KineticHeadline
          lines={[
            { text: 'Весь ваш бюджет —' },
            { text: 'на одном экране', gradient: true },
          ]}
          delay={10}
          fontSize={56}
          gradientColors={[LG.dark.emerald, LG.dark.cyan]}
        />
      </div>

      {/* Centered 3D iPhone Mockup */}
      <div
        style={{
          position: 'absolute',
          top: 300,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <IPhoneMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          translateY={translateY}
          accentGlow={LG.dark.emerald}
          glintProgress={glint}
        >
          <DashboardScreen localFrame={frame} scrollY={scrollY} tabIndex={0} />
        </IPhoneMockup>
      </div>

      {/* Floating Glass Feature Badges */}
      <FloatingCalloutBadge
        title="Safe-to-Spend"
        subtitle="Лимит 18 450 ₸ на день"
        icon={<Zap size={20} />}
        accentColor={LG.dark.emerald}
        delay={42}
        floatPhase={0.3}
        style={{ left: 36, top: 680 }}
      />

      <FloatingCalloutBadge
        title="Индекс здоровья 86"
        subtitle="Прогноз + подушка 4.2 мес"
        icon={<TrendingUp size={20} />}
        accentColor={LG.dark.cyan}
        delay={120}
        floatPhase={2.1}
        style={{ right: 34, top: 870 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 3: RAPID ADD + DYNAMIC ISLAND BANK CAPTURE (500 .. 790)
 * ============================================================================ */
const Scene3RapidAdd: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(290, 20, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 100 },
  });

  // Dynamic Island bank notification expands (frames 12..115) then collapses cleanly
  const islandOpen = spring({
    frame: Math.max(0, frame - 12),
    fps,
    config: { damping: 15, stiffness: 140 },
  });
  const islandClose = spring({
    frame: Math.max(0, frame - 110),
    fps,
    config: { damping: 18, stiffness: 150 },
  });
  const islandProgress = Math.max(0, islandOpen - islandClose);

  const rotateY = interpolate(phoneEnter, [0, 1], [16, -11]) + Math.sin(frame / 45) * 2;
  const rotateX = interpolate(phoneEnter, [0, 1], [8, 3]);
  const translateX = interpolate(phoneEnter, [0, 1], [-60, 48]);
  const glint = interpolate(frame, [30, 150], [-0.2, 1.3], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      {/* Top Left-Aligned Kinetic Copy */}
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 62,
          right: 62,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'flex-start',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text="Мгновенный ввод"
          accentColor={LG.dark.cyan}
          delay={4}
          icon={<Zap size={15} color={LG.dark.cyan} />}
        />
        <KineticHeadline
          align="left"
          lines={[
            { text: 'Запись трат' },
            { text: 'за 2 секунды', gradient: true },
          ]}
          subtitle="Авто-захват банковских SMS, сканер чеков ОФД и быстрые чипы сумм"
          delay={10}
          fontSize={56}
          gradientColors={[LG.dark.cyan, LG.dark.indigo]}
        />
      </div>

      {/* 3D Pivoted iPhone */}
      <div
        style={{
          position: 'absolute',
          top: 335,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <IPhoneMockup
          scale={1.04}
          rotateX={rotateX}
          rotateY={rotateY}
          translateX={translateX}
          accentGlow={LG.dark.indigo}
          glintProgress={glint}
          dynamicIslandToast={{
            title: 'Kaspi Gold • Coffee Boom',
            amount: '−2 450 ₸',
            accentColor: LG.dark.emerald,
            progress: islandProgress,
          }}
        >
          <RapidAddScreen localFrame={frame} />
        </IPhoneMockup>
      </div>

      {/* Floating Callouts on Left Side */}
      <FloatingCalloutBadge
        title="Kaspi • Freedom • Halyk"
        subtitle="Импорт PDF, CSV и SMS"
        icon={<Landmark size={20} />}
        accentColor={LG.dark.cyan}
        delay={26}
        floatPhase={0.7}
        style={{ left: 34, top: 610 }}
      />

      <FloatingCalloutBadge
        title="Сканер QR чеков ОФД"
        subtitle="Авто-разбивка позиций"
        icon={<QrCode size={20} />}
        accentColor={LG.dark.purple}
        delay={72}
        floatPhase={2.4}
        style={{ left: 34, top: 760 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 4: INBOX ZERO SWIPE TRIAGE (770 .. 1010)
 * ============================================================================ */
const Scene4InboxZero: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(240, 20, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 100 },
  });

  const rotateY = interpolate(phoneEnter, [0, 1], [-18, 10]) - Math.sin(frame / 50) * 2.5;
  const rotateX = interpolate(phoneEnter, [0, 1], [10, 3]);
  const translateX = interpolate(phoneEnter, [0, 1], [60, -34]);
  const glint = interpolate(frame, [40, 175], [-0.2, 1.3], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{ opacity }}>
      <div
        style={{
          position: 'absolute',
          top: 56,
          left: 58,
          right: 58,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 14,
          zIndex: 20,
        }}
      >
        <EyebrowPill
          text="Inbox Zero"
          accentColor={LG.dark.amber}
          delay={4}
          icon={<Layers size={15} color={LG.dark.amber} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Сортировка' },
            { text: 'одним свайпом', gradient: true },
          ]}
          subtitle="Приложение запоминает ваши категории и обновляет прошлые операции"
          delay={10}
          fontSize={56}
          gradientColors={[LG.dark.amber, LG.dark.emerald]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 328,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <IPhoneMockup
          scale={1.04}
          rotateX={rotateX}
          rotateY={rotateY}
          translateX={translateX}
          accentGlow={LG.dark.amber}
          glintProgress={glint}
        >
          <InboxZeroScreen localFrame={frame} />
        </IPhoneMockup>
      </div>

      <FloatingCalloutBadge
        title="Умное обучение"
        subtitle="Правило для всех прошлых трат"
        icon={<Sparkles size={20} />}
        accentColor={LG.dark.cyan}
        delay={92}
        floatPhase={1.4}
        style={{ right: 32, top: 740 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 5: DEEP ANALYTICS + 26-WEEK HEATMAP + LEAK HUNTER (990 .. 1310)
 * ============================================================================ */
const Scene5Analytics: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(320, 20, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 18, stiffness: 95 },
  });

  // Tab pill smoothly slides from 0 -> 2!
  const tabSlide = spring({
    frame: Math.max(0, frame - 6),
    fps,
    config: { damping: 16, stiffness: 110 },
  });
  const activeTabIndex = interpolate(tabSlide, [0, 1], [0.5, 2]);

  // Virtual scroll from Donut -> 26-Week Heatmap & Leak Hunter!
  const scrollY = interpolate(frame, [105, 255], [0, 560], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const rotateY = interpolate(frame, [0, 320], [-8, 8]);
  const rotateX = interpolate(phoneEnter, [0, 1], [12, 3]);
  const glint = interpolate(frame, [10, 160], [-0.2, 1.3], {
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
          text="Аналитика и утечки"
          accentColor={LG.dark.purple}
          delay={4}
          icon={<Droplets size={15} color={LG.dark.purple} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Видите, куда уходит' },
            { text: 'каждый тенге', gradient: true },
          ]}
          delay={10}
          fontSize={56}
          gradientColors={[LG.dark.purple, LG.dark.cyan]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 300,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <IPhoneMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          accentGlow={LG.dark.purple}
          glintProgress={glint}
        >
          <AnalyticsScreen localFrame={frame} scrollY={scrollY} tabIndex={activeTabIndex} />
        </IPhoneMockup>
      </div>

      <FloatingCalloutBadge
        title="Тепловая карта"
        subtitle="182 дня активности"
        icon={<TrendingUp size={20} />}
        accentColor={LG.dark.emerald}
        delay={118}
        floatPhase={0.9}
        style={{ left: 32, top: 690 }}
      />

      <FloatingCalloutBadge
        title="−148 000 ₸ / год"
        subtitle="Найдены скрытые утечки"
        icon={<Droplets size={20} />}
        accentColor={LG.dark.crimson}
        delay={168}
        floatPhase={2.5}
        style={{ right: 32, top: 890 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 6: BUDGETS, GOALS + DIAGONAL DARK/LIGHT LIQUID GLASS WIPE (1290 .. 1520)
 * ============================================================================ */
const Scene6BudgetsTheme: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const opacity = useSceneEnvelope(230, 20, 22);

  const phoneEnter = spring({
    frame,
    fps,
    config: { damping: 17, stiffness: 95 },
  });

  // Tab pill glides from 2 -> 3 (Budgets)
  const tabSlide = spring({
    frame: Math.max(0, frame - 4),
    fps,
    config: { damping: 16, stiffness: 120 },
  });
  const tabIndex = interpolate(tabSlide, [0, 1], [2, 3]);

  // Diagonal Light Theme reveal sweep across the iPhone display (frames 72..170)
  const wipe = interpolate(frame, [72, 162], [-0.15, 1.15], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  const wipePct = Math.round(wipe * 100);
  const clipPoly = `polygon(0% 0%, ${wipePct + 18}% 0%, ${wipePct - 18}% 100%, 0% 100%)`;

  const rotateY = interpolate(frame, [0, 230], [7, -7]);
  const rotateX = interpolate(phoneEnter, [0, 1], [10, 3]);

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
          text="Бюджеты • Цели • Темы"
          accentColor={LG.dark.cyan}
          delay={4}
          icon={<SunMoon size={15} color={LG.dark.cyan} />}
        />
        <KineticHeadline
          lines={[
            { text: 'Лимиты, цели и' },
            { text: 'светлый / тёмный стиль', gradient: true },
          ]}
          delay={10}
          fontSize={52}
          gradientColors={[LG.dark.cyan, LG.dark.purple]}
        />
      </div>

      <div
        style={{
          position: 'absolute',
          top: 300,
          left: 0,
          right: 0,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <IPhoneMockup
          scale={1.06}
          rotateX={rotateX}
          rotateY={rotateY}
          accentGlow={wipe > 0.45 ? LG.dark.cyan : LG.dark.purple}
          isLightStatusBar={wipe > 0.55}
        >
          <div style={{ position: 'relative', width: '100%', height: '100%' }}>
            {/* Base Dark Liquid Glass Layer */}
            <BudgetsGoalsScreen localFrame={frame} isLight={false} tabIndex={tabIndex} />

            {/* Diagonal Light Liquid Glass Layer Revealed by Optical Sweep */}
            {wipe > -0.14 && (
              <div
                style={{
                  position: 'absolute',
                  inset: 0,
                  clipPath: clipPoly,
                  WebkitClipPath: clipPoly,
                  zIndex: 20,
                }}
              >
                <BudgetsGoalsScreen localFrame={frame} isLight={true} tabIndex={tabIndex} />
              </div>
            )}

            {/* Luminous Refraction Beam locked to the exact trigonometric diagonal cut */}
            {wipe > -0.1 && wipe < 1.12 && (
              <div
                style={{
                  position: 'absolute',
                  top: 431,
                  left: wipe * 414,
                  width: 6,
                  height: 1120,
                  background:
                    'linear-gradient(180deg, rgba(6,182,212,0.92), rgba(255,255,255,0.99), rgba(99,102,241,0.92))',
                  boxShadow: '0 0 26px 7px rgba(6, 182, 212, 0.85)',
                  transform: 'translate(-50%, -50%) rotate(9.81deg)',
                  zIndex: 35,
                  pointerEvents: 'none',
                }}
              />
            )}
          </div>
        </IPhoneMockup>
      </div>

      <FloatingCalloutBadge
        title="Накопления на мечту"
        subtitle="Отпуск в Токио • 74%"
        icon={<Wallet size={20} />}
        accentColor={LG.dark.purple}
        delay={26}
        floatPhase={0.5}
        style={{ left: 34, top: 770 }}
      />

      <FloatingCalloutBadge
        title="Adaptive Liquid Glass"
        subtitle="Светлая и тёмная темы"
        icon={<SunMoon size={20} />}
        accentColor={LG.dark.cyan}
        delay={96}
        floatPhase={2.0}
        style={{ right: 32, top: 650 }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * SCENE 7: GRAND 3-PHONE FAN & BRAND OUTRO (1500 .. 1680)
 * ============================================================================ */
const Scene7Outro: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 90, mass: 1.0 },
  });

  const fanSpread = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: { damping: 18, stiffness: 85 },
  });

  const lockupSpring = spring({
    frame: Math.max(0, frame - 26),
    fps,
    config: { damping: 16, stiffness: 105 },
  });

  const inOp = interpolate(frame, [0, 22], [0, 1], { extrapolateRight: 'clamp' });

  return (
    <AbsoluteFill style={{ opacity: inOp }}>
      {/* Upper Brand Lockup */}
      <div
        style={{
          position: 'absolute',
          top: 72,
          left: 56,
          right: 56,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 18,
          zIndex: 30,
          transform: `translateY(${interpolate(lockupSpring, [0, 1], [32, 0])}px)`,
          opacity: interpolate(lockupSpring, [0, 0.7], [0, 1], { extrapolateRight: 'clamp' }),
        }}
      >
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 18,
          }}
        >
          <div
            style={{
              width: 82,
              height: 82,
              borderRadius: 22,
              padding: 12,
              background:
                'linear-gradient(145deg, rgba(255,255,255,0.22), rgba(99,102,241,0.34), rgba(6,182,212,0.28))',
              border: '1.5px solid rgba(255,255,255,0.42)',
              boxShadow: `0 16px 40px rgba(0,0,0,0.5), 0 0 42px ${LG.dark.cyan}55`,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <Img
              src={staticFile('ic_dapter_logo.png')}
              style={{ width: 58, height: 58, objectFit: 'contain' }}
            />
          </div>
          <span
            style={{
              fontFamily: LG.font.display,
              fontSize: 74,
              fontWeight: 800,
              letterSpacing: '-0.03em',
              background: `linear-gradient(100deg, #FFFFFF 10%, ${LG.dark.cyan} 65%, ${LG.dark.indigo} 100%)`,
              WebkitBackgroundClip: 'text',
              WebkitTextFillColor: 'transparent',
            }}
          >
            Dapter
          </span>
        </div>

        <div
          style={{
            fontFamily: LG.font.display,
            fontSize: 28,
            fontWeight: 700,
            color: '#E2E8F0',
            textAlign: 'center',
          }}
        >
          Чистый контроль над вашими финансами
        </div>

        <div style={{ display: 'flex', gap: 12, marginTop: 4 }}>
          {[
            { icon: Lock, text: 'Face ID & Приватность', color: LG.dark.emerald },
            { icon: Sparkles, text: 'Liquid Glass iOS', color: LG.dark.cyan },
            { icon: Globe, text: 'RU • KK • EN', color: LG.dark.purple },
          ].map((pill) => {
            const Icon = pill.icon;
            return (
              <div
                key={pill.text}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 7,
                  padding: '9px 16px',
                  borderRadius: 999,
                  background: 'rgba(15, 23, 42, 0.72)',
                  border: `1px solid ${pill.color}55`,
                  fontFamily: LG.font.display,
                  fontSize: 15,
                  fontWeight: 700,
                  color: '#FFFFFF',
                }}
              >
                <Icon size={15} color={pill.color} />
                <span>{pill.text}</span>
              </div>
            );
          })}
        </div>
      </div>

      {/* 3-iPhone Hero Fan Showcase */}
      <div
        style={{
          position: 'absolute',
          top: 390,
          left: 0,
          right: 0,
          height: 920,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        {/* Left Angled iPhone: Dashboard Dark */}
        <div
          style={{
            position: 'absolute',
            transform: `translateX(${interpolate(fanSpread, [0, 1], [0, -330])}px) translateY(${interpolate(
              fanSpread,
              [0, 1],
              [60, 46]
            )}px)`,
            zIndex: 10,
          }}
        >
          <IPhoneMockup
            scale={0.78}
            rotateY={22}
            rotateZ={-7}
            rotateX={6}
            accentGlow={LG.dark.emerald}
            opacity={interpolate(fanSpread, [0, 0.6], [0, 0.94], { extrapolateRight: 'clamp' })}
          >
            <DashboardScreen localFrame={180 + frame} scrollY={0} tabIndex={0} />
          </IPhoneMockup>
        </div>

        {/* Right Angled iPhone: Budgets Light */}
        <div
          style={{
            position: 'absolute',
            transform: `translateX(${interpolate(fanSpread, [0, 1], [0, 330])}px) translateY(${interpolate(
              fanSpread,
              [0, 1],
              [60, 46]
            )}px)`,
            zIndex: 10,
          }}
        >
          <IPhoneMockup
            scale={0.78}
            rotateY={-22}
            rotateZ={7}
            rotateX={6}
            accentGlow={LG.dark.purple}
            isLightStatusBar={true}
            opacity={interpolate(fanSpread, [0, 0.6], [0, 0.94], { extrapolateRight: 'clamp' })}
          >
            <BudgetsGoalsScreen localFrame={120 + frame} isLight={true} tabIndex={3} />
          </IPhoneMockup>
        </div>

        {/* Center Hero iPhone: Analytics */}
        <div
          style={{
            position: 'absolute',
            transform: `translateY(${interpolate(enter, [0, 1], [120, 0])}px)`,
            zIndex: 20,
          }}
        >
          <IPhoneMockup
            scale={0.92}
            rotateX={4}
            rotateY={Math.sin(frame / 45) * 4}
            accentGlow={LG.dark.cyan}
            glintProgress={interpolate(frame, [20, 140], [-0.2, 1.3], {
              extrapolateLeft: 'clamp',
              extrapolateRight: 'clamp',
            })}
          >
            <AnalyticsScreen localFrame={90 + frame} scrollY={0} tabIndex={2} />
          </IPhoneMockup>
        </div>
      </div>

      {/* Subtle Bottom Fade Gradient */}
      <div
        style={{
          position: 'absolute',
          left: 0,
          right: 0,
          bottom: 0,
          height: 150,
          background: 'linear-gradient(180deg, transparent 0%, rgba(5, 7, 12, 0.88) 100%)',
          zIndex: 25,
          pointerEvents: 'none',
        }}
      />
    </AbsoluteFill>
  );
};

/* ============================================================================
 * MASTER SHOWREEL COMPOSITION (1080 × 1350 px @ 60fps = 1680 frames / 28s)
 * ============================================================================ */
export const DapterShowreel: React.FC = () => {
  const frame = useCurrentFrame();

  // Smoothly shift studio aura accent colors across scenes
  let accentPrimary: string = LG.dark.indigo;
  let accentSecondary: string = LG.dark.cyan;

  if (frame >= 190 && frame < 500) {
    accentPrimary = LG.dark.emerald;
    accentSecondary = LG.dark.cyan;
  } else if (frame >= 500 && frame < 770) {
    accentPrimary = LG.dark.indigo;
    accentSecondary = LG.dark.cyan;
  } else if (frame >= 770 && frame < 990) {
    accentPrimary = LG.dark.amber;
    accentSecondary = LG.dark.emerald;
  } else if (frame >= 990 && frame < 1290) {
    accentPrimary = LG.dark.purple;
    accentSecondary = LG.dark.cyan;
  } else if (frame >= 1290) {
    accentPrimary = LG.dark.cyan;
    accentSecondary = LG.dark.indigo;
  }

  return (
    <AbsoluteFill style={{ backgroundColor: LG.dark.midnightDeep, fontFamily: LG.font.body }}>
      <StudioBackground accentPrimary={accentPrimary} accentSecondary={accentSecondary} />

      <Sequence from={0} durationInFrames={210}>
        <Scene1Intro />
      </Sequence>

      <Sequence from={190} durationInFrames={330}>
        <Scene2Dashboard />
      </Sequence>

      <Sequence from={500} durationInFrames={290}>
        <Scene3RapidAdd />
      </Sequence>

      <Sequence from={770} durationInFrames={240}>
        <Scene4InboxZero />
      </Sequence>

      <Sequence from={990} durationInFrames={320}>
        <Scene5Analytics />
      </Sequence>

      <Sequence from={1290} durationInFrames={230}>
        <Scene6BudgetsTheme />
      </Sequence>

      <Sequence from={1500} durationInFrames={180}>
        <Scene7Outro />
      </Sequence>
    </AbsoluteFill>
  );
};
