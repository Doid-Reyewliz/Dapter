//
//  SubscriptionCalendarAndCooldownViews.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Subscription Calendar (monthly grid + 7-day bill radar + RecurringRule CRUD + presets)
//  and Impulse Cooldown (48h+ live countdown timer + Saved/Purchased actions + total saved banner).
//

import SwiftUI

// MARK: - Subscription Calendar Section View
public struct SubscriptionCalendarSectionView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var displayedYear: Int = Calendar.current.component(.year, from: Date())
    @State private var displayedMonth: Int = Calendar.current.component(.month, from: Date()) // 1...12
    @State private var selectedDay: Int? = Calendar.current.component(.day, from: Date())
    @State private var showingAddRuleSheet: Bool = false

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var projection: MonthCalendarProjection {
        SubscriptionCalendarEngine.projectMonth(
            year: displayedYear,
            month: displayedMonth,
            recurringRules: store.recurringRules,
            debts: store.debts,
            transactions: store.transactions,
            defaultCurrency: primaryCurrency,
            subcategories: store.subcategories,
            language: appState.selectedLanguage
        )
    }

    private var upcomingBills: [CalendarBillEvent] {
        SubscriptionCalendarEngine.getUpcomingBills(
            recurringRules: store.recurringRules,
            debts: store.debts,
            defaultCurrency: primaryCurrency,
            horizonDays: 7,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        let proj = projection
        VStack(spacing: 16) {
            // 1. Monthly Summary & 7-Day Radar
            LiquidGlassCard(
                title: loc.upcomingBills7Days,
                subtitle: monthDisplayLabel,
                icon: "calendar.badge.clock",
                iconColor: LiquidGlassTheme.Colors.cyan,
                actionTitle: loc.addRecurringRule,
                onAction: { showingAddRuleSheet = true }
            ) {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 10) {
                        summaryMiniTile(
                            title: plannedMonthLabel,
                            value: isHidden ? "••••" : CurrencyService.shared.format(amount: proj.totalMonthlyPlanned, currency: primaryCurrency, maximumFractionDigits: 0),
                            color: LiquidGlassTheme.Colors.cyan
                        )
                        summaryMiniTile(
                            title: loc.remaining,
                            value: isHidden ? "••••" : CurrencyService.shared.format(amount: proj.upcomingRemainingThisMonth, currency: primaryCurrency, maximumFractionDigits: 0),
                            color: LiquidGlassTheme.Colors.amber
                        )
                    }

                    if upcomingBills.isEmpty {
                        Text(loc.noActivityYet)
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    } else {
                        ForEach(upcomingBills) { bill in
                            billRow(bill)
                        }
                    }
                }
            }

            // 2. Interactive Monthly Calendar Grid
            LiquidGlassCard(
                title: loc.subscriptionCalendarTitle,
                subtitle: monthDisplayLabel,
                icon: "calendar",
                iconColor: LiquidGlassTheme.Colors.purple
            ) {
                VStack(spacing: 12) {
                    HStack {
                        Button { shiftMonth(by: -1) } label: {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 14, weight: .bold))
                                .padding(8)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(Circle())
                        }
                        Spacer()
                        Text(monthDisplayLabel)
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { shiftMonth(by: 1) } label: {
                            Image(systemName: "chevron.right")
                                .font(.system(size: 14, weight: .bold))
                                .padding(8)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(Circle())
                        }
                    }

                    // Weekday headers (Mon..Sun)
                    HStack(spacing: 4) {
                        ForEach(weekdayHeaders, id: \.self) { label in
                            Text(label)
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                .frame(maxWidth: .infinity)
                        }
                    }

                    // Calendar Days Grid
                    let columns = Array(repeating: GridItem(.flexible(), spacing: 4), count: 7)
                    LazyVGrid(columns: columns, spacing: 6) {
                        ForEach(0..<proj.firstDayOfWeekOffset, id: \.self) { idx in
                            Color.clear
                                .frame(height: 36)
                                .id("pad_\(idx)")
                        }

                        ForEach(1...proj.daysInMonth, id: \.self) { day in
                            let events = proj.eventsByDay[day] ?? []
                            let isSelected = selectedDay == day
                            Button {
                                HapticFeedback.selection()
                                selectedDay = isSelected ? nil : day
                            } label: {
                                VStack(spacing: 3) {
                                    Text("\(day)")
                                        .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)

                                    HStack(spacing: 2) {
                                        ForEach(events.prefix(3)) { ev in
                                            Circle()
                                                .fill(eventColor(ev.source))
                                                .frame(width: 4, height: 4)
                                        }
                                    }
                                    .frame(height: 5)
                                }
                                .frame(maxWidth: .infinity)
                                .frame(height: 38)
                                .background(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .fill(isSelected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                )
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    if let day = selectedDay, let dayEvents = proj.eventsByDay[day], !dayEvents.isEmpty {
                        VStack(spacing: 8) {
                            ForEach(dayEvents) { ev in
                                billRow(ev)
                            }
                        }
                        .padding(.top, 4)
                    }
                }
            }

            // 3. Configured Recurring Rules
            LiquidGlassCard(
                title: loc.recurringRulesTitle,
                icon: "repeat.circle.fill",
                iconColor: LiquidGlassTheme.Colors.indigo,
                actionTitle: loc.addRecurringRule,
                onAction: { showingAddRuleSheet = true }
            ) {
                if store.recurringRules.isEmpty {
                    Text(loc.noActivityYet)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                } else {
                    VStack(spacing: 8) {
                        ForEach(store.recurringRules) { rule in
                            HStack(spacing: 12) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(rule.title)
                                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    Text("\(rule.frequency.localizedName(for: appState.selectedLanguage)) • \(formatShortDate(rule.nextDueDate))")
                                        .font(.system(size: 11))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                }
                                Spacer()
                                Text(isHidden ? "••••" : CurrencyService.shared.format(amount: rule.amount, currency: primaryCurrency, maximumFractionDigits: 0))
                                    .font(.system(size: 14, weight: .bold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Button {
                                    HapticFeedback.medium()
                                    store.deleteRecurringRule(id: rule.id)
                                } label: {
                                    Image(systemName: "trash")
                                        .font(.system(size: 13))
                                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                }
                            }
                            .padding(10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showingAddRuleSheet) {
            AddRecurringRuleSheet()
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
        }
    }

    private func billRow(_ bill: CalendarBillEvent) -> some View {
        let color = eventColor(bill.source)
        let daysDelta = SubscriptionCalendarEngine.daysUntil(bill.dueDate)
        return HStack(spacing: 10) {
            Circle().fill(color).frame(width: 8, height: 8)
            VStack(alignment: .leading, spacing: 2) {
                Text(bill.title)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Text(daysDelta >= 0 ? "\(bill.dayOfMonth) • \(loc.formatDaysDelta(daysDelta))" : "\(bill.dayOfMonth)")
                    .font(.system(size: 11))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            Spacer()
            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: bill.amount, currency: bill.currency, maximumFractionDigits: 0))
                .font(.system(size: 13, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(bill.isPaidOrElapsed ? LiquidGlassTheme.Colors.textTertiary : color)
        }
        .padding(10)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func summaryMiniTile(title: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.system(size: 11))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            Text(value)
                .font(.system(size: 15, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func eventColor(_ source: CalendarBillSource) -> Color {
        switch source {
        case .recurringRule: return LiquidGlassTheme.Colors.indigo
        case .detectedSubscription: return LiquidGlassTheme.Colors.purple
        case .debtDue: return LiquidGlassTheme.Colors.amber
        }
    }

    private func shiftMonth(by delta: Int) {
        var m = displayedMonth + delta
        var y = displayedYear
        while m > 12 { m -= 12; y += 1 }
        while m < 1 { m += 12; y -= 1 }
        displayedMonth = m
        displayedYear = y
        selectedDay = nil
    }

    private var monthDisplayLabel: String {
        var comps = DateComponents()
        comps.year = displayedYear
        comps.month = displayedMonth
        comps.day = 1
        let date = Calendar.current.date(from: comps) ?? Date()
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateFormat = "LLLL yyyy"
        return formatter.string(from: date).capitalized
    }

    private var weekdayHeaders: [String] {
        switch appState.selectedLanguage {
        case .ru: return ["Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"]
        case .kk: return ["Дс", "Сс", "Ср", "Бс", "Жм", "Сн", "Жс"]
        case .en: return ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]
        }
    }

    private var plannedMonthLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "План на месяц"
        case .kk: return "Айлық жоспар"
        case .en: return "Planned"
        }
    }

    private func formatShortDate(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateStyle = .short
        return formatter.string(from: date)
    }
}

// MARK: - Add Recurring Rule Sheet
private struct AddRecurringRuleSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var title: String = ""
    @State private var amountString: String = ""
    @State private var frequency: RecurringFrequency = .monthly
    @State private var nextDueDate: Date = Date()
    @State private var selectedCategoryId: UUID = FinancialCategory.idEntertainment
    @State private var selectedAccountId: UUID? = nil
    @State private var isAutoRecord: Bool = false

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                LiquidMeshBackground().ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 16) {
                        // Presets
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(SubscriptionCalendarEngine.presets) { preset in
                                    let localizedTitle = preset.localizedTitle(for: appState.selectedLanguage)
                                    LiquidGlassPill(title: localizedTitle, isSelected: title == localizedTitle || title == preset.title, accentColor: LiquidGlassTheme.Colors.purple) {
                                        title = localizedTitle
                                        amountString = "\(Int(preset.suggestedAmountKzt))"
                                        frequency = preset.frequency
                                    }
                                }
                            }
                        }

                        TextField(loc.title, text: $title)
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        TextField(loc.amount, text: $amountString)
                            .dapterDecimalPad()
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        Picker(loc.frequencyLabel, selection: $frequency) {
                            ForEach(RecurringFrequency.allCases) { freq in
                                Text(freq.localizedName(for: appState.selectedLanguage)).tag(freq)
                            }
                        }
                        .pickerStyle(.segmented)

                        DatePicker(loc.nextDueDateLabel, selection: $nextDueDate, displayedComponents: .date)
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        Toggle(loc.autoRecordLabel, isOn: $isAutoRecord)
                            .tint(LiquidGlassTheme.Colors.cyan)
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        LiquidGlassButton(title: loc.save, icon: "checkmark", style: .primary()) {
                            let amt = Double(amountString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
                            let accId = selectedAccountId ?? store.accounts.first?.id ?? UUID()
                            if !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && amt > 0 {
                                store.addRecurringRule(
                                    RecurringRule(
                                        accountId: accId,
                                        title: title.trimmingCharacters(in: .whitespacesAndNewlines),
                                        amount: amt,
                                        frequency: frequency,
                                        nextDueDate: nextDueDate,
                                        categoryId: selectedCategoryId,
                                        isAutoRecord: isAutoRecord
                                    )
                                )
                                HapticFeedback.success()
                                dismiss()
                            }
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle(loc.addRecurringRule)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(loc.cancel) { dismiss() }
                }
            }
        }
    }
}

