//
//  LiquidCalendarStrip.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Horizontal scrollable calendar strip with adaptive frosted date bubbles,
//  transaction activity indicators, and spring-loaded day selection.
//

import SwiftUI

public struct LiquidCalendarStrip: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @Binding public var selectedDate: Date
    public let onDateSelected: ((Date) -> Void)?

    @State private var days: [Date] = []

    public init(
        selectedDate: Binding<Date>,
        onDateSelected: ((Date) -> Void)? = nil
    ) {
        self._selectedDate = selectedDate
        self.onDateSelected = onDateSelected
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var calendar: Calendar {
        var cal = Calendar.current
        cal.firstWeekday = 2 // Monday start
        return cal
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                HStack(spacing: 6) {
                    Image(systemName: "calendar")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)

                    Text(monthYearString(from: selectedDate))
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                Spacer()

                if !calendar.isDateInToday(selectedDate) {
                    Button {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            let today = Date()
                            selectedDate = today
                            onDateSelected?(today)
                        }
                    } label: {
                        Text(loc.today)
                            .font(.system(size: 12, weight: .medium, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(LiquidGlassTheme.Colors.cyan.opacity(0.12))
                            .clipShape(Capsule())
                            .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.cyan.opacity(0.3), lineWidth: 0.8))
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    .transition(.opacity.combined(with: .scale))
                }
            }
            .padding(.horizontal, 20)

            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(days, id: \.self) { date in
                            let isSelected = calendar.isDate(date, inSameDayAs: selectedDate)
                            let isToday = calendar.isDateInToday(date)
                            let hasTransactions = dayHasTransactions(date)
                            let hasIncome = dayHasIncome(date)

                            Button {
                                HapticFeedback.selection()
                                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                    selectedDate = date
                                    onDateSelected?(date)
                                }
                            } label: {
                                VStack(spacing: 5) {
                                    Text(weekdayString(from: date))
                                        .font(.system(size: 11, weight: isSelected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(
                                            isSelected
                                                ? Color.white
                                                : (isToday ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                                        )

                                    Text(dayNumberString(from: date))
                                        .font(.system(size: 17, weight: isSelected ? .bold : .semibold, design: .rounded))
                                        .monospacedDigit()
                                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)

                                    Circle()
                                        .fill(
                                            isSelected
                                                ? Color.white
                                                : (hasIncome ? LiquidGlassTheme.Colors.emerald : (hasTransactions ? LiquidGlassTheme.Colors.cyan : Color.clear))
                                        )
                                        .frame(width: 4, height: 4)
                                }
                                .frame(width: 48, height: 68)
                                .background {
                                    if isSelected {
                                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                                            .fill(LiquidGlassTheme.Gradients.brandPrimary)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 18, style: .continuous)
                                                    .strokeBorder(Color.white.opacity(0.45), lineWidth: 1.0)
                                            )
                                            .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 8, x: 0, y: 3)
                                    } else {
                                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                                            .fill(.ultraThinMaterial)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 18, style: .continuous)
                                                    .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                            )
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 18, style: .continuous)
                                                    .strokeBorder(
                                                        isToday
                                                            ? LiquidGlassTheme.Colors.cyan.opacity(0.5)
                                                            : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                                        lineWidth: isToday ? 1.2 : 0.8
                                                    )
                                            )
                                    }
                                }
                                .scaleEffect(isSelected ? 1.04 : 1.0)
                                .animation(LiquidGlassTheme.Motion.springSnappy, value: isSelected)
                            }
                            .buttonStyle(PlainButtonStyle())
                            .id(date)
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 4)
                }
                .onAppear {
                    generateDays()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) {
                        proxy.scrollTo(selectedDate, anchor: .center)
                    }
                }
            }
        }
    }

    private func generateDays() {
        let today = calendar.startOfDay(for: Date())
        var generated: [Date] = []
        for offset in -21...7 {
            if let date = calendar.date(byAdding: .day, value: offset, to: today) {
                generated.append(date)
            }
        }
        self.days = generated
    }

    private func dayHasTransactions(_ date: Date) -> Bool {
        store.transactions.contains { calendar.isDate($0.date, inSameDayAs: date) }
    }

    private func dayHasIncome(_ date: Date) -> Bool {
        store.transactions.contains { $0.type == .income && calendar.isDate($0.date, inSameDayAs: date) }
    }

    private func weekdayString(from date: Date) -> String {
        let weekday = calendar.component(.weekday, from: date)
        switch appState.selectedLanguage {
        case .ru:
            let daysRu = ["Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"]
            return daysRu[(weekday - 1 + 7) % 7]
        case .kk:
            let daysKk = ["Жс", "Дс", "Сс", "Ср", "Бс", "Жм", "Сн"]
            return daysKk[(weekday - 1 + 7) % 7]
        case .en:
            let daysEn = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"]
            return daysEn[(weekday - 1 + 7) % 7]
        }
    }

    private func dayNumberString(from date: Date) -> String {
        "\(calendar.component(.day, from: date))"
    }

    private func monthYearString(from date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateFormat = "LLLL yyyy"
        return formatter.string(from: date).capitalized
    }
}
