//
//  BudgetsAndGoalsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Unified Budgets, Goals, Subscription Calendar, and Impulse Cooldown screen
//  with rollover-aware limits, honest 0% progress bars, cross-platform numeric input,
//  and tri-lingual EN/RU/KK localization.
//

import SwiftUI

public enum BudgetSectionTab: Int, CaseIterable, Identifiable {
    case budgets = 0
    case goals = 1
    case calendar = 2
    case cooldown = 3

    public var id: Int { rawValue }

    public func title(lang: AppLanguage) -> String {
        switch (self, lang) {
        case (.budgets, .ru): return "Бюджеты"
        case (.budgets, .kk): return "Бюджеттер"
        case (.budgets, .en): return "Budgets"
        case (.goals, .ru): return "Цели"
        case (.goals, .kk): return "Мақсаттар"
        case (.goals, .en): return "Goals"
        case (.calendar, .ru): return "Платежи"
        case (.calendar, .kk): return "Төлемдер"
        case (.calendar, .en): return "Bills"
        case (.cooldown, .ru): return "Пауза"
        case (.cooldown, .kk): return "Үзіліс"
        case (.cooldown, .en): return "Cooldown"
        }
    }
}

public struct BudgetsAndGoalsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var selectedSection: BudgetSectionTab = .budgets
    @State private var activeGoalForContribution: FinancialGoal? = nil
    @State private var showingAddBudgetSheet: Bool = false
    @State private var editingBudget: CategoryBudget? = nil
    @State private var showingAddGoalSheet: Bool = false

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
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                segmentedToggleBar
                    .padding(.horizontal, 20)

                switch selectedSection {
                case .budgets:
                    budgetsSection
                        .padding(.horizontal, 20)
                case .goals:
                    goalsSection
                        .padding(.horizontal, 20)
                case .calendar:
                    SubscriptionCalendarSectionView()
                        .padding(.horizontal, 20)
                case .cooldown:
                    ImpulseCooldownSectionView()
                        .padding(.horizontal, 20)
                }

                Spacer().frame(height: 84)
            }
        }
        .sheet(item: $activeGoalForContribution) { goal in
            GoalContributionSheet(goal: goal)
                .presentationDetents([.fraction(0.60), .medium])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $showingAddBudgetSheet) {
            AddBudgetSheet()
                .presentationDetents([.fraction(0.70), .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $editingBudget) { budget in
            AddBudgetSheet(existingBudget: budget)
                .presentationDetents([.fraction(0.70), .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $showingAddGoalSheet) {
            AddGoalSheet()
                .presentationDetents([.fraction(0.70), .medium])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
    }

    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navBudgets)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(headerSubtitle)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            if selectedSection == .budgets || selectedSection == .goals {
                Button {
                    HapticFeedback.light()
                    if selectedSection == .budgets {
                        showingAddBudgetSheet = true
                    } else {
                        showingAddGoalSheet = true
                    }
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(Color.white)
                        .frame(width: 36, height: 36)
                        .background(LiquidGlassTheme.Gradients.brandPrimary)
                        .clipShape(Circle())
                        .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            }

            DapterHeaderUtilityButtons()
        }
    }

    // MARK: - 2. Segmented Toggle
    private var segmentedToggleBar: some View {
        HStack(spacing: 4) {
            ForEach(BudgetSectionTab.allCases) { tab in
                let isSelected = selectedSection == tab
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        selectedSection = tab
                    }
                } label: {
                    Text(tab.title(lang: appState.selectedLanguage))
                        .font(.system(size: 12, weight: isSelected ? .bold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 38)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(LiquidGlassTheme.Gradients.brandPrimary)
                                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                            }
                        }
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(4)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
    }

    // MARK: - 3. Budgets Section View
    private var budgetsSection: some View {
        VStack(spacing: 16) {
            overallBudgetHeroCard

            HStack {
                Text(loc.budgetsTitle)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Spacer()

                Text("\(store.budgets.count)")
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(LiquidGlassTheme.Colors.cyan.opacity(0.12))
                    .clipShape(Capsule())
            }
            .padding(.top, 4)

            if store.budgets.isEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "target")
                        .font(.system(size: 36))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    Text(noBudgetsMessage)
                        .font(.system(size: 14))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    LiquidGlassButton(title: loc.addBudget, icon: "plus", style: .primary(), isFullWidth: false) {
                        showingAddBudgetSheet = true
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 32)
                .liquidGlass(cornerRadius: 20)
            } else {
                VStack(spacing: 10) {
                    ForEach(store.budgets) { budget in
                        BudgetGlassRow(budget: budget) {
                            editingBudget = budget
                        }
                    }
                }
            }
        }
    }

    private var overallBudgetHeroCard: some View {
        let totalLimit = store.budgets.reduce(0.0) { MoneyMath.add($0, $1.effectiveLimit) }
        let totalSpent = store.budgets.reduce(0.0) { MoneyMath.add($0, $1.spentAmount) }
        let ratio = totalLimit > 0 ? CGFloat(min(max(totalSpent / totalLimit, 0.0), 1.0)) : 0.0
        let percentage = totalLimit > 0 ? Int((totalSpent / totalLimit * 100).rounded()) : 0

        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(loc.monthlyLimit)
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    let spentFmt = isHidden ? "••••" : CurrencyService.shared.format(amount: totalSpent, currency: primaryCurrency, maximumFractionDigits: 0)
                    let limitFmt = isHidden ? "••••" : CurrencyService.shared.format(amount: totalLimit, currency: primaryCurrency, maximumFractionDigits: 0)
                    Text("\(spentFmt) / \(limitFmt)")
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                Spacer()

                Text("\(percentage)%")
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(percentage >= 85 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background((percentage >= 85 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.cyan).opacity(0.14))
                    .clipShape(Capsule())
            }

            // Honest 0% Progress Bar (no fake filled bar when ratio == 0)
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                        .frame(height: 10)

                    if ratio > 0 {
                        Capsule()
                            .fill(
                                LinearGradient(
                                    colors: [LiquidGlassTheme.Colors.cyan, percentage >= 85 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.emerald],
                                    startPoint: .leading,
                                    endPoint: .trailing
                                )
                            )
                            .frame(width: proxy.size.width * ratio, height: 10)
                    }
                }
            }
            .frame(height: 10)

            HStack {
                let rem = max(MoneyMath.subtract(totalLimit, totalSpent), 0.0)
                let remFmt = isHidden ? "••••" : CurrencyService.shared.format(amount: rem, currency: primaryCurrency, maximumFractionDigits: 0)
                Text("\(loc.remaining): \(remFmt)")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                Spacer()

                Image(systemName: "shield.checkered")
                    .font(.system(size: 12))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }
        }
        .padding(18)
        .liquidGlass(cornerRadius: 22)
    }

    // MARK: - 4. Goals Section View
    private var goalsSection: some View {
        let totalSaved = store.goals.reduce(0.0) { MoneyMath.add($0, $1.currentAmount) }
        let totalTarget = store.goals.reduce(0.0) { MoneyMath.add($0, $1.targetAmount) }

        return VStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.currentSaved)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: totalSaved, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 26, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }

                    Spacer()

                    VStack(alignment: .trailing, spacing: 2) {
                        Text(loc.targetAmount)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)

                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: totalTarget, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
            }
            .padding(18)
            .liquidGlass(cornerRadius: 22)

            if store.goals.isEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "star.circle")
                        .font(.system(size: 36))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    Text(loc.noActivityYet)
                        .font(.system(size: 14))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    LiquidGlassButton(title: loc.addGoal, icon: "plus", style: .primary(), isFullWidth: false) {
                        showingAddGoalSheet = true
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 32)
                .liquidGlass(cornerRadius: 20)
            } else {
                VStack(spacing: 14) {
                    ForEach(store.goals) { goal in
                        GoalGlassCard(goal: goal) {
                            activeGoalForContribution = goal
                        }
                    }
                }
            }
        }
    }

    private var headerSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Лимиты, цели, подписки и анти-импульс"
        case .kk: return "Шектеулер, мақсаттар, жазылымдар"
        case .en: return "Limits, goals, recurring bills & cooldown"
        }
    }

    private var noBudgetsMessage: String {
        switch appState.selectedLanguage {
        case .ru: return "Бюджеты пока не настроены"
        case .kk: return "Бюджеттер әлі орнатылмаған"
        case .en: return "No budgets set yet"
        }
    }
}

