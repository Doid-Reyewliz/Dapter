//
//  DapyMascotWidget.swift
//  DapterWidgetExtension (iOS 17+ WidgetKit)
//
//  Home-screen companion widget displaying the active Dapter mascot (Dapy / Octo / Capy)
//  with live Safe-to-Spend status, localized tip, privacy mode masking,
//  and deep-link actions to AI Chat (dapter://ai-chat) & Quick Add (dapter://quick-add).
//

import WidgetKit
import SwiftUI

// MARK: - Timeline Entry

struct DapyMascotEntry: TimelineEntry {
    let date: Date
    let snapshot: DapyMascotSnapshot
    let safeToSpend: SafeToSpendData?
    let isPlaceholder: Bool
}

// MARK: - Timeline Provider

struct DapyMascotTimelineProvider: TimelineProvider {
    func placeholder(in context: Context) -> DapyMascotEntry {
        DapyMascotEntry(
            date: Date(),
            snapshot: .placeholder,
            safeToSpend: .placeholder,
            isPlaceholder: true
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (DapyMascotEntry) -> Void) {
        if context.isPreview {
            completion(DapyMascotEntry(
                date: Date(),
                snapshot: .placeholder,
                safeToSpend: .placeholder,
                isPlaceholder: true
            ))
            return
        }
        let snapshot = DapyMascotSnapshotStore.load() ?? DapyMascotSnapshot.placeholder
        let sts = SafeToSpendSnapshotStore.load()
        completion(DapyMascotEntry(
            date: Date(),
            snapshot: snapshot,
            safeToSpend: sts,
            isPlaceholder: false
        ))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<DapyMascotEntry>) -> Void) {
        let now = Date()
        let snapshot = DapyMascotSnapshotStore.load() ?? DapyMascotSnapshot.placeholder
        let sts = SafeToSpendSnapshotStore.load()
        let entry = DapyMascotEntry(
            date: now,
            snapshot: snapshot,
            safeToSpend: sts,
            isPlaceholder: false
        )
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: now)
            ?? now.addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }
}

// MARK: - Widget Definition

struct DapyMascotWidget: Widget {
    static let kind: String = "DapyMascotWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Self.kind, provider: DapyMascotTimelineProvider()) { entry in
            DapyMascotWidgetEntryView(entry: entry)
        }
        .configurationDisplayName(LocalizedStringResource("Dapy Assistant"))
        .description(LocalizedStringResource("Your financial companion with Safe-to-Spend & AI Chat shortcuts"))
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}

// MARK: - Entry View

