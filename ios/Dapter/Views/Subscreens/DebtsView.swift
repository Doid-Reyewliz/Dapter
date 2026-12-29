//
//  DebtsView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Personal Debts & Loans manager: Lent / Borrowed segmented view, honest 0% progress bars,
//  overdue highlights, Add Debt sheet, Partial/Full Repayment linked to accounts, and Settle/Delete.
//

import SwiftUI

public struct DebtsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var selectedType: DebtType = .lent
    @State private var showSettled: Bool = false
    @State private var isShowingAddDebt: Bool = false
    @State private var repayTargetDebt: Debt? = nil
    @State private var settleTargetDebt: Debt? = nil
    @State private var deleteTargetDebt: Debt? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var isPrivate: Bool {
        appState.isPrivacyModeEnabled || store.userProfile.isPrivacyModeEnabled
    }

    private var filteredDebts: [Debt] {
        store.debts
            .filter { $0.type == selectedType && (showSettled || !$0.isSettled) }
            .sorted { lhs, rhs in
                if lhs.isSettled != rhs.isSettled { return !lhs.isSettled }
                if lhs.isOverdue != rhs.isOverdue { return lhs.isOverdue }
                return (lhs.dueDate ?? lhs.createdAt) < (rhs.dueDate ?? rhs.createdAt)
            }
    }

    private var totalLentActive: Double {
        let primary = store.userProfile.primaryCurrency
        return store.debts
            .filter { $0.type == .lent && !$0.isSettled }
            .reduce(0.0) { acc, debt in
                let converted = CurrencyService.shared.convert(amount: debt.currentAmount, from: debt.currency, to: primary)
                return MoneyMath.add(acc, converted)
            }
    }

    private var totalBorrowedActive: Double {
        let primary = store.userProfile.primaryCurrency
        return store.debts
            .filter { $0.type == .borrowed && !$0.isSettled }
            .reduce(0.0) { acc, debt in
                let converted = CurrencyService.shared.convert(amount: debt.currentAmount, from: debt.currency, to: primary)
                return MoneyMath.add(acc, converted)
            }
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 18) {
                    headerBar
                        .padding(.horizontal, 20)
                        .padding(.top, 12)

                    summaryCard
                        .padding(.horizontal, 20)

                    typeSegmentedControl
                        .padding(.horizontal, 20)

                    if filteredDebts.isEmpty {
                        emptyStateCard
                            .padding(.horizontal, 20)
                    } else {
                        LazyVStack(spacing: 12) {
                            ForEach(filteredDebts) { debt in
                                DebtRowCard(
                                    debt: debt,
                                    isPrivate: isPrivate,
                                    language: appState.selectedLanguage,
                                    loc: loc,
                                    onRepay: {
                                        HapticFeedback.light()
                                        repayTargetDebt = debt
                                    },
                                    onSettle: {
                                        HapticFeedback.medium()
                                        settleTargetDebt = debt
                                    },
                                    onDelete: {
                                        HapticFeedback.warning()
                                        deleteTargetDebt = debt
                                    }
                                )
                            }
                        }
                        .padding(.horizontal, 20)
                    }

                    Spacer().frame(height: 40)
                }
            }
        }
        .sheet(isPresented: $isShowingAddDebt) {
            AddDebtSheet()
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $repayTargetDebt) { debt in
            RepayDebtSheet(debt: debt)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .confirmationDialog(
            loc.settleDebt,
            isPresented: Binding(
                get: { settleTargetDebt != nil },
                set: { if !$0 { settleTargetDebt = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let debt = settleTargetDebt {
                Button(loc.settleDebt) {
                    HapticFeedback.success()
                    store.settleDebt(id: debt.id, accountId: debt.linkedAccountId)
                    settleTargetDebt = nil
                }
            }
            Button(loc.cancel, role: .cancel) {
                settleTargetDebt = nil
            }
        }
        .confirmationDialog(
            loc.confirmDeleteTitle,
            isPresented: Binding(
                get: { deleteTargetDebt != nil },
                set: { if !$0 { deleteTargetDebt = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let debt = deleteTargetDebt {
                Button(loc.delete, role: .destructive) {
                    HapticFeedback.heavy()
                    store.deleteDebt(id: debt.id)
                    deleteTargetDebt = nil
                }
            }
            Button(loc.cancel, role: .cancel) {
                deleteTargetDebt = nil
            }
        }
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.debtsTitle)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(subtitleText)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            Button {
                HapticFeedback.light()
                isShowingAddDebt = true
            } label: {
                Image(systemName: "plus")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.white)
                    .frame(width: 36, height: 36)
                    .background(LiquidGlassTheme.Gradients.brandPrimary)
                    .clipShape(Circle())
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))

            Button {
                HapticFeedback.light()
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.system(size: 26))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }

    private var subtitleText: String {
        switch appState.selectedLanguage {
        case .ru: return "Учёт выданных и полученных займов"
        case .kk: return "Берілген және алынған қарыздар есебі"
        case .en: return "Track money lent and borrowed"
        }
    }

    // MARK: - Summary Card

    private var summaryCard: some View {
        let currency = store.userProfile.primaryCurrency
        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 6) {
                    Circle().fill(LiquidGlassTheme.Colors.emerald).frame(width: 8, height: 8)
                    Text(loc.lentToOthers)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Text(isPrivate ? "••••" : CurrencyService.shared.format(amount: totalLentActive, currency: currency, maximumFractionDigits: 0))
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .liquidGlass(cornerRadius: 20)

            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 6) {
                    Circle().fill(LiquidGlassTheme.Colors.crimson).frame(width: 8, height: 8)
                    Text(loc.borrowedFromOthers)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Text(isPrivate ? "••••" : CurrencyService.shared.format(amount: totalBorrowedActive, currency: currency, maximumFractionDigits: 0))
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .liquidGlass(cornerRadius: 20)
        }
    }

    // MARK: - Segment & Filter

    private var typeSegmentedControl: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                ForEach(DebtType.allCases) { type in
                    let isSelected = selectedType == type
                    Button {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                            selectedType = type
                        }
                    } label: {
                        Text(type.localizedName(for: appState.selectedLanguage))
                            .font(.system(size: 14, weight: isSelected ? .semibold : .medium, design: .rounded))
                            .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background {
                                if isSelected {
                                    Capsule().fill(
                                        type == .lent
                                            ? LiquidGlassTheme.Gradients.positiveMesh
                                            : LiquidGlassTheme.Gradients.warningGradient
                                    )
                                } else {
                                    Capsule().fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                }
                            }
                            .overlay(
                                Capsule().strokeBorder(
                                    isSelected ? Color.white.opacity(0.35) : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                    lineWidth: 0.8
                                )
                            )
                    }
                    .buttonStyle(PlainButtonStyle())
                }
            }

            HStack {
                Spacer()
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        showSettled.toggle()
                    }
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: showSettled ? "checkmark.circle.fill" : "circle")
                            .font(.system(size: 13))
                        Text(showSettledLabel)
                            .font(.system(size: 12, weight: .medium))
                    }
                    .foregroundStyle(showSettled ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
    }

    private var showSettledLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Показать погашенные"
        case .kk: return "Өтелгендерін көрсету"
        case .en: return "Show settled"
        }
    }

    // MARK: - Empty State

    private var emptyStateCard: some View {
        LiquidGlassCard {
            VStack(spacing: 14) {
                ZStack {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                        .frame(width: 60, height: 60)
                    Image(systemName: "person.2.slash.fill")
                        .font(.system(size: 24))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Text(emptyTitle)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(emptyDesc)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .multilineTextAlignment(.center)

                LiquidGlassButton(title: loc.addDebt, icon: "plus.circle.fill") {
                    isShowingAddDebt = true
                }
                .padding(.top, 4)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
        }
    }

    private var emptyTitle: String {
        switch appState.selectedLanguage {
        case .ru: return selectedType == .lent ? "Нет активных долгов вам" : "У вас нет активных долгов"
        case .kk: return selectedType == .lent ? "Сізге қарыз адамдар жоқ" : "Сізде белсенді қарыздар жоқ"
        case .en: return selectedType == .lent ? "No money owed to you" : "No active debts you owe"
        }
    }

    private var emptyDesc: String {
        switch appState.selectedLanguage {
        case .ru: return "Добавьте запись о займе и привяжите её к счёту для точного контроля возвратов."
        case .kk: return "Қайтарымды нақты бақылау үшін қарыз жазбасын қосып, шотқа байланыстырыңыз."
        case .en: return "Add a debt record and link it to an account to track partial and full repayments."
        }
    }
}

// MARK: - Debt Row Card

private struct DebtRowCard: View {
    let debt: Debt
    let isPrivate: Bool
    let language: AppLanguage
    let loc: LocalizedStrings
    let onRepay: () -> Void
    let onSettle: () -> Void
    let onDelete: () -> Void

    private var accentColor: Color {
        if debt.isSettled { return LiquidGlassTheme.Colors.emerald }
        if debt.isOverdue { return LiquidGlassTheme.Colors.crimson }
        return debt.type == .lent ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.amber
    }

    var body: some View {
        LiquidGlassCard(strokeColor: debt.isOverdue ? LiquidGlassTheme.Colors.crimson.opacity(0.45) : nil) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(alignment: .top, spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(accentColor.opacity(0.16))
                            .frame(width: 42, height: 42)
                        Text(initials(for: debt.personName))
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .foregroundStyle(accentColor)
                    }

                    VStack(alignment: .leading, spacing: 3) {
                        HStack(spacing: 8) {
                            Text(debt.personName)
                                .font(.system(size: 16, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                            if debt.isSettled {
                                statusBadge(text: loc.debtSettled, color: LiquidGlassTheme.Colors.emerald)
                            } else if debt.isOverdue {
                                statusBadge(text: loc.debtOverdue, color: LiquidGlassTheme.Colors.crimson)
                            }
                        }

                        if !debt.note.isEmpty {
                            Text(debt.note)
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .lineLimit(2)
                        }

                        if let due = debt.dueDate {
                            HStack(spacing: 4) {
                                Image(systemName: "calendar")
                                    .font(.system(size: 11))
                                Text("\(loc.debtDueDate): \(formattedDate(due))")
                                    .font(.system(size: 11, weight: .medium))
                            }
                            .foregroundStyle(debt.isOverdue ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.textTertiary)
                        }
                    }

                    Spacer()

                    VStack(alignment: .trailing, spacing: 2) {
                        Text(isPrivate ? "••••" : CurrencyService.shared.format(amount: debt.currentAmount, currency: debt.currency, maximumFractionDigits: 0))
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(debt.isSettled ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textPrimary)

                        Text(isPrivate ? "••••" : "/ \(CurrencyService.shared.format(amount: debt.initialAmount, currency: debt.currency, maximumFractionDigits: 0))")
                            .font(.system(size: 11))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }

                // Honest Progress Bar (0% renders completely empty track)
                VStack(alignment: .leading, spacing: 4) {
                    GeometryReader { geo in
                        let clamped = min(max(debt.progress, 0.0), 1.0)
                        ZStack(alignment: .leading) {
                            Capsule()
                                .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                .frame(height: 8)

                            if clamped > 0 {
                                Capsule()
                                    .fill(accentColor)
                                    .frame(width: geo.size.width * clamped, height: 8)
                            }
                        }
                    }
                    .frame(height: 8)

                    HStack {
                        Text("\(Int((debt.progress * 100).rounded()))%")
                            .font(.system(size: 11, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Spacer()

                        if let phone = debt.phone, !phone.isEmpty {
                            Text(phone)
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        }
                    }
                }

                // Action buttons
                HStack(spacing: 8) {
                    if !debt.isSettled {
                        Button(action: onRepay) {
                            Label(loc.repayDebt, systemImage: "arrow.uturn.left.circle.fill")
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 7)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))

                        Button(action: onSettle) {
                            Label(loc.settleDebt, systemImage: "checkmark.circle.fill")
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 7)
                                .background(LiquidGlassTheme.Colors.emerald.opacity(0.14))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
                    }

                    Spacer()

                    Button(action: onDelete) {
                        Image(systemName: "trash")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            .padding(8)
                            .background(LiquidGlassTheme.Colors.crimson.opacity(0.12))
                            .clipShape(Circle())
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
                }
            }
        }
    }

    private func statusBadge(text: String, color: Color) -> some View {
        Text(text)
            .font(.system(size: 10, weight: .bold, design: .rounded))
            .foregroundStyle(color)
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(color.opacity(0.15))
            .clipShape(Capsule())
    }

    private func initials(for name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return String(name.prefix(2)).uppercased()
    }

    private func formattedDate(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: language.code)
        formatter.dateStyle = .medium
        return formatter.string(from: date)
    }
}

// MARK: - Add Debt Sheet

private struct AddDebtSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var debtType: DebtType = .lent
    @State private var personName: String = ""
    @State private var phone: String = ""
    @State private var amountText: String = ""
    @State private var currency: String = "KZT"
    @State private var hasDueDate: Bool = false
    @State private var dueDate: Date = Calendar.current.date(byAdding: .day, value: 14, to: Date()) ?? Date()
    @State private var selectedAccountId: UUID? = nil
    @State private var note: String = ""

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var parsedAmount: Double {
        MessageTemplate.parseSafeAmount(amountText) ?? 0.0
    }

    private var isValid: Bool {
        !personName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && parsedAmount > 0
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 18) {
                    HStack {
                        Text(loc.addDebt)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    // Debt Type
                    HStack(spacing: 8) {
                        ForEach(DebtType.allCases) { type in
                            let selected = debtType == type
                            Button {
                                HapticFeedback.selection()
                                debtType = type
                            } label: {
                                Text(type.localizedName(for: appState.selectedLanguage))
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                                    .background(selected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    // Counterparty
                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.debtCounterparty)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        TextField(loc.debtCounterparty, text: $personName)
                            .padding(12)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    // Amount + Currency
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(loc.amount)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            TextField("0", text: $amountText)
                                .dapterDecimalPad()
                                .font(.system(size: 18, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .padding(12)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }

                        VStack(alignment: .leading, spacing: 6) {
                            Text(loc.primaryCurrency)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            Picker("", selection: $currency) {
                                ForEach(SupportedCurrency.allCases) { curr in
                                    Text("\(curr.flag) \(curr.rawValue)").tag(curr.rawValue)
                                }
                            }
                            .padding(6)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        }
                    }

                    // Phone (optional)
                    TextField(phonePlaceholder, text: $phone)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    // Account Link
                    if !store.accounts.isEmpty {
                        HStack {
                            Text(loc.account)
                                .font(.system(size: 14, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            Spacer()
                            Picker("", selection: $selectedAccountId) {
                                Text("—").tag(UUID?.none)
                                ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                    Text("\(acc.name) (\(acc.currency))").tag(Optional(acc.id))
                                }
                            }
                        }
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }

                    // Due Date
                    VStack(spacing: 8) {
                        Toggle(loc.debtDueDate, isOn: $hasDueDate)
                            .tint(LiquidGlassTheme.Colors.cyan)
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        if hasDueDate {
                            DatePicker("", selection: $dueDate, displayedComponents: .date)
                                .datePickerStyle(.compact)
                                .labelsHidden()
                        }
                    }
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                    // Note
                    TextField(loc.note, text: $note)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        let trimmedPhone = phone.trimmingCharacters(in: .whitespacesAndNewlines)
                        let debt = Debt(
                            personName: personName.trimmingCharacters(in: .whitespacesAndNewlines),
                            phone: trimmedPhone.isEmpty ? nil : trimmedPhone,
                            initialAmount: parsedAmount,
                            currentAmount: parsedAmount,
                            type: debtType,
                            currency: currency,
                            dueDate: hasDueDate ? dueDate : nil,
                            linkedAccountId: selectedAccountId
                        )
                        var finalized = debt
                        finalized.note = note.trimmingCharacters(in: .whitespacesAndNewlines)
                        store.addDebt(finalized)
                        HapticFeedback.success()
                        dismiss()
                    }
                    .disabled(!isValid)
                    .opacity(isValid ? 1.0 : 0.5)
                }
                .padding(20)
            }
        }
        .onAppear {
            currency = store.userProfile.primaryCurrency
            selectedAccountId = store.accounts.first(where: { $0.isDefault })?.id ?? store.accounts.first?.id
        }
    }

    private var phonePlaceholder: String {
        switch appState.selectedLanguage {
        case .ru: return "Телефон (необязательно)"
        case .kk: return "Телефон (міндетті емес)"
        case .en: return "Phone (optional)"
        }
    }
}

// MARK: - Repay Debt Sheet

private struct RepayDebtSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let debt: Debt

    @State private var amountText: String = ""
    @State private var selectedAccountId: UUID? = nil

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var parsedAmount: Double {
        MessageTemplate.parseSafeAmount(amountText) ?? 0.0
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(spacing: 18) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.repayDebt)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text("\(debt.personName) • \(CurrencyService.shared.format(amount: debt.currentAmount, currency: debt.currency))")
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    Spacer()
                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                // Quick percentage chips
                HStack(spacing: 8) {
                    ForEach([0.25, 0.50, 1.0], id: \.self) { ratio in
                        let val = MoneyMath.multiply(debt.currentAmount, ratio)
                        Button {
                            HapticFeedback.selection()
                            amountText = String(format: "%.2f", val)
                        } label: {
                            Text("\(Int(ratio * 100))%")
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                }

                TextField(loc.amount, text: $amountText)
                    .dapterDecimalPad()
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .padding(14)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                if !store.accounts.isEmpty {
                    HStack {
                        Text(loc.account)
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Picker("", selection: $selectedAccountId) {
                            ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                Text("\(acc.name) (\(acc.currency))").tag(Optional(acc.id))
                            }
                        }
                    }
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }

                Spacer()

                LiquidGlassButton(title: loc.apply, icon: "checkmark.circle.fill") {
                    guard parsedAmount > 0 else { return }
                    store.repayDebt(id: debt.id, amount: parsedAmount, accountId: selectedAccountId)
                    HapticFeedback.success()
                    dismiss()
                }
                .disabled(parsedAmount <= 0)
                .opacity(parsedAmount > 0 ? 1.0 : 0.5)
            }
            .padding(20)
        }
        .onAppear {
            selectedAccountId = debt.linkedAccountId
                ?? store.accounts.first(where: { $0.isDefault })?.id
                ?? store.accounts.first?.id
            amountText = String(format: "%.0f", debt.currentAmount)
        }
    }
}