// MARK: - Goal Contribution Sheet Modal
private struct GoalContributionSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let goal: FinancialGoal
    @State private var amountString: String = "20000"
    @State private var selectedAccountId: UUID?

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var numericAmount: Double {
        Double(amountString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(spacing: 20) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.contribute)
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text(goal.title)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }

                    Spacer()

                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)

                HStack {
                    Text("+")
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)

                    TextField("0", text: $amountString)
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .dapterNumberPad()
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    Text(CurrencyService.shared.symbol(for: goal.currency))
                        .font(.system(size: 26, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)

                VStack(alignment: .leading, spacing: 8) {
                    Text(loc.account)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .padding(.horizontal, 20)

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                let isSelected = (selectedAccountId ?? store.accounts.first?.id) == acc.id
                                Button {
                                    HapticFeedback.selection()
                                    selectedAccountId = acc.id
                                } label: {
                                    HStack(spacing: 6) {
                                        Circle().fill(Color(hex: acc.colorHex)).frame(width: 8, height: 8)
                                        Text(acc.name)
                                            .font(.system(size: 12, weight: isSelected ? .bold : .medium))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(isSelected ? LiquidGlassTheme.Colors.glassFillActive : LiquidGlassTheme.Colors.glassFillSubtle))
                                    .overlay(Capsule().strokeBorder(isSelected ? Color(hex: acc.colorHex) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 1))
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                    }
                }

                LiquidGlassButton(
                    title: "\(loc.contribute) \(CurrencyService.shared.format(amount: numericAmount, currency: goal.currency, maximumFractionDigits: 0))",
                    icon: "arrow.down.circle.fill",
                    style: .primary(gradient: LiquidGlassTheme.Gradients.positiveMesh),
                    isFullWidth: true
                ) {
                    if numericAmount > 0 {
                        store.contributeToGoal(id: goal.id, amount: numericAmount, fromAccountId: selectedAccountId ?? store.accounts.first?.id)
                        HapticFeedback.success()
                        dismiss()
                    }
                }
                .padding(.horizontal, 20)

                Spacer()
            }
        }
    }
}

