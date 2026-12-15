//
//  SafeToSpendWidget.swift
//  DapterWidgetExtension (iOS 17+ WidgetKit)
//
//  Pure WidgetKit renderer driven exclusively by SafeToSpendData
//  loaded from the shared App Group container (group.app.dapter.finance).
//

import WidgetKit
import SwiftUI

// Compile-time definition required by CurrencyService.localizedName(for:)
// when CurrencyService.swift is compiled inside the isolated WidgetExtension target.
public enum AppLanguage: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case ru = "ru"
    case kk = "kk"
    case en = "en"

    public var id: String { rawValue }
}

// MARK: - Timeline Entry

struct SafeToSpendEntry: TimelineEntry {
    let date: Date
    let data: SafeToSpendData
    let isPlaceholder: Bool
}

// MARK: - Timeline Provider

struct SafeToSpendTimelineProvider: TimelineProvider {
    func placeholder(in context: Context) -> SafeToSpendEntry {
        SafeToSpendEntry(
            date: Date(),
            data: .placeholder,
            isPlaceholder: true
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (SafeToSpendEntry) -> Void) {
        let snapshotData: SafeToSpendData
        if context.isPreview {
            snapshotData = SafeToSpendData.placeholder
        } else {
            snapshotData = SafeToSpendSnapshotStore.load() ?? SafeToSpendData.placeholder
        }
        completion(SafeToSpendEntry(
            date: Date(),
            data: snapshotData,
            isPlaceholder: context.isPreview
        ))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<SafeToSpendEntry>) -> Void) {
        let now = Date()
        let loaded = SafeToSpendSnapshotStore.load() ?? SafeToSpendData()
        let entry = SafeToSpendEntry(
            date: now,
            data: loaded,
            isPlaceholder: false
        )
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: now)
            ?? now.addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }
}

// MARK: - Widget Definition

struct SafeToSpendWidget: Widget {
    static let kind: String = "DapterSafeToSpendWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Self.kind, provider: SafeToSpendTimelineProvider()) { entry in
            SafeToSpendWidgetEntryView(entry: entry)
        }
        .configurationDisplayName(LocalizedStringResource("Safe-to-Spend"))
        .description(LocalizedStringResource("Daily spending allowance & monthly budget pace"))
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
    }
}

// MARK: - Entry View

