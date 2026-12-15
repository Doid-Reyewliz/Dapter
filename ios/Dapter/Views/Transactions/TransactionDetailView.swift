//
//  TransactionDetailView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Comprehensive Transaction Detail screen supporting:
//  - Category/Subcategory reassignment with reversible learning
//  - ReceiptSplitter presets & custom ratios
//  - TransactionGroup parent/children management (add, ungroup, ungroupAll)
//  - Mark as Loan / Unlink Loan (MarkTransactionAsLoanEngine)
//  - Exclude from analytics & tombstone deletion
//

import SwiftUI

public struct TransactionDetailView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    public let transaction: Transaction

    @State private var showingLoanForm: Bool = false
    @State private var loanType: DebtType = .lent
    @State private var loanCounterparty: String = ""
    @State private var hasLoanDueDate: Bool = false
    @State private var loanDueDate: Date = Calendar.current.date(byAdding: .day, value: 14, to: Date()) ?? Date()

    @State private var showingCustomSplit: Bool = false
    @State private var primarySplitPercent: Double = 60.0
    @State private var secondaryCategoryId: UUID = FinancialCategory.idOther

    @State private var showingAddToGroupPicker: Bool = false
    @State private var showingDeleteConfirm: Bool = false

    public init(transaction: Transaction) {
        self.transaction = transaction
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var currentTx: Transaction {
        store.transactions.first(where: { $0.id == transaction.id }) ?? transaction
    }

    private var children: [Transaction] {
        store.transactions.filter { $0.splitParentId == currentTx.id }
    }

    private var netGroupAmount: Double {
        TransactionGroup.calculateNetAmount(parent: currentTx, children: children)
    }

    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == currentTx.categoryId })
    }

    private var subcategory: Subcategory? {
        guard let subId = currentTx.subcategoryId else { return nil }
        return store.subcategories.first(where: { $0.id == subId })
    }

    private var account: Account? {
        store.accounts.first(where: { $0.id == currentTx.accountId })
    }

    private var isLinkedLoan: Bool {
        MarkTransactionAsLoanEngine.isLinkedToDebt(currentTx)
    }

    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 18) {
                heroSummaryCard
                categoryAndLearningSection
                if currentTx.type == .expense && currentTx.splitParentId == nil {
                    splitReceiptSection
                }
                groupingSection
                loanActionSection
                analyticsAndDeleteSection
            }
            .padding(20)
        }
        .navigationTitle(loc.transactionDetails)
        .onAppear {
            loanType = MarkTransactionAsLoanEngine.defaultDebtType(for: currentTx)
            loanCounterparty = MarkTransactionAsLoanEngine.extractCounterpartyFromMerchant(currentTx.title, language: appState.selectedLanguage)
            secondaryCategoryId = store.categories.first(where: { $0.id != currentTx.categoryId && $0.type == .expense })?.id ?? FinancialCategory.idOther
        }
        .confirmationDialog(loc.confirmDeleteTitle, isPresented: $showingDeleteConfirm, titleVisibility: .visible) {
            Button(loc.delete, role: .destructive) {
                HapticFeedback.heavy()
                store.deleteTransactionWithTombstone(id: currentTx.id)
                dismiss()
            }
            Button(loc.cancel, role: .cancel) {}
        } message: {
            Text(loc.confirmDeleteMessage)
        }
    }

    // MARK: - Hero Summary
    private var heroSummaryCard: some View {
        let catColor = Color(hex: category?.colorHex ?? "#06B6D4")
        return LiquidGlassCard(cornerRadius: 24, accentColor: catColor) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 14) {
                    ZStack {
                        Circle()
                            .fill(catColor.opacity(0.16))
                            .frame(width: 52, height: 52)
                        Image(systemName: category?.icon ?? "creditcard.fill")
                            .font(.system(size: 22, weight: .semibold))
                            .foregroundStyle(catColor)
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        Text(currentTx.title)
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text(formattedDateTime(currentTx.date))
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(currentTx.formattedAmount)
                        .font(.system(size: 30, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(
                            currentTx.type == .income ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textPrimary
                        )

                    if !children.isEmpty {
                        let netFmt = CurrencyService.shared.format(amount: netGroupAmount, currency: currentTx.currency)
                        Text("\(loc.groupNetTotal): \(netFmt)")
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.purple)
                    }

                    if let lifeHours = TimeCostConverter.formatLifeHours(
                        amount: currentTx.amount,
                        profile: store.userProfile,
                        language: appState.selectedLanguage
                    ) {
                        HStack(spacing: 5) {
                            Image(systemName: "hourglass")
                                .font(.system(size: 11))
                            Text(lifeHours)
                        }
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }
                }

                HStack(spacing: 8) {
                    if let acc = account {
                        metadataPill(icon: "creditcard.fill", text: acc.displaySubtitle)
                    } else {
                        metadataPill(icon: "building.columns.fill", text: currentTx.bankSource)
                    }
                    if let cat = category {
                        metadataPill(icon: cat.icon, text: loc.localizeCategory(cat.name))
                    }
                    if let sub = subcategory {
                        metadataPill(icon: sub.icon, text: loc.localizeSubcategory(sub.name))
                    }
                }

                if !currentTx.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text(currentTx.note)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                if !currentTx.tags.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(currentTx.tags, id: \.self) { tag in
                                Text("#\(tag)")
                                    .font(.system(size: 11, weight: .semibold, design: .monospaced))
                                    .foregroundStyle(LiquidGlassTheme.Colors.indigo)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(LiquidGlassTheme.Colors.indigo.opacity(0.12))
                                    .clipShape(Capsule())
                            }
                        }
                    }
                }
            }
        }
    }

    private func metadataPill(icon: String, text: String) -> some View {
        HStack(spacing: 5) {
            Image(systemName: icon)
                .font(.system(size: 10))
            Text(text)
                .font(.system(size: 11, weight: .medium))
                .lineLimit(1)
        }
        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
        .padding(.horizontal, 9)
        .padding(.vertical, 5)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(Capsule())
    }

    // MARK: - Category & Learning
    private var categoryAndLearningSection: some View {
        let matchingSubs = store.subcategories.filter { $0.categoryId == currentTx.categoryId }
        return LiquidGlassCard(title: loc.category, icon: "tag.fill", iconColor: LiquidGlassTheme.Colors.indigo) {
            VStack(alignment: .leading, spacing: 12) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(store.categories) { cat in
                            let isSelected = currentTx.categoryId == cat.id
                            LiquidGlassPill(
                                title: loc.localizeCategory(cat.name),
                                icon: cat.icon,
                                isSelected: isSelected,
                                accentColor: Color(hex: cat.colorHex)
                            ) {
                                HapticFeedback.selection()
                                store.changeTransactionCategoryWithLearning(txId: currentTx.id, categoryId: cat.id, subcategoryId: nil)
                            }
                        }
                    }
                }

                if !matchingSubs.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(matchingSubs) { sub in
                                LiquidGlassPill(
                                    title: loc.localizeSubcategory(sub.name),
                                    icon: sub.icon,
                                    isSelected: currentTx.subcategoryId == sub.id,
                                    accentColor: LiquidGlassTheme.Colors.cyan
                                ) {
                                    HapticFeedback.selection()
                                    store.changeTransactionCategoryWithLearning(txId: currentTx.id, categoryId: currentTx.categoryId, subcategoryId: sub.id)
                                }
                            }
                        }
                    }
                }

                if let move = store.lastLearnedMove, move.editedTxId == currentTx.id {
                    HStack(spacing: 8) {
                        if !move.movedPastTransactions.isEmpty {
                            Button {
                                HapticFeedback.light()
                                store.revertLastLearnedMoveToSingle()
                            } label: {
                                Text(loc.onlyThisOne)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.amber)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                                    .clipShape(Capsule())
                            }
                        }

                        Button {
                            HapticFeedback.light()
                            store.undoLastLearnedMove()
                        } label: {
                            Text(loc.undoAction)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                                .clipShape(Capsule())
                        }
                    }
                }
            }
        }
    }

    // MARK: - Split Receipt
    private var splitReceiptSection: some View {
        LiquidGlassCard(title: loc.splitTransaction, icon: "scissors", iconColor: LiquidGlassTheme.Colors.purple) {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(ReceiptSplitter.presets) { preset in
                    Button {
                        HapticFeedback.success()
                        store.splitTransaction(currentTx, preset: preset)
                    } label: {
                        HStack {
                            Text(preset.localizedTitle(for: appState.selectedLanguage))
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            Spacer()
                            Image(systemName: "arrow.triangle.branch")
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.purple)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                }

                Button {
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        showingCustomSplit.toggle()
                    }
                } label: {
                    HStack {
                        Text(loc.splitCustom)
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                        Spacer()
                        Image(systemName: showingCustomSplit ? "chevron.up" : "chevron.down")
                            .font(.system(size: 11))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(.top, 4)
                }

                if showingCustomSplit {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("\(Int(primarySplitPercent))% / \(Int(100 - primarySplitPercent))%")
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Slider(value: $primarySplitPercent, in: 10...90, step: 5)
                            .tint(LiquidGlassTheme.Colors.purple)

                        Picker(loc.category, selection: $secondaryCategoryId) {
                            ForEach(store.categories.filter { $0.type == .expense }) { cat in
                                Text(loc.localizeCategory(cat.name)).tag(cat.id)
                            }
                        }

                        LiquidGlassButton(title: loc.apply, icon: "scissors", style: .primary()) {
                            let r1 = primarySplitPercent / 100.0
                            let r2 = 1.0 - r1
                            store.splitTransaction(currentTx, ratios: [r1, r2], secondaryCategoryId: secondaryCategoryId)
                            HapticFeedback.success()
                            showingCustomSplit = false
                        }
                    }
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
            }
        }
    }

    // MARK: - Grouping Section
    private var groupingSection: some View {
        let candidatePeers = store.transactions.filter {
            $0.id != currentTx.id && $0.splitParentId == nil
        }

        return LiquidGlassCard(title: loc.groupedBadge, icon: "square.stack.3d.up.fill", iconColor: LiquidGlassTheme.Colors.cyan) {
            VStack(alignment: .leading, spacing: 10) {
                if !children.isEmpty {
                    ForEach(children) { child in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(child.title)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Text(child.formattedAmount)
                                    .font(.system(size: 12, weight: .medium, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            Spacer()
                            Button {
                                HapticFeedback.light()
                                store.ungroupChild(id: child.id)
                            } label: {
                                Text(loc.ungroupTransaction)
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.amber)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    Button {
                        HapticFeedback.medium()
                        store.ungroupAll(parentId: currentTx.id)
                    } label: {
                        Text(loc.ungroupAll)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    }
                }

                if currentTx.splitParentId == nil && !candidatePeers.isEmpty {
                    Button {
                        withAnimation { showingAddToGroupPicker.toggle() }
                    } label: {
                        HStack {
                            Image(systemName: "plus.circle.fill")
                            Text(loc.addToGroup)
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                            Spacer()
                        }
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }

                    if showingAddToGroupPicker {
                        VStack(spacing: 6) {
                            ForEach(candidatePeers.prefix(6)) { peer in
                                Button {
                                    HapticFeedback.success()
                                    store.addTransactionsToGroup(parentId: currentTx.id, childIds: [peer.id])
                                    showingAddToGroupPicker = false
                                } label: {
                                    HStack {
                                        Text(peer.title)
                                            .font(.system(size: 12, weight: .medium))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                            .lineLimit(1)
                                        Spacer()
                                        Text(peer.formattedAmount)
                                            .font(.system(size: 12, weight: .bold, design: .rounded))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                    }
                                    .padding(10)
                                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // MARK: - Loan Section
    private var loanActionSection: some View {
        LiquidGlassCard(title: loc.navDebts, icon: "person.2.fill", iconColor: LiquidGlassTheme.Colors.amber) {
            VStack(alignment: .leading, spacing: 12) {
                if isLinkedLoan {
                    Button {
                        HapticFeedback.medium()
                        store.unlinkLoan(transactionId: currentTx.id)
                    } label: {
                        HStack {
                            Image(systemName: "link.badge.minus")
                            Text(loc.unlinkLoan)
                            Spacer()
                        }
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.amber)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                } else {
                    Button {
                        withAnimation { showingLoanForm.toggle() }
                    } label: {
                        HStack {
                            Image(systemName: "person.badge.plus")
                            Text(loc.markAsLoan)
                            Spacer()
                            Image(systemName: showingLoanForm ? "chevron.up" : "chevron.down")
                        }
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    if showingLoanForm {
                        Picker(loc.debtsTitle, selection: $loanType) {
                            ForEach(DebtType.allCases) { dt in
                                Text(dt.localizedName(for: appState.selectedLanguage)).tag(dt)
                            }
                        }
                        .pickerStyle(.segmented)

                        TextField(loc.debtCounterparty, text: $loanCounterparty)
                            .font(.system(size: 14))
                            .padding(10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                        Toggle(loc.debtDueDate, isOn: $hasLoanDueDate)
                            .tint(LiquidGlassTheme.Colors.amber)

                        if hasLoanDueDate {
                            DatePicker(loc.debtDueDate, selection: $loanDueDate, displayedComponents: .date)
                        }

                        LiquidGlassButton(title: loc.markAsLoan, icon: "checkmark", style: .primary()) {
                            store.markTransactionsAsLoan(
                                [currentTx],
                                type: loanType,
                                counterpartyName: loanCounterparty,
                                dueDate: hasLoanDueDate ? loanDueDate : nil
                            )
                            HapticFeedback.success()
                            showingLoanForm = false
                        }
                    }
                }
            }
        }
    }

    // MARK: - Analytics Toggle & Delete
    private var analyticsAndDeleteSection: some View {
        VStack(spacing: 12) {
            Toggle(isOn: Binding(
                get: { currentTx.isExcludedFromAnalytics },
                set: { newValue in
                    var updated = currentTx
                    updated.isExcludedFromAnalytics = newValue
                    store.editTransaction(updated)
                    HapticFeedback.selection()
                }
            )) {
                Text(loc.excludeFromBudget)
                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
            .tint(LiquidGlassTheme.Colors.amber)
            .padding(16)
            .liquidGlass(cornerRadius: 18)

            LiquidGlassButton(
                title: loc.deleteTransaction,
                icon: "trash.fill",
                style: .destructive,
                isFullWidth: true
            ) {
                showingDeleteConfirm = true
            }
        }
    }

    private func formattedDateTime(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        return formatter.string(from: date)
    }
}