// MARK: - Impulse Cooldown Section View
public struct ImpulseCooldownSectionView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var showingAddCooldownSheet: Bool = false

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    public var body: some View {
        let pendingItems = store.impulseCooldowns.filter { $0.status == .pending }
        let resolvedItems = store.impulseCooldowns.filter { $0.status != .pending }

        VStack(spacing: 16) {
            // Total Saved Banner
            LiquidGlassCard(
                title: loc.impulseSavedTotal,
                subtitle: loc.impulseCooldownDesc,
                icon: "snowflake",
                iconColor: LiquidGlassTheme.Colors.cyan,
                actionTitle: loc.addImpulseCooldown,
                onAction: { showingAddCooldownSheet = true },
                accentColor: LiquidGlassTheme.Colors.emerald
            ) {
                Text(isHidden ? "••••" : CurrencyService.shared.format(amount: store.userProfile.totalImpulseSaved, currency: primaryCurrency, maximumFractionDigits: 0))
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }

            if pendingItems.isEmpty && resolvedItems.isEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "timer")
                        .font(.system(size: 36))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    Text(loc.impulseCooldownDesc)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .multilineTextAlignment(.center)
                    LiquidGlassButton(title: loc.addImpulseCooldown, icon: "plus", style: .primary(), isFullWidth: false) {
                        showingAddCooldownSheet = true
                    }
                }
                .padding(28)
                .frame(maxWidth: .infinity)
                .liquidGlass(cornerRadius: 22)
            } else {
                TimelineView(.periodic(from: .now, by: 1.0)) { context in
                    VStack(spacing: 12) {
                        ForEach(pendingItems) { item in
                            cooldownPendingCard(item, now: context.date)
                        }
                    }
                }

                if !resolvedItems.isEmpty {
                    VStack(spacing: 8) {
                        ForEach(resolvedItems) { item in
                            HStack {
                                Image(systemName: item.status == .saved ? "checkmark.circle.fill" : "bag.fill")
                                    .foregroundStyle(item.status == .saved ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textTertiary)
                                Text(item.title)
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Spacer()
                                Text(isHidden ? "••••" : CurrencyService.shared.format(amount: item.targetAmount, currency: item.currency, maximumFractionDigits: 0))
                                    .font(.system(size: 13, weight: .bold, design: .rounded))
                                    .foregroundStyle(item.status == .saved ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textSecondary)
                            }
                            .padding(12)
                            .liquidGlass(cornerRadius: 16)
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showingAddCooldownSheet) {
            AddImpulseCooldownSheet()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
        }
    }

    private func cooldownPendingCard(_ item: ImpulseCooldown, now: Date) -> some View {
        let remaining = max(0.0, item.expiresAt.timeIntervalSince(now))
        let totalSecs = Int(remaining)
        let hours = totalSecs / 3600
        let mins = (totalSecs % 3600) / 60
        let secs = totalSecs % 60
        let countdownText = remaining <= 0 ? loc.impulseExpired : String(format: "%02d:%02d:%02d", hours, mins, secs)

        return LiquidGlassCard(cornerRadius: 20, accentColor: LiquidGlassTheme.Colors.amber) {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.title)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: item.targetAmount, currency: item.currency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                    }
                    Spacer()
                    Text(countdownText)
                        .font(.system(size: 15, weight: .bold, design: .monospaced))
                        .foregroundStyle(remaining <= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.cyan)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(Capsule())
                }

                HStack(spacing: 10) {
                    Button {
                        HapticFeedback.success()
                        store.markImpulseSaved(id: item.id)
                    } label: {
                        Text(loc.impulseSavedAction)
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(LiquidGlassTheme.Colors.emerald)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    Button {
                        HapticFeedback.light()
                        store.markImpulsePurchased(id: item.id)
                    } label: {
                        Text(loc.impulsePurchasedAction)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
        }
    }
}

// MARK: - Add Impulse Cooldown Sheet
private struct AddImpulseCooldownSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var title: String = ""
    @State private var amountString: String = ""
    @State private var durationHours: Int = 48
    @State private var note: String = ""

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                LiquidMeshBackground().ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 16) {
                        TextField(loc.title, text: $title)
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        TextField(loc.amount, text: $amountString)
                            .dapterDecimalPad()
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        Picker(loc.cooldownDurationLabel, selection: $durationHours) {
                            Text(loc.formatCooldownDuration(hours: 24)).tag(24)
                            Text(loc.formatCooldownDuration(hours: 48)).tag(48)
                            Text(loc.formatCooldownDuration(hours: 72)).tag(72)
                            Text(loc.formatCooldownDuration(hours: 168)).tag(168)
                        }
                        .pickerStyle(.segmented)

                        TextField(loc.note, text: $note)
                            .padding(14)
                            .liquidGlass(cornerRadius: 16)

                        LiquidGlassButton(title: loc.save, icon: "snowflake", style: .primary()) {
                            let amt = Double(amountString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
                            if !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && amt > 0 {
                                store.addImpulseCooldown(
                                    ImpulseCooldown(
                                        title: title.trimmingCharacters(in: .whitespacesAndNewlines),
                                        targetAmount: amt,
                                        currency: store.userProfile.primaryCurrency,
                                        durationHours: durationHours,
                                        note: note
                                    )
                                )
                                HapticFeedback.success()
                                dismiss()
                            }
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle(loc.addImpulseCooldown)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(loc.cancel) { dismiss() }
                }
            }
        }
    }
}
