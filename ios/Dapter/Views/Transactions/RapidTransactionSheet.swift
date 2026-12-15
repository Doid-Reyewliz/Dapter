//
//  RapidTransactionSheet.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Modal bottom sheet for fast transaction entry with cross-platform decimal input,
//  category & subcategory selection, AppIntents prefill, and adaptive Light/Dark colors.
//

import SwiftUI

public struct RapidTransactionSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var amountString: String = ""
    @State private var title: String = ""
    @State private var selectedType: TransactionType = .expense
    @State private var selectedCategoryId: UUID?
    @State private var selectedSubcategoryId: UUID?
    @State private var selectedAccountId: UUID?
    @State private var toAccountId: UUID?
    @State private var note: String = ""
    @State private var isSubscription: Bool = false

    @State private var isShowingSuccessAnimation: Bool = false

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        if let accId = selectedAccountId,
           let acc = store.accounts.first(where: { $0.id == accId }) {
            return acc.currency
        }
        return store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var numericAmount: Double {
        Double(amountString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
    }

    private var availableSubcategories: [Subcategory] {
        guard let catId = selectedCategoryId else { return [] }
        return store.subcategories.filter { $0.categoryId == catId }
    }

    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(spacing: 0) {
                sheetHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 16)
                    .padding(.bottom, 12)

                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 18) {
                        transactionTypePicker
                            .padding(.horizontal, 20)

                        amountDisplaySection
                            .padding(.horizontal, 20)

                        quickAmountRow
                            .padding(.horizontal, 20)

                        merchantInputSection
                            .padding(.horizontal, 20)

                        if selectedType != .transfer {
                            categorySelectorSection
                            if !availableSubcategories.isEmpty {
                                subcategorySelectorSection
                            }
                        }

                        accountSelectorSection

                        if selectedType == .transfer {
                            destinationAccountSelectorSection
                        }

                        noteInputSection
                            .padding(.horizontal, 20)

                        saveActionButton
                            .padding(.horizontal, 20)
                            .padding(.top, 6)
                            .padding(.bottom, 30)
                    }
                }
            }

            if isShowingSuccessAnimation {
                successOverlay
            }
        }
        .onAppear {
            setupInitialSelection()
        }
    }

    // MARK: - Header
    private var sheetHeader: some View {
        HStack {
            Text(loc.addTransaction)
                .font(.system(size: 20, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            Spacer()

            Button {
                HapticFeedback.light()
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.system(size: 24))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }

    // MARK: - 1. Transaction Type Picker
    private var transactionTypePicker: some View {
        HStack(spacing: 6) {
            ForEach(TransactionType.allCases) { type in
                let isSelected = selectedType == type
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedType = type
                        if let firstCat = filteredCategories.first {
                            selectedCategoryId = firstCat.id
                            selectedSubcategoryId = nil
                        }
                    }
                } label: {
                    Text(type.localizedName(for: appState.selectedLanguage))
                        .font(.system(size: 14, weight: isSelected ? .bold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 38)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(typeGradient(for: type))
                                    .shadow(color: typeColor(for: type).opacity(0.35), radius: 6, x: 0, y: 2)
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

    // MARK: - 2. Giant Amount Display
    private var amountDisplaySection: some View {
        HStack(alignment: .firstTextBaseline, spacing: 4) {
            Text(selectedType == .expense ? "−" : (selectedType == .income ? "+" : "⇄"))
                .font(.system(size: 32, weight: .bold, design: .rounded))
                .foregroundStyle(typeColor(for: selectedType))

            TextField("0", text: $amountString)
                .font(.system(size: 44, weight: .bold, design: .rounded))
                .monospacedDigit()
                .dapterDecimalPad()
                .multilineTextAlignment(.center)
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                .tint(LiquidGlassTheme.Colors.cyan)

            Text(CurrencyService.shared.symbol(for: primaryCurrency))
                .font(.system(size: 30, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 14)
        .padding(.horizontal, 16)
        .liquidGlass(cornerRadius: 22, strokeColor: typeColor(for: selectedType).opacity(0.35))
    }

    // MARK: - 3. Quick Amount Increments
    private var quickAmountRow: some View {
        HStack(spacing: 8) {
            ForEach([1_000, 5_000, 10_000, 50_000], id: \.self) { increment in
                Button {
                    HapticFeedback.selection()
                    let newAmount = numericAmount + Double(increment)
                    amountString = "\(Int(newAmount))"
                } label: {
                    Text("+\(formatCompactNumber(increment))")
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 7)
                        .frame(maxWidth: .infinity)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(Capsule())
                        .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
            }
        }
    }

    // MARK: - 4. Merchant Input & Chips
    private var merchantInputSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Image(systemName: "pencil.line")
                    .font(.system(size: 16))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)

                TextField(loc.title, text: $title)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .tint(LiquidGlassTheme.Colors.cyan)

                if !title.isEmpty {
                    Button { title = "" } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 14))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .liquidGlass(cornerRadius: 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(popularMerchants, id: \.self) { merchant in
                        Button {
                            HapticFeedback.light()
                            title = merchant
                            autoSelectCategory(for: merchant)
                        } label: {
                            Text(merchant)
                                .font(.system(size: 12, weight: .medium, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(Capsule())
                                .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
            }
        }
    }

    // MARK: - 5. Category Selector
    private var categorySelectorSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(loc.category)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .padding(.horizontal, 20)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(filteredCategories) { cat in
                        let isSelected = selectedCategoryId == cat.id
                        let catColor = Color(hex: cat.colorHex)

                        Button {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                selectedCategoryId = cat.id
                                selectedSubcategoryId = nil
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: cat.icon)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(isSelected ? Color.white : catColor)

                                Text(loc.localizeCategory(cat.name))
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background {
                                if isSelected {
                                    Capsule()
                                        .fill(catColor)
                                        .shadow(color: catColor.opacity(0.35), radius: 6, x: 0, y: 2)
                                } else {
                                    Capsule().fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                }
                            }
                            .overlay(
                                Capsule()
                                    .strokeBorder(isSelected ? Color.white.opacity(0.35) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                            )
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }

    // MARK: - 5b. Subcategory Selector
    private var subcategorySelectorSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(loc.subcategory)
                .font(.system(size: 13, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .padding(.horizontal, 20)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(availableSubcategories) { sub in
                        let isSelected = selectedSubcategoryId == sub.id
                        LiquidGlassPill(
                            title: loc.localizeSubcategory(sub.name),
                            icon: sub.icon,
                            isSelected: isSelected,
                            accentColor: LiquidGlassTheme.Colors.indigo
                        ) {
                            HapticFeedback.selection()
                            selectedSubcategoryId = isSelected ? nil : sub.id
                            if sub.id == FinancialCategory.idSubscriptionsSubcategory {
                                isSubscription = true
                            }
                        }
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }

    // MARK: - 6. Account Selector
    private var accountSelectorSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(loc.account)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .padding(.horizontal, 20)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                        let isSelected = selectedAccountId == acc.id
                        let brandColor = Color(hex: acc.colorHex)

                        Button {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                selectedAccountId = acc.id
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Circle().fill(brandColor).frame(width: 8, height: 8)

                                Text(acc.name)
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                                Text(acc.formattedBalance)
                                    .font(.system(size: 11, weight: .regular))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background(Capsule().fill(isSelected ? LiquidGlassTheme.Colors.glassFillActive : LiquidGlassTheme.Colors.glassFillSubtle))
                            .overlay(Capsule().strokeBorder(isSelected ? brandColor.opacity(0.65) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 1.0))
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }

    // MARK: - 7. Destination Account
    private var destinationAccountSelectorSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(recipientAccountLabel)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .padding(.horizontal, 20)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(store.accounts.filter { !$0.isArchived && $0.id != selectedAccountId }) { acc in
                        let isSelected = toAccountId == acc.id
                        let brandColor = Color(hex: acc.colorHex)

                        Button {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                toAccountId = acc.id
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Circle().fill(brandColor).frame(width: 8, height: 8)
                                Text(acc.name)
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background(Capsule().fill(isSelected ? LiquidGlassTheme.Colors.glassFillActive : LiquidGlassTheme.Colors.glassFillSubtle))
                            .overlay(Capsule().strokeBorder(isSelected ? brandColor.opacity(0.65) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 1.0))
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }

    // MARK: - Note & Subscription
    private var noteInputSection: some View {
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                Image(systemName: "note.text")
                    .font(.system(size: 15))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                TextField(loc.note, text: $note)
                    .font(.system(size: 14))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .liquidGlass(cornerRadius: 14)

            if selectedType == .expense {
                Toggle(isOn: $isSubscription) {
                    Label(subscriptionLabel, systemImage: "repeat")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .tint(LiquidGlassTheme.Colors.purple)
                .padding(.horizontal, 6)
            }
        }
    }

    // MARK: - 8. Save Action Button
    private var saveActionButton: some View {
        LiquidGlassButton(
            title: loc.save,
            icon: "checkmark",
            style: .primary(gradient: typeGradient(for: selectedType)),
            isFullWidth: true
        ) {
            handleSaveTransaction()
        }
        .disabled(numericAmount <= 0)
        .opacity(numericAmount <= 0 ? 0.5 : 1.0)
    }

    private var successOverlay: some View {
        ZStack {
            Color.black.opacity(0.55).ignoresSafeArea()

            VStack(spacing: 14) {
                ZStack {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.emerald.opacity(0.2))
                        .frame(width: 80, height: 80)

                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 48))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                }

                Text(savedMessage)
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
            }
            .transition(.scale.combined(with: .opacity))
        }
    }

    // MARK: - Logic
    private func setupInitialSelection() {
        if case .quickAdd(let prefillAmount, let prefillTitle) = appState.pendingIntentAction {
            if let amt = prefillAmount, amt > 0 {
                amountString = amt.truncatingRemainder(dividingBy: 1) == 0 ? "\(Int(amt))" : "\(amt)"
            }
            if let t = prefillTitle, !t.isEmpty {
                title = t
                autoSelectCategory(for: t)
            }
            appState.pendingIntentAction = nil
        }

        if selectedCategoryId == nil {
            selectedCategoryId = filteredCategories.first?.id ?? store.categories.first?.id
        }
        if selectedAccountId == nil {
            selectedAccountId = store.accounts.first(where: { $0.isDefault && !$0.isArchived })?.id ?? store.accounts.first(where: { !$0.isArchived })?.id
        }
        if toAccountId == nil {
            toAccountId = store.accounts.first(where: { !$0.isArchived && $0.id != selectedAccountId })?.id
        }
    }

    private func handleSaveTransaction() {
        guard numericAmount > 0 else { return }

        let targetCategory = selectedType == .transfer
            ? (store.categories.first(where: { $0.id == FinancialCategory.idTransfer })?.id ?? FinancialCategory.idTransfer)
            : (selectedCategoryId ?? FinancialCategory.idOther)
        let targetAccount = selectedAccountId ?? store.accounts.first?.id ?? UUID()
        let catName = store.categories.first(where: { $0.id == targetCategory }).map { loc.localizeCategory($0.name) } ?? loc.addTransaction
        let finalTitle = title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? catName : title.trimmingCharacters(in: .whitespacesAndNewlines)

        let accountObj = store.accounts.first(where: { $0.id == targetAccount })

        let newTx = Transaction(
            title: finalTitle,
            amount: numericAmount,
            currency: accountObj?.currency ?? primaryCurrency,
            type: selectedType,
            categoryId: targetCategory,
            subcategoryId: selectedSubcategoryId,
            date: Date(),
            accountId: targetAccount,
            toAccountId: selectedType == .transfer ? toAccountId : nil,
            bankSource: accountObj?.bankName ?? "Kaspi Bank",
            note: note,
            isSubscription: isSubscription
        )

        store.addTransaction(newTx)
        store.syncWidgetSnapshot(language: appState.selectedLanguage)
        HapticFeedback.success()

        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
            isShowingSuccessAnimation = true
        }

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.55) {
            dismiss()
        }
    }

    private func autoSelectCategory(for merchant: String) {
        let result = CategoryClassifier.classifyWithSubcategories(
            merchant: merchant,
            rawDetails: "",
            type: selectedType,
            availableCategories: store.categories,
            availableSubcategories: store.subcategories,
            userHistory: store.transactions,
            p2pRules: store.p2pRules
        )
        if let catId = result.categoryId {
            selectedCategoryId = catId
            selectedSubcategoryId = result.subcategoryId
        }
    }

    private var filteredCategories: [FinancialCategory] {
        store.categories.filter {
            selectedType == .income ? $0.type == .income : ($0.type == .expense || $0.type == .transfer)
        }
    }

    private var popularMerchants: [String] {
        ["Magnum", "Yandex Go", "Coffee Boom", "Small", "Алсеко", "Zara", "Wolt", "Еврофарма", "Netflix", "Spotify"]
    }

    private func typeColor(for type: TransactionType) -> Color {
        switch type {
        case .expense: return LiquidGlassTheme.Colors.crimson
        case .income: return LiquidGlassTheme.Colors.emerald
        case .transfer: return LiquidGlassTheme.Colors.cyan
        }
    }

    private func typeGradient(for type: TransactionType) -> LinearGradient {
        switch type {
        case .expense:
            return LinearGradient(colors: [LiquidGlassTheme.Colors.crimson, Color(hex: "#DC2626")], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .income:
            return LinearGradient(colors: [LiquidGlassTheme.Colors.emerald, Color(hex: "#059669")], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .transfer:
            return LinearGradient(colors: [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.indigo], startPoint: .topLeading, endPoint: .bottomTrailing)
        }
    }

    private func formatCompactNumber(_ num: Int) -> String {
        num >= 1_000 ? "\(num / 1_000)K" : "\(num)"
    }

    private var recipientAccountLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Счет получателя"
        case .kk: return "Қабылдаушы шоты"
        case .en: return "Recipient Account"
        }
    }

    private var subscriptionLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Регулярная подписка"
        case .kk: return "Тұрақты жазылым"
        case .en: return "Recurring Subscription"
        }
    }

    private var savedMessage: String {
        switch appState.selectedLanguage {
        case .ru: return "Операция сохранена!"
        case .kk: return "Операция сақталды!"
        case .en: return "Transaction Saved!"
        }
    }
}
