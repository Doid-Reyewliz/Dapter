import React from 'react';
import {
  ArrowLeft,
  Cpu,
  ShieldCheck,
  Sparkles,
  Plus,
  Mic,
  ArrowUpRight,
  Download,
  Check,
  FolderOpen,
  RotateCcw,
} from 'lucide-react';
import { interpolate } from 'remotion';
import { M3, M3Palette } from '../theme';
import { DapyMascot, DapyMood } from '../components/M3ExpressiveUI';

interface AiChatScreenProps {
  isDark?: boolean;
  userPromptProgress?: number; // 0..1
  thinkingProgress?: number; // 0..1 (active tool call + thinking shimmer)
  streamProgress?: number; // 0..1 streaming assistant prose
  factCardProgress?: number; // 0..1 grounded fact card + source chips
  modelSheetProgress?: number; // 0..1 slide up LocalAiModelCatalogSheet (exact ai_models.png!)
  frame?: number;
}

const AI_REPLY_TEXT =
  'В декабре на категорию Кафе и рестораны ушло 30 400 ₸ — это 60% от твоего лимита 50 000 ₸. До конца месяца остаётся 19 600 ₸, темп трат полностью в норме.';

export const AiChatScreen: React.FC<AiChatScreenProps> = ({
  isDark = true,
  userPromptProgress = 1,
  thinkingProgress = 0,
  streamProgress = 1,
  factCardProgress = 1,
  modelSheetProgress = 0,
  frame = 0,
}) => {
  const c: M3Palette = isDark ? M3.dark : M3.light;

  const dapyMood: DapyMood =
    thinkingProgress > 0.1 && streamProgress < 0.05
      ? 'thinking'
      : streamProgress > 0.05 && streamProgress < 0.95
        ? 'speaking'
        : factCardProgress > 0.5
          ? 'happy'
          : 'idle';

  const floatY = Math.sin(frame / 18) * 3.5;
  const visibleChars = Math.floor(AI_REPLY_TEXT.length * Math.max(0, Math.min(1, streamProgress)));
  const shownReply = AI_REPLY_TEXT.slice(0, visibleChars);

  return (
    <div
      style={{
        position: 'relative',
        width: '100%',
        height: '100%',
        backgroundColor: c.background,
        color: c.onSurface,
        overflow: 'hidden',
        fontFamily: M3.font.body,
      }}
    >
      {/* Subtle Adaptive Ambient Mascot Wash (exact ChatScreen.kt) */}
      <div
        style={{
          position: 'absolute',
          top: 0,
          left: 0,
          right: 0,
          height: 310,
          background:
            'radial-gradient(ellipse 85% 60% at 50% 10%, rgba(59, 118, 239, 0.28) 0%, rgba(124, 140, 248, 0.12) 48%, transparent 100%)',
          pointerEvents: 'none',
        }}
      />

      {/* Top Chat Header */}
      <div
        style={{
          position: 'relative',
          padding: '54px 16px 12px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          zIndex: 10,
        }}
      >
        <div
          style={{
            width: 40,
            height: 40,
            borderRadius: '50%',
            backgroundColor: c.surfaceContainerHigh,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: c.onSurface,
          }}
        >
          <ArrowLeft size={19} strokeWidth={2.3} />
        </div>

        {/* Center: Dapy Mascot + Model Badge */}
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 5 }}>
          <DapyMascot mood={dapyMood} size={52} floatOffset={floatY} />
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '4px 11px',
              borderRadius: 999,
              backgroundColor: c.primaryContainer,
              color: c.onPrimaryContainer,
              fontFamily: M3.font.display,
              fontSize: 11,
              fontWeight: 700,
            }}
          >
            <Cpu size={12} />
            <span>Gemma 4 E4B • Офлайн</span>
          </div>
        </div>

        <div
          style={{
            width: 40,
            height: 40,
            borderRadius: '50%',
            backgroundColor: c.surfaceContainerHigh,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: c.onSurfaceVariant,
          }}
        >
          <RotateCcw size={17} strokeWidth={2.2} />
        </div>
      </div>

      {/* Chat Conversation Stream */}
      <div
        style={{
          padding: '10px 16px',
          display: 'flex',
          flexDirection: 'column',
          gap: 14,
        }}
      >
        {/* Right-Aligned User Prompt Tonal Pill */}
        {userPromptProgress > 0.01 && (
          <div
            style={{
              display: 'flex',
              justifyContent: 'flex-end',
              opacity: interpolate(userPromptProgress, [0, 0.5], [0, 1], {
                extrapolateRight: 'clamp',
              }),
              transform: `translateY(${interpolate(userPromptProgress, [0, 1], [18, 0])}px)`,
            }}
          >
            <div
              style={{
                maxWidth: '84%',
                padding: '12px 15px',
                borderRadius: '22px 22px 6px 22px',
                backgroundColor: c.surfaceContainerHigh,
                color: c.onSurface,
                fontSize: 13.5,
                fontWeight: 500,
                lineHeight: 1.4,
              }}
            >
              Сколько я потратил на кафе в декабре и укладываюсь ли в бюджет?
            </div>
          </div>
        )}

        {/* Active On-Device Tool Call & Gemini Thinking State */}
        {thinkingProgress > 0.02 && (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 9,
              padding: '9px 13px',
              borderRadius: 16,
              background: `linear-gradient(90deg, ${M3.gemini.blue}22 0%, ${M3.gemini.indigo}24 60%, ${M3.gemini.cyan}1E 100%)`,
              opacity: thinkingProgress,
            }}
          >
            <Sparkles
              size={15}
              color={M3.gemini.cyan}
              style={{ transform: `rotate(${(frame * 4) % 360}deg)` }}
            />
            <div style={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
              <span
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 11.5,
                  fontWeight: 700,
                  color: c.onPrimaryContainer,
                }}
              >
                {streamProgress > 0.1
                  ? 'Проверено по локальной Room БД'
                  : 'Запрос к локальной БД • Спекулятивный декодинг +72%'}
              </span>
              <span style={{ fontSize: 10.5, color: c.onSurfaceVariant }}>
                DapterFinanceToolSet → getBudgetStatus("Кафе")
              </span>
            </div>
          </div>
        )}

        {/* Clean Borderless AI Prose directly on Background (Gemini Intelligence pattern) */}
        {streamProgress > 0.02 && (
          <div
            style={{
              fontSize: 14.2,
              lineHeight: 1.5,
              color: c.onSurface,
              fontWeight: 450,
              padding: '0 2px',
            }}
          >
            {shownReply}
            {streamProgress < 0.98 && (
              <span
                style={{
                  display: 'inline-block',
                  width: 7,
                  height: 15,
                  marginLeft: 3,
                  borderRadius: 3,
                  backgroundColor: M3.gemini.cyan,
                  verticalAlign: 'middle',
                }}
              />
            )}
          </div>
        )}

        {/* Grounded Fact Card + Clickable Source Chips (Anti-Hallucination Verifier v2) */}
        {factCardProgress > 0.02 && (
          <div
            style={{
              borderRadius: 22,
              backgroundColor: c.surfaceContainer,
              padding: '14px',
              opacity: interpolate(factCardProgress, [0, 0.55], [0, 1], {
                extrapolateRight: 'clamp',
              }),
              transform: `translateY(${interpolate(factCardProgress, [0, 1], [20, 0])}px)`,
              display: 'flex',
              flexDirection: 'column',
              gap: 11,
            }}
          >
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
              }}
            >
              <span
                style={{
                  fontFamily: M3.font.display,
                  fontSize: 12.5,
                  fontWeight: 700,
                  color: c.onSurface,
                }}
              >
                Кафе и рестораны • Декабрь
              </span>
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 4,
                  padding: '3px 8px',
                  borderRadius: 999,
                  backgroundColor: c.mintBadge,
                  color: c.onMintBadge,
                  fontSize: 10.5,
                  fontWeight: 700,
                }}
              >
                <ShieldCheck size={11.5} />
                <span>Точные данные</span>
              </span>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline' }}>
              <div>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 24,
                    fontWeight: 800,
                    color: c.onSurface,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  30 400 ₸
                </div>
                <div style={{ fontSize: 11.5, color: c.onSurfaceVariant }}>из лимита 50 000 ₸</div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div
                  style={{
                    fontFamily: M3.font.display,
                    fontSize: 16,
                    fontWeight: 800,
                    color: c.income,
                    fontVariantNumeric: 'tabular-nums',
                  }}
                >
                  19 600 ₸
                </div>
                <div style={{ fontSize: 11, color: c.onSurfaceVariant }}>свободно</div>
              </div>
            </div>

            {/* Category Progress Bar */}
            <div
              style={{
                height: 8,
                borderRadius: 999,
                backgroundColor: c.surfaceContainerHighest,
                overflow: 'hidden',
              }}
            >
              <div
                style={{
                  width: `${60 * factCardProgress}%`,
                  height: '100%',
                  borderRadius: 999,
                  backgroundColor: M3.categories.cafe,
                }}
              />
            </div>

            {/* Grounded Source Chips */}
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {['8 операций • Кафе', 'Декабрь 2026', 'Бюджет 60%'].map((chip) => (
                <div
                  key={chip}
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                    padding: '5px 10px',
                    borderRadius: 999,
                    backgroundColor: c.surfaceContainerHigh,
                    color: c.primary,
                    fontFamily: M3.font.display,
                    fontSize: 11,
                    fontWeight: 700,
                  }}
                >
                  <span>{chip}</span>
                  <ArrowUpRight size={11.5} />
                </div>
              ))}
            </div>
          </div>
        )}
      </div>

      {/* Floating Pill Composer (Gemini Intelligence pattern: + | input | mic) */}
      <div
        style={{
          position: 'absolute',
          left: 14,
          right: 14,
          bottom: 24,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 7,
        }}
      >
        <div
          style={{
            width: '100%',
            height: 54,
            borderRadius: 999,
            backgroundColor: c.surfaceContainerHigh,
            padding: '0 8px',
            display: 'flex',
            alignItems: 'center',
            gap: 9,
            boxShadow: '0 10px 26px rgba(0,0,0,0.4)',
          }}
        >
          <div
            style={{
              width: 38,
              height: 38,
              borderRadius: '50%',
              backgroundColor: c.surfaceContainerHighest,
              color: c.onSurface,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <Plus size={19} strokeWidth={2.4} />
          </div>
          <span
            style={{
              flex: 1,
              fontSize: 13.5,
              color: c.onSurfaceVariant,
              fontWeight: 500,
            }}
          >
            Спросите Дэпи, голос или фото чека…
          </span>
          <div
            style={{
              width: 38,
              height: 38,
              borderRadius: '50%',
              backgroundColor: c.primaryContainer,
              color: c.onPrimaryContainer,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <Mic size={18} strokeWidth={2.3} />
          </div>
        </div>
        <span style={{ fontSize: 10.5, color: c.onSurfaceVariant, opacity: 0.75 }}>
          Локальный ИИ • 100% без облака • ИИ может ошибаться
        </span>
      </div>

      {/* =====================================================================
       * MODAL BOTTOM SHEET: Local AI Model Catalog (Exact match to ai_models.png!)
       * ===================================================================== */}
      {modelSheetProgress > 0.01 && (
        <>
          <div
            style={{
              position: 'absolute',
              inset: 0,
              backgroundColor: '#050811',
              opacity: modelSheetProgress * 0.65,
              zIndex: 25,
            }}
          />
          <div
            style={{
              position: 'absolute',
              left: 0,
              right: 0,
              bottom: 0,
              borderRadius: '28px 28px 0 0',
              backgroundColor: c.surfaceContainerLow,
              padding: '10px 16px 28px',
              transform: `translateY(${interpolate(modelSheetProgress, [0, 1], [520, 0])}px)`,
              zIndex: 30,
              boxShadow: '0 -18px 46px rgba(0,0,0,0.65)',
            }}
          >
            {/* Standard M3 Drag Handle */}
            <div
              style={{
                width: 36,
                height: 4,
                borderRadius: 999,
                backgroundColor: c.outline,
                margin: '0 auto 14px',
              }}
            />

            <div
              style={{
                fontFamily: M3.font.display,
                fontSize: 20,
                fontWeight: 800,
                color: c.onSurface,
                marginBottom: 4,
              }}
            >
              Локальные AI-модели
            </div>
            <div
              style={{
                fontSize: 12,
                color: c.onSurfaceVariant,
                marginBottom: 14,
                lineHeight: 1.35,
              }}
            >
              На устройстве ~16 ГБ ОЗУ • Подбор под Pixel 10 Pro
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {[
                {
                  name: 'Gemma 4 E4B',
                  tag: 'Активна • Рекомендуется',
                  desc: 'Vision + Audio + Thinking • максимум точности',
                  meta: '3,25 GB • 12+ GB RAM',
                  active: true,
                },
                {
                  name: 'Gemma 4 E2B',
                  desc: 'Быстрая и точная • сильный RU и KK',
                  meta: '2,31 GB • 8+ GB RAM',
                  active: false,
                },
                {
                  name: 'Qwen3 1.7B',
                  desc: 'Оптимальная • для 6+ ГБ ОЗУ',
                  meta: '931,9 MB • 6+ GB RAM',
                  active: false,
                },
                {
                  name: 'Qwen3 0.6B',
                  desc: 'Компактная • мгновенный старт',
                  meta: '327,6 MB • 4+ GB RAM',
                  active: false,
                },
              ].map((m) => (
                <div
                  key={m.name}
                  style={{
                    borderRadius: 18,
                    backgroundColor: m.active ? c.primaryContainer : c.surfaceContainer,
                    padding: '11px 13px',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 11,
                  }}
                >
                  <div
                    style={{
                      width: 36,
                      height: 36,
                      borderRadius: '50%',
                      backgroundColor: m.active ? c.primary : c.surfaceContainerHigh,
                      color: m.active ? c.onPrimary : c.primary,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      flexShrink: 0,
                    }}
                  >
                    {m.name.startsWith('Gemma') ? <Sparkles size={17} /> : <Cpu size={17} />}
                  </div>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    {m.tag && (
                      <div
                        style={{
                          fontSize: 10,
                          fontWeight: 700,
                          color: c.primary,
                          marginBottom: 1,
                        }}
                      >
                        {m.tag}
                      </div>
                    )}
                    <div
                      style={{
                        fontFamily: M3.font.display,
                        fontSize: 14.5,
                        fontWeight: 800,
                        color: m.active ? c.onPrimaryContainer : c.onSurface,
                      }}
                    >
                      {m.name}
                    </div>
                    <div style={{ fontSize: 11.5, color: c.onSurfaceVariant }}>{m.desc}</div>
                    <div
                      style={{
                        fontSize: 10.5,
                        color: m.active ? c.onPrimaryContainer : c.onSurfaceVariant,
                        opacity: 0.85,
                        marginTop: 1,
                      }}
                    >
                      {m.meta}
                    </div>
                  </div>
                  <div style={{ color: m.active ? c.income : c.primary }}>
                    {m.active ? <Check size={19} strokeWidth={2.8} /> : <Download size={18} />}
                  </div>
                </div>
              ))}
            </div>

            <div
              style={{
                marginTop: 12,
                height: 40,
                borderRadius: 999,
                border: `1px solid ${c.outlineVariant}`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 8,
                fontFamily: M3.font.display,
                fontSize: 12.5,
                fontWeight: 700,
                color: c.onSurface,
              }}
            >
              <FolderOpen size={15} />
              <span>Из файла</span>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
