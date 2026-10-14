//
//  RapidTransactionSheet.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Modal bottom sheet for ultra-fast manual transaction entry.
//  Features a massive liquid numeric amount display, fluid category pills,
//  Kazakhstan bank account selector, and tactile haptic confirmation.
//

import SwiftUI

public struct RapidTransactionSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    
    // Form Inputs
    @State private var amountString: String = ""
    @State private var title: String = ""
    @State private var selectedType: TransactionType = .expense
    @State private var selectedCategoryId: UUID?
    @State private var selectedAccountId: UUID?
    @State private var toAccountId: UUID?
    @State private var note: String = ""
    @State private var isSubscription: Bool = false
    
    // UI state
    @State private var isShowingSuccessAnimation: Bool = false
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    private var numericAmount: Double {
        Double(amountString.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: ",", with: ".")) ?? 0.0
    }
    
    public var body: some View {
        ZStack {
            // Sheet Liquid Glass Frosted Card Backdrop
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()
            
            VStack(spacing: 0) {
                // Grab indicator & Header
                sheetHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 16)
                    .padding(.bottom, 12)
                
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 20) {
                        // 1. Transaction Type Selector (Расход / Доход / Перевод)
                        transactionTypePicker
                            .padding(.horizontal, 20)
                        
                        // 2. Giant Liquid Amount Display
                        amountDisplaySection
                            .padding(.horizontal, 20)
                        
                        // 3. Quick Amount Adder Pills (+1 000, +5 000, +10 000, +50 000 ₸)
                        quickAmountRow
                            .padding(.horizontal, 20)
                        
                        // 4. Title / Merchant Field & Quick Suggestion Chips
                        merchantInputSection
                            .padding(.horizontal, 20)
                        
                        // 5. Category Selector (Horizontal Glowing Pills)
                        if selectedType != .transfer {
                            categorySelectorSection
                        }
                        
                        // 6. Source Account Selector
                        accountSelectorSection
                        
                        // 7. Transfer Destination Account (if transfer)
                        if selectedType == .transfer {
                            destinationAccountSelectorSection
                        }
                        
                        // 8. Save Button
                        saveActionButton
                            .padding(.horizontal, 20)
                            .padding(.top, 8)
                            .padding(.bottom, 30)
                    }
                }
            }
            
            // Success Overlay Animation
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
                .foregroundStyle(Color.white)
            
            Spacer()
            
            Button(action: {
                HapticFeedback.light()
                dismiss()
            }) {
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
                
                Button(action: {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedType = type
                    }
                }) {
                    Text(typeTitle(for: type))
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
        .background(Color.white.opacity(0.06))
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(Color.white.opacity(0.12), lineWidth: 0.8))
    }
    
    // MARK: - 2. Giant Amount Display
    private var amountDisplaySection: some View {
        VStack(spacing: 6) {
            HStack(alignment: .firstTextBaseline, spacing: 4) {
                Text(selectedType == .expense ? "−" : (selectedType == .income ? "+" : "⇄"))
                    .font(.system(size: 32, weight: .bold, design: .rounded))
                    .foregroundStyle(typeColor(for: selectedType))
                
                // Native interactive textfield for numeric keyboard
                TextField("0", text: $amountString)
                    .font(.system(size: 46, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .keyboardType(.decimalPad)
                    .multilineTextAlignment(.center)
                    .foregroundStyle(Color.white)
                    .tint(LiquidGlassTheme.Colors.cyan)
                
                Text("₸")
                    .font(.system(size: 32, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .padding(.horizontal, 16)
            .liquidGlass(cornerRadius: 22)
            .overlay(
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .strokeBorder(typeColor(for: selectedType).opacity(0.35), lineWidth: 1.0)
            )
        }
    }
    
    // MARK: - 3. Quick Amount Increments
    private var quickAmountRow: some View {
        HStack(spacing: 8) {
            ForEach([1_000, 5_000, 10_000, 50_000], id: \.self) { increment in
                Button(action: {
                    HapticFeedback.selection()
                    let current = numericAmount
                    let newAmount = current + Double(increment)
                    amountString = "\(Int(newAmount))"
                }) {
                    Text("+\(formatCompactNumber(increment))")
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(Color.white)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 7)
                        .frame(maxWidth: .infinity)
                        .background(Color.white.opacity(0.06))
                        .clipShape(Capsule())
                        .overlay(Capsule().strokeBorder(Color.white.opacity(0.12), lineWidth: 0.8))
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
            }
        }
    }
    
    // MARK: - 4. Merchant / Description Input & Chips
    private var merchantInputSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            // Textfield
            HStack(spacing: 10) {
                Image(systemName: "pencil.line")
                    .font(.system(size: 16))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                
                TextField(appState.selectedLanguage == .ru ? "Получатель или название..." : "Merchant or title...", text: $title)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(Color.white)
                    .tint(LiquidGlassTheme.Colors.cyan)
                
                if !title.isEmpty {
                    Button(action: { title = "" }) {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 14))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .liquidGlass(cornerRadius: 16)
            
            // Popular Kazakhstan Merchant Chips
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(popularMerchants, id: \.self) { merchant in
                        Button(action: {
                            HapticFeedback.light()
                            title = merchant
                            autoSelectCategory(for: merchant)
                        }) {
                            Text(merchant)
                                .font(.system(size: 12, weight: .medium, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Color.white.opacity(0.05))
                                .clipShape(Capsule())
                                .overlay(Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 0.8))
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
                        
                        Button(action: {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                selectedCategoryId = cat.id
                            }
                        }) {
                            HStack(spacing: 8) {
                                Image(systemName: cat.icon)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(isSelected ? Color.white : catColor)
                                
                                Text(cat.name)
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background {
                                if isSelected {
                                    Capsule()
                                        .fill(
                                            LinearGradient(
                                                colors: [catColor, catColor.opacity(0.75)],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            )
                                        )
                                        .shadow(color: catColor.opacity(0.40), radius: 8, x: 0, y: 3)
                                } else {
                                    Capsule()
                                        .fill(Color.white.opacity(0.06))
                                }
                            }
                            .overlay(
                                Capsule()
                                    .strokeBorder(isSelected ? Color.white.opacity(0.40) : Color.white.opacity(0.12), lineWidth: 1.0)
                            )
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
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
                    ForEach(store.accounts) { acc in
                        let isSelected = selectedAccountId == acc.id
                        let brandColor = Color(hex: acc.colorHex)
                        
                        Button(action: {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                selectedAccountId = acc.id
                            }
                        }) {
                            HStack(spacing: 8) {
                                Circle()
                                    .fill(brandColor)
                                    .frame(width: 8, height: 8)
                                
                                Text(acc.name)
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(Color.white)
                                
                                Text(acc.formattedBalance)
                                    .font(.system(size: 11, weight: .regular))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background {
                                if isSelected {
                                    Capsule()
                                        .fill(Color.white.opacity(0.14))
                                } else {
                                    Capsule()
                                        .fill(Color.white.opacity(0.05))
                                }
                            }
                            .overlay(
                                Capsule()
                                    .strokeBorder(isSelected ? brandColor.opacity(0.60) : Color.white.opacity(0.12), lineWidth: 1.0)
                            )
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }
    
    // MARK: - 7. Destination Account (Transfers)
    private var destinationAccountSelectorSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(appState.selectedLanguage == .ru ? "Счет получателя" : "Recipient Account")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .padding(.horizontal, 20)
            
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(store.accounts.filter { $0.id != selectedAccountId }) { acc in
                        let isSelected = toAccountId == acc.id
                        let brandColor = Color(hex: acc.colorHex)
                        
                        Button(action: {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                toAccountId = acc.id
                            }
                        }) {
                            HStack(spacing: 8) {
                                Circle().fill(brandColor).frame(width: 8, height: 8)
                                Text(acc.name)
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(Color.white)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 9)
                            .background(Capsule().fill(isSelected ? Color.white.opacity(0.15) : Color.white.opacity(0.05)))
                            .overlay(Capsule().strokeBorder(isSelected ? brandColor.opacity(0.60) : Color.white.opacity(0.12), lineWidth: 1.0))
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                    }
                }
                .padding(.horizontal, 20)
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
    
    // MARK: - Success Overlay
    private var successOverlay: some View {
        ZStack {
            Color.black.opacity(0.65).ignoresSafeArea()
            
            VStack(spacing: 16) {
                ZStack {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.emerald.opacity(0.2))
                        .frame(width: 80, height: 80)
                    
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 48))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        .shadow(color: LiquidGlassTheme.Colors.emerald.opacity(0.6), radius: 12)
                }
                
                Text(appState.selectedLanguage == .ru ? "Операция сохранена!" : "Transaction Saved!")
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
            }
            .transition(.scale.combined(with: .opacity))
        }
    }
    
    // MARK: - Logic & Actions
    
    private func setupInitialSelection() {
        if selectedCategoryId == nil {
            selectedCategoryId = store.categories.first?.id
        }
        if selectedAccountId == nil {
            selectedAccountId = store.accounts.first(where: { $0.isDefault })?.id ?? store.accounts.first?.id
        }
        if toAccountId == nil {
            toAccountId = store.accounts.first(where: { $0.id != selectedAccountId })?.id
        }
    }
    
    private func handleSaveTransaction() {
        guard numericAmount > 0 else { return }
        
        let targetCategory = selectedCategoryId ?? FinancialCategory.idOther
        let targetAccount = selectedAccountId ?? store.accounts.first?.id ?? UUID()
        let finalTitle = title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? (store.categories.first(where: { $0.id == targetCategory })?.name ?? "Операция")
            : title
        
        let accountObj = store.accounts.first(where: { $0.id == targetAccount })
        
        let newTx = Transaction(
            title: finalTitle,
            amount: numericAmount,
            currency: accountObj?.currency ?? "KZT",
            type: selectedType,
            categoryId: targetCategory,
            date: Date(),
            accountId: targetAccount,
            toAccountId: selectedType == .transfer ? toAccountId : nil,
            bankSource: accountObj?.bankName ?? "Kaspi Bank",
            note: note,
            isSubscription: isSubscription
        )
        
        store.addTransaction(newTx)
        HapticFeedback.success()
        
        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
            isShowingSuccessAnimation = true
        }
        
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
            dismiss()
        }
    }
    
    private func autoSelectCategory(for merchant: String) {
        let lower = merchant.lowercased()
        for cat in store.categories {
            if cat.keywords.contains(where: { lower.contains($0) }) {
                selectedCategoryId = cat.id
                break
            }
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
    
    private func typeTitle(for type: TransactionType) -> String {
        switch appState.selectedLanguage {
        case .ru: return type.displayNameRu
        case .kk: return type.displayNameKk
        case .en: return type.displayNameEn
        }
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
        if num >= 1_000 {
            return "\(num / 1_000)K"
        }
        return "\(num)"
    }
}