// MARK: - Add Budget Sheet
private struct AddBudgetSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let existingBudget: CategoryBudget?
    @State private var selectedCategoryId: UUID?
    @State private var limitString: String
    @State private var rolloverString: String

    init(existingBudget: CategoryBudget? = nil) {
        self.existingBudget = existingBudget
        self._selectedCategoryId = State(initialValue: existingBudget?.categoryId)
        let posix = Locale(identifier: "en_US_POSIX")
        self._limitString = State(
            initialValue: existingBudget.map { String(format: "%.0f", locale: posix, $0.monthlyLimit) } ?? "50000"
        )
        self._rolloverString = State(
            initialValue: existingBudget.map { String(format: "%.0f", locale: posix, $0.rolloverAmount) } ?? "0"
        )
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()

            VStack(spacing: 18) {
                HStack {
                    Text(loc.addBudget)
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)

                HStack {
                    TextField("50 000", text: $limitString)
                        .font(.system(size: 30, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .dapterNumberPad()
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Text(CurrencyService.shared.symbol(for: store.userProfile.primaryCurrency))
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)

                HStack {
                    Text(rolloverFieldLabel)
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    TextField("0", text: $rolloverString)
                        .font(.system(size: 16, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .dapterNumberPad()
                        .multilineTextAlignment(.trailing)
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 16)
                .padding(.horizontal, 20)

                VStack(alignment: .leading, spacing: 8) {
                    Text(loc.category)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .padding(.horizontal, 20)

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.categories.filter { $0.type == .expense }) { cat in
                                let isSelected = (selectedCategoryId ?? store.categories.first?.id) == cat.id
                                Button {
                                    HapticFeedback.selection()
                                    selectedCategoryId = cat.id
                                } label: {
                                    HStack(spacing: 6) {
                                        Image(systemName: cat.icon).font(.system(size: 12))
                                            .foregroundStyle(Color(hex: cat.colorHex))
                                        Text(loc.localizeCategory(cat.name))
                                            .font(.system(size: 12, weight: isSelected ? .bold : .medium))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(isSelected ? LiquidGlassTheme.Colors.glassFillActive : LiquidGlassTheme.Colors.glassFillSubtle))
                                    .overlay(Capsule().strokeBorder(isSelected ? Color(hex: cat.colorHex) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 1))
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                    }
                }

                LiquidGlassButton(
                    title: loc.save,
                    icon: "checkmark",
                    style: .primary()
                ) {
                    if let catId = selectedCategoryId ?? store.categories.first?.id,
                       let limit = Double(limitString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) {
                        let rollover = Double(rolloverString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
                        let budget = CategoryBudget(
                            id: existingBudget?.id ?? UUID(),
                            categoryId: catId,
                            monthlyLimit: limit,
                            rolloverAmount: rollover,
                            spentAmount: existingBudget?.spentAmount ?? 0.0,
                            alertThreshold: existingBudget?.alertThreshold ?? 0.85,
                            monthKey: existingBudget?.monthKey ?? CategoryBudget.currentMonthKey()
                        )
                        store.setBudget(budget)
                        HapticFeedback.success()
                        dismiss()
                    }
                }
                .padding(.horizontal, 20)

                Spacer()
            }
        }
    }

    private var rolloverFieldLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Перенос остатка (+)"
        case .kk: return "Қалдықты көшіру (+)"
        case .en: return "Rollover (+)"
        }
    }
}

// MARK: - Add Goal Sheet
private struct AddGoalSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var goalTitle: String = ""
    @State private var targetString: String = "500000"

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()

            VStack(spacing: 20) {
                HStack {
                    Text(loc.addGoal)
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)

                TextField(loc.title, text: $goalTitle)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .padding(14)
                    .liquidGlass(cornerRadius: 16)
                    .padding(.horizontal, 20)

                HStack {
                    TextField("500 000", text: $targetString)
                        .font(.system(size: 30, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .dapterNumberPad()
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Text(CurrencyService.shared.symbol(for: store.userProfile.primaryCurrency))
                        .font(.system(size: 24, weight: .bold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)

                LiquidGlassButton(
                    title: loc.save,
                    icon: "star.fill",
                    style: .primary(gradient: LiquidGlassTheme.Gradients.brandPrimary)
                ) {
                    let trimmed = goalTitle.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty, let target = Double(targetString.replacingOccurrences(of: " ", with: "")) {
                        let newGoal = FinancialGoal(
                            title: trimmed,
                            targetAmount: target,
                            currentAmount: 0.0,
                            currency: store.userProfile.primaryCurrency
                        )
                        store.addGoal(newGoal)
                        HapticFeedback.success()
                        dismiss()
                    }
                }
                .padding(.horizontal, 20)

                Spacer()
            }
        }
    }
}