private struct SafeToSpendWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    let entry: SafeToSpendEntry

    private static let dashboardURL = URL(string: "dapter://dashboard")!
    private static let quickAddURL = URL(string: "dapter://quick-add")!

    var body: some View {
        Group {
            switch family {
            case .systemSmall:
                smallWidgetView
            case .systemMedium:
                mediumWidgetView
            case .accessoryRectangular:
                accessoryRectangularView
            default:
                smallWidgetView
            }
        }
        .widgetURL(Self.dashboardURL)
        .containerBackground(.fill.tertiary, for: .widget)
    }

    // MARK: - Status Styling

    private var data: SafeToSpendData { entry.data }

    private var clampedFraction: Double {
        guard data.budgetUsedFraction.isFinite else { return 0.0 }
        return min(max(data.budgetUsedFraction, 0.0), 1.0)
    }

    private var statusAccent: Color {
        if data.isOverBudget {
            return Color(red: 0.94, green: 0.27, blue: 0.27)
        } else if data.isWarningPace {
            return Color(red: 0.96, green: 0.62, blue: 0.04)
        } else {
            return Color(red: 0.06, green: 0.73, blue: 0.51)
        }
    }

    private var statusSymbolName: String {
        if data.isOverBudget {
            return "exclamationmark.triangle.fill"
        } else if data.isWarningPace {
            return "gauge.with.needle.fill"
        } else {
            return "checkmark.shield.fill"
        }
    }

    // MARK: - System Small

    private var smallWidgetView: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center, spacing: 6) {
                Text(data.title)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)

                Spacer(minLength: 4)

                Circle()
                    .fill(statusAccent)
                    .frame(width: 8, height: 8)
            }

            Spacer(minLength: 2)

            Text(data.compactAmountFormatted)
                .font(.system(size: 26, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.55)

            if !data.subtitle.isEmpty {
                Text(data.subtitle)
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }

            Spacer(minLength: 2)

            VStack(alignment: .leading, spacing: 5) {
                HonestProgressTrack(fraction: clampedFraction, tint: statusAccent)
                    .frame(height: 5)

                HStack {
                    Text(data.statusLabel)
                        .font(.system(size: 10, weight: .semibold, design: .rounded))
                        .foregroundStyle(statusAccent)
                        .lineLimit(1)

                    Spacer(minLength: 4)

                    Text("\(max(0, data.budgetProgressPercent))%")
                        .font(.system(size: 10, weight: .semibold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(.secondary)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    // MARK: - System Medium

    private var mediumWidgetView: some View {
        HStack(spacing: 14) {
            // Left: Allowance + Budget Progress
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 6) {
                    Text(data.title)
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)

                    Spacer(minLength: 4)

                    Text(data.statusLabel)
                        .font(.system(size: 10, weight: .bold, design: .rounded))
                        .foregroundStyle(statusAccent)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 3)
                        .background(statusAccent.opacity(0.16), in: Capsule())
                        .lineLimit(1)
                }

                Text(data.amountFormatted)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)

                if !data.subtitle.isEmpty {
                    Text(data.subtitle)
                        .font(.system(size: 11, weight: .medium, design: .rounded))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }

                Spacer(minLength: 2)

                VStack(alignment: .leading, spacing: 4) {
                    HonestProgressTrack(fraction: clampedFraction, tint: statusAccent)
                        .frame(height: 6)

                    HStack(spacing: 4) {
                        Text("\(data.monthSpentFormatted) / \(data.monthBudgetFormatted)")
                            .font(.system(size: 10, weight: .medium, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)

                        Spacer(minLength: 4)

                        Text("\(max(0, data.budgetProgressPercent))%")
                            .font(.system(size: 10, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(statusAccent)
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)

            // Divider
            Rectangle()
                .fill(.quaternary)
                .frame(width: 1)
                .padding(.vertical, 4)

            // Right: Quick Add Action + Top Categories / Daily Limit
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text(data.dailyLimitFormatted)
                        .font(.system(size: 11, weight: .semibold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)

                    Spacer(minLength: 6)

                    Link(destination: Self.quickAddURL) {
                        Image(systemName: "plus")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 28, height: 28)
                            .background(statusAccent, in: Circle())
                    }
                    .accessibilityLabel(Text("+"))
                }

                if data.topCategories.isEmpty {
                    Spacer(minLength: 2)
                    Text("—")
                        .font(.system(size: 16, weight: .semibold, design: .rounded))
                        .foregroundStyle(.tertiary)
                        .frame(maxWidth: .infinity, alignment: .center)
                    Spacer(minLength: 2)
                } else {
                    VStack(alignment: .leading, spacing: 5) {
                        ForEach(data.topCategories.prefix(3)) { cat in
                            HStack(spacing: 6) {
                                Text(cat.name)
                                    .font(.system(size: 11, weight: .medium, design: .rounded))
                                    .foregroundStyle(.primary)
                                    .lineLimit(1)

                                Spacer(minLength: 4)

                                Text("\(cat.sharePercent)%")
                                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    Spacer(minLength: 0)
                }
            }
            .frame(width: 118, alignment: .topLeading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: - Lock Screen Accessory Rectangular

    private var accessoryRectangularView: some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack(spacing: 4) {
                Image(systemName: statusSymbolName)
                    .font(.system(size: 10, weight: .semibold))
                Text(data.title)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .lineLimit(1)
            }
            .foregroundStyle(.secondary)

            Text(data.compactAmountFormatted)
                .font(.system(size: 18, weight: .bold, design: .rounded))
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .widgetAccentable()

            HStack(spacing: 6) {
                ProgressView(value: clampedFraction, total: 1.0)
                    .progressViewStyle(.linear)
                    .widgetAccentable()

                Text("\(max(0, data.budgetProgressPercent))%")
                    .font(.system(size: 10, weight: .semibold, design: .rounded))
                    .monospacedDigit()
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

// MARK: - Honest Progress Track (0% renders empty track)

private struct HonestProgressTrack: View {
    let fraction: Double
    let tint: Color

    var body: some View {
        GeometryReader { geo in
            let safeFraction = fraction.isFinite ? min(max(fraction, 0.0), 1.0) : 0.0
            ZStack(alignment: .leading) {
                Capsule(style: .continuous)
                    .fill(.quaternary)

                if safeFraction > 0.0 {
                    Capsule(style: .continuous)
                        .fill(tint)
                        .frame(width: geo.size.width * safeFraction)
                }
            }
        }
    }
}
