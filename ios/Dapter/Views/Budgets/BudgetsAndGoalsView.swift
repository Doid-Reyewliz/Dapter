//
//  BudgetsAndGoalsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Unified Budgets and Financial Goals screen featuring a segmented liquid toggle,
//  Category budget trackers with 85% warning threshold glow, Bento Goals grid,
//  and an integrated rapid goal contribution modal sheet.
//

import SwiftUI

public enum BudgetSectionTab: Int, CaseIterable, Identifiable {
    case budgets = 0
    case goals = 1
    
    public var id: Int { rawValue }
    
    public func title(lang: AppLanguage) -> String {
        switch lang {
        case .ru: return self == .budgets ? "Бюджеты" : "Копилка и Цели"
        case .kk: return self == .budgets ? "Бюджеттер" : "Қоржын және Мақсаттар"
        case .en: return self == .budgets ? "Budgets" : "Piggy Bank & Goals"
        }
    }
}

public struct BudgetsAndGoalsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var selectedSection: BudgetSectionTab = .budgets
    @State private var activeGoalForContribution: FinancialGoal? = nil
    @State private var showingAddBudgetSheet: Bool = false
    @State private var showingAddGoalSheet: Bool = false
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // 1. Screen Header
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
                
                // 2. Segmented Liquid Toggle ("Бюджеты" vs "Копилка")
                segmentedToggleBar
                    .padding(.horizontal, 20)
                
                // 3. Tab Content
                if selectedSection == .budgets {
                    budgetsSection
                        .padding(.horizontal, 20)
                } else {
                    goalsSection
                        .padding(.horizontal, 20)
                }
                
                // Bottom spacing for tab bar dock
                Spacer().frame(height: 80)
            }
        }
        .sheet(item: $activeGoalForContribution) { goal in
            GoalContributionSheet(goal: goal)
                .presentationDetents([.fraction(0.55), .medium])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $showingAddBudgetSheet) {
            AddBudgetSheet()
                .presentationDetents([.fraction(0.65), .medium])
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
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navBudgets)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                
                Text(appState.selectedLanguage == .ru ? "Контроль лимитов и сбережения" : "Spending Limits & Wealth Goals")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            
            Spacer()
            
            // Add Button (Contextual)
            Button(action: {
                HapticFeedback.light()
                if selectedSection == .budgets {
                    showingAddBudgetSheet = true
                } else {
                    showingAddGoalSheet = true
                }
            }) {
                Image(systemName: "plus")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundStyle(Color.white)
                    .padding(12)
                    .background(
                        LinearGradient(
                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.35), lineWidth: 1.0))
                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.40), radius: 8, x: 0, y: 3)
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
        }
    }
    
    // MARK: - 2. Segmented Toggle
    private var segmentedToggleBar: some View {
        HStack(spacing: 4) {
            ForEach(BudgetSectionTab.allCases) { tab in
                let isSelected = selectedSection == tab
                
                Button(action: {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        selectedSection = tab
                    }
                }) {
                    Text(tab.title(lang: appState.selectedLanguage))
                        .font(.system(size: 14, weight: isSelected ? .bold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 40)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(
                                        LinearGradient(
                                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                                            startPoint: .topLeading,
                                            endPoint: .bottomTrailing
                                        )
                                    )
                                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                            }
                        }
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(4)
        .background(Color.white.opacity(0.05))
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(Color.white.opacity(0.12), lineWidth: 0.8))
    }
    
    // MARK: - 3. Budgets Section View
    private var budgetsSection: some View {
        VStack(spacing: 16) {
            // Overall Monthly Budget Hero Card
            overallBudgetHeroCard
            
            // Category Budget Rows Header
            HStack {
                Text(loc.budgetsTitle)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                
                Spacer()
                
                Text("\(store.budgets.count) " + (appState.selectedLanguage == .ru ? "категорий" : "categories"))
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .padding(.top, 4)
            
            // Category Rows
            if store.budgets.isEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "target")
                        .font(.system(size: 36))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    Text(appState.selectedLanguage == .ru ? "Бюджеты пока не настроены" : "No budgets set yet")
                        .font(.system(size: 14))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 36)
                .liquidGlass(cornerRadius: 20)
            } else {
                VStack(spacing: 10) {
                    ForEach(store.budgets) { budget in
                        BudgetGlassRow(budget: budget) {
                            showingAddBudgetSheet = true
                        }
                    }
                }
            }
        }
    }
    
    // Overall Budget Hero Card
    private var overallBudgetHeroCard: some View {
        let totalLimit = store.budgets.reduce(0.0) { $0 + $1.monthlyLimit }
        let totalSpent = store.budgets.reduce(0.0) { $0 + $1.spentAmount }
        let ratio = totalLimit > 0 ? CGFloat(min(totalSpent / totalLimit, 1.0)) : 0.0
        let percentage = totalLimit > 0 ? Int((totalSpent / totalLimit * 100).rounded()) : 0
        
        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(appState.selectedLanguage == .ru ? "Общий месячный лимит" : "Total Monthly Limit")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    
                    Text(CurrencyService.shared.format(amount: totalSpent, currency: "KZT") + " / " + CurrencyService.shared.format(amount: totalLimit, currency: "KZT"))
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(Color.white)
                }
                
                Spacer()
                
                Text("\(percentage)%")
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(percentage >= 85 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(percentage >= 85 ? LiquidGlassTheme.Colors.amber.opacity(0.15) : LiquidGlassTheme.Colors.cyan.opacity(0.15))
                    .clipShape(Capsule())
            }
            
            // Progress Bar
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(Color.white.opacity(0.08))
                        .frame(height: 10)
                    
                    Capsule()
                        .fill(
                            LinearGradient(
                                colors: [LiquidGlassTheme.Colors.cyan, percentage >= 85 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.emerald],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                        )
                        .frame(width: max(proxy.size.width * ratio, 8.0), height: 10)
                        .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.4), radius: 6, x: 0, y: 1)
                }
            }
            .frame(height: 10)
            
            HStack {
                Text(appState.selectedLanguage == .ru ? "Осталось на месяц: \(CurrencyService.shared.format(amount: max(totalLimit - totalSpent, 0), currency: "KZT"))" : "Remaining: \(CurrencyService.shared.format(amount: max(totalLimit - totalSpent, 0), currency: "KZT"))")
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
        VStack(spacing: 16) {
            // Goals Total Summary Hero
            let totalSaved = store.goals.reduce(0.0) { $0 + $1.currentAmount }
            let totalTarget = store.goals.reduce(0.0) { $0 + $1.targetAmount }
            
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Всего накоплено в копилках" : "Total Saved in Goals")
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(CurrencyService.shared.format(amount: totalSaved, currency: "KZT"))
                            .font(.system(size: 26, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(
                                LinearGradient(
                                    colors: [LiquidGlassTheme.Colors.emerald, LiquidGlassTheme.Colors.cyan],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                )
                            )
                    }
                    
                    Spacer()
                    
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Цель" : "Target")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        
                        Text(CurrencyService.shared.format(amount: totalTarget, currency: "KZT"))
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
            }
            .padding(18)
            .liquidGlass(cornerRadius: 22)
            
            // Bento Grid of Goals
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

// MARK: - Goal Contribution Sheet Modal
private struct GoalContributionSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    
    let goal: FinancialGoal
    @State private var amountString: String = "20000"
    @State private var selectedAccountId: UUID?
    
    private var numericAmount: Double {
        Double(amountString.replacingOccurrences(of: " ", with: "")) ?? 0.0
    }
    
    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()
            
            VStack(spacing: 20) {
                // Header
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Пополнить копилку" : "Contribute to Goal")
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                        
                        Text(goal.title)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }
                    
                    Spacer()
                    
                    Button(action: { dismiss() }) {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)
                
                // Amount Input
                HStack {
                    Text("+")
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    
                    TextField("0", text: $amountString)
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .keyboardType(.numberPad)
                        .foregroundStyle(Color.white)
                    
                    Text("₸")
                        .font(.system(size: 26, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)
                
                // Source Account
                VStack(alignment: .leading, spacing: 8) {
                    Text(appState.selectedLanguage == .ru ? "Списать со счета:" : "Debit Account:")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .padding(.horizontal, 20)
                    
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.accounts) { acc in
                                let isSelected = (selectedAccountId ?? store.accounts.first?.id) == acc.id
                                Button(action: {
                                    HapticFeedback.selection()
                                    selectedAccountId = acc.id
                                }) {
                                    HStack(spacing: 6) {
                                        Circle().fill(Color(hex: acc.colorHex)).frame(width: 8, height: 8)
                                        Text(acc.name).font(.system(size: 12, weight: isSelected ? .bold : .medium))
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(isSelected ? Color.white.opacity(0.15) : Color.white.opacity(0.05)))
                                    .overlay(Capsule().strokeBorder(isSelected ? Color(hex: acc.colorHex) : Color.white.opacity(0.1), lineWidth: 1))
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                    }
                }
                
                // Confirm Button
                LiquidGlassButton(
                    title: appState.selectedLanguage == .ru ? "Внести \(CurrencyService.shared.format(amount: numericAmount, currency: "KZT"))" : "Contribute",
                    icon: "arrow.down.circle.fill",
                    style: .primary(gradient: LiquidGlassTheme.Gradients.positiveMesh),
                    isFullWidth: true
                ) {
                    if numericAmount > 0 {
                        store.contributeToGoal(id: goal.id, amount: numericAmount, fromAccountId: selectedAccountId)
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
    
    @State private var selectedCategoryId: UUID?
    @State private var limitString: String = "50000"
    
    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            
            VStack(spacing: 20) {
                HStack {
                    Text(appState.selectedLanguage == .ru ? "Установить бюджет" : "Set Category Budget")
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                    Spacer()
                    Button(action: { dismiss() }) {
                        Image(systemName: "xmark.circle.fill").font(.system(size: 24)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)
                
                // Limit amount
                HStack {
                    TextField("50 000", text: $limitString)
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .keyboardType(.numberPad)
                        .foregroundStyle(Color.white)
                    Text("₸ / мес").font(.system(size: 18, weight: .semibold)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)
                
                // Category Picker
                VStack(alignment: .leading, spacing: 8) {
                    Text("Категория")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .padding(.horizontal, 20)
                    
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.categories.filter { $0.type == .expense }) { cat in
                                let isSelected = (selectedCategoryId ?? store.categories.first?.id) == cat.id
                                Button(action: {
                                    HapticFeedback.selection()
                                    selectedCategoryId = cat.id
                                }) {
                                    HStack(spacing: 6) {
                                        Image(systemName: cat.icon).font(.system(size: 12))
                                        Text(cat.name).font(.system(size: 12, weight: isSelected ? .bold : .medium))
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(isSelected ? Color.white.opacity(0.15) : Color.white.opacity(0.05)))
                                    .overlay(Capsule().strokeBorder(isSelected ? Color(hex: cat.colorHex) : Color.white.opacity(0.1), lineWidth: 1))
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                    }
                }
                
                LiquidGlassButton(
                    title: "Сохранить бюджет",
                    icon: "checkmark",
                    style: .primary()
                ) {
                    if let catId = selectedCategoryId ?? store.categories.first?.id,
                       let limit = Double(limitString.replacingOccurrences(of: " ", with: "")) {
                        let budget = CategoryBudget(categoryId: catId, monthlyLimit: limit)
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
}

// MARK: - Add Goal Sheet
private struct AddGoalSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    
    @State private var goalTitle: String = ""
    @State private var targetString: String = "500000"
    
    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            
            VStack(spacing: 20) {
                HStack {
                    Text(appState.selectedLanguage == .ru ? "Новая цель" : "New Savings Goal")
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                    Spacer()
                    Button(action: { dismiss() }) {
                        Image(systemName: "xmark.circle.fill").font(.system(size: 24)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)
                
                TextField(appState.selectedLanguage == .ru ? "Название цели (напр. Отпуск)" : "Goal title...", text: $goalTitle)
                    .font(.system(size: 16, weight: .medium))
                    .padding(14)
                    .liquidGlass(cornerRadius: 16)
                    .padding(.horizontal, 20)
                
                HStack {
                    TextField("500 000", text: $targetString)
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .keyboardType(.numberPad)
                        .foregroundStyle(Color.white)
                    Text("₸").font(.system(size: 26, weight: .bold)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 18)
                .padding(.horizontal, 20)
                
                LiquidGlassButton(
                    title: "Создать копилку",
                    icon: "star.fill",
                    style: .primary(gradient: LiquidGlassTheme.Gradients.brandPrimary)
                ) {
                    if !goalTitle.isEmpty, let target = Double(targetString.replacingOccurrences(of: " ", with: "")) {
                        let newGoal = FinancialGoal(
                            title: goalTitle,
                            targetAmount: target,
                            currentAmount: 0.0,
                            currency: "KZT"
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