private struct DapyMascotWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    let entry: DapyMascotEntry

    private static let aiChatURL = URL(string: "dapter://ai-chat")!
    private static let quickAddURL = URL(string: "dapter://quick-add")!

    private var snapshot: DapyMascotSnapshot { entry.snapshot }

    private var persona: AiMascotPersona {
        AiMascotPersona.fromKey(snapshot.mascotRaw)
    }

    private var widgetMood: DapyWidgetMood {
        DapyWidgetMood(rawValue: snapshot.moodRaw) ?? .happy
    }

    private var mascotMood: AiMascotMood {
        widgetMood.mascotMood
    }

    private var langCode: String {
        let lower = snapshot.languageCode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if lower.hasPrefix("kk") || lower.hasPrefix("kz") { return "kk" }
        if lower.hasPrefix("en") { return "en" }
        return "ru"
    }

    private var displayAmount: String {
        if snapshot.privacyModeEnabled {
            return "••••"
        }
        return snapshot.safeToSpendFormatted
    }

    private var safeToSpendLabel: String {
        switch langCode {
        case "kk": return "Бүгінге қолжетімді"
        case "en": return "Safe to spend today"
        default: return "Доступно на сегодня"
        }
    }

    private var askLabel: String {
        let name = persona.displayName(languageCode: langCode)
        switch langCode {
        case "kk": return "\(name)-мен чат"
        case "en": return "Ask \(name)"
        default: return "Спросить \(name)"
        }
    }

    private var addSpendLabel: String {
        switch langCode {
        case "kk": return "+ Шығын"
        case "en": return "+ Spend"
        default: return "+ Трата"
        }
    }

    private var accent: Color {
        persona.accentColor
    }

    var body: some View {
        Group {
            switch family {
            case .systemSmall:
                smallView
                    .widgetURL(Self.aiChatURL)
            case .systemMedium:
                mediumView
            case .systemLarge:
                largeView
            default:
                smallView
                    .widgetURL(Self.aiChatURL)
            }
        }
        .containerBackground(.fill.tertiary, for: .widget)
    }

    // MARK: - System Small (Single Deep Link via widgetURL)

    private var smallView: some View {
        VStack(spacing: 6) {
            ZStack {
                Circle()
                    .fill(accent.opacity(0.14))
                    .frame(width: 64, height: 64)

                DapyAiMascotView(
                    persona: persona,
                    mood: mascotMood,
                    size: 56,
                    isAnimated: false,
                    showShadow: false
                )
            }

            Text(displayAmount)
                .font(.system(size: 17, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.65)

            Text(persona.displayName(languageCode: langCode))
                .font(.system(size: 10, weight: .semibold, design: .rounded))
                .foregroundStyle(accent)
                .padding(.horizontal, 8)
                .padding(.vertical, 2)
                .background(accent.opacity(0.14), in: Capsule())
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: - System Medium

    private var mediumView: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(accent.opacity(0.14))
                    .frame(width: 82, height: 82)

                DapyAiMascotView(
                    persona: persona,
                    mood: mascotMood,
                    size: 74,
                    isAnimated: false,
                    showShadow: false
                )
            }

            VStack(alignment: .leading, spacing: 5) {
                HStack(spacing: 6) {
                    Text(safeToSpendLabel)
                        .font(.system(size: 11, weight: .semibold, design: .rounded))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)

                    Spacer(minLength: 4)

                    if let sts = entry.safeToSpend {
                        Text(sts.statusLabel)
                            .font(.system(size: 9, weight: .bold, design: .rounded))
                            .foregroundStyle(accent)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(accent.opacity(0.14), in: Capsule())
                    }
                }

                Text(displayAmount)
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)

                Text(snapshot.tip)
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)

                Spacer(minLength: 2)

                HStack(spacing: 8) {
                    Link(destination: Self.aiChatURL) {
                        HStack(spacing: 4) {
                            Image(systemName: "sparkles")
                                .font(.system(size: 11, weight: .semibold))
                            Text(askLabel)
                                .font(.system(size: 12, weight: .bold, design: .rounded))
                                .lineLimit(1)
                        }
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 30)
                        .background(accent, in: Capsule())
                    }

                    Link(destination: Self.quickAddURL) {
                        Text(addSpendLabel)
                            .font(.system(size: 11, weight: .bold, design: .rounded))
                            .foregroundStyle(accent)
                            .padding(.horizontal, 10)
                            .frame(height: 30)
                            .background(accent.opacity(0.15), in: Capsule())
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: - System Large

    private var largeView: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(accent.opacity(0.14))
                        .frame(width: 72, height: 72)

                    DapyAiMascotView(
                        persona: persona,
                        mood: mascotMood,
                        size: 64,
                        isAnimated: false,
                        showShadow: false
                    )
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(snapshot.headline)
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .foregroundStyle(.primary)
                        .lineLimit(1)

                    Text(snapshot.tip)
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }

                Spacer(minLength: 0)
            }
            .padding(10)
            .background(.quaternary.opacity(0.45), in: RoundedRectangle(cornerRadius: 16, style: .continuous))

            VStack(alignment: .leading, spacing: 4) {
                Text(safeToSpendLabel)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(.secondary)

                Text(displayAmount)
                    .font(.system(size: 30, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)
            }

            if let sts = entry.safeToSpend {
                let fraction = sts.budgetUsedFraction.isFinite ? min(max(sts.budgetUsedFraction, 0.0), 1.0) : 0.0
                VStack(alignment: .leading, spacing: 6) {
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule(style: .continuous)
                                .fill(.quaternary)
                            if fraction > 0.0 {
                                Capsule(style: .continuous)
                                    .fill(accent)
                                    .frame(width: geo.size.width * fraction)
                            }
                        }
                    }
                    .frame(height: 7)

                    HStack {
                        Text(snapshot.privacyModeEnabled ? "••••" : "\(sts.monthSpentFormatted) / \(sts.monthBudgetFormatted)")
                            .font(.system(size: 11, weight: .medium, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text("\(max(0, sts.budgetProgressPercent))%")
                            .font(.system(size: 11, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(accent)
                    }
                }
            }

            Spacer(minLength: 2)

            HStack(spacing: 10) {
                Link(destination: Self.aiChatURL) {
                    HStack(spacing: 6) {
                        Image(systemName: "sparkles")
                            .font(.system(size: 13, weight: .semibold))
                        Text(askLabel)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 38)
                    .background(accent, in: Capsule())
                }

                Link(destination: Self.quickAddURL) {
                    Text(addSpendLabel)
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(accent)
                        .padding(.horizontal, 16)
                        .frame(height: 38)
                        .background(accent.opacity(0.15), in: Capsule())
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
