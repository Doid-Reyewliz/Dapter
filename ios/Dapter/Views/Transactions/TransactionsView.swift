//
//  TransactionsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Full Transactions ledger with search, filters, InternalTransferMatcher & SplitRefundMatcher
//  banners, TransactionGroup parent/child rows, multi-select Batch Edit & Group actions,
//  TransactionDetailView routing, and tombstone deletion.
//

import SwiftUI

public struct TransactionsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    // Search & Filter States
    @State private var searchText: String = ""
    @State private var selectedTypeFilter: TransactionType? = nil
    @State private var selectedBankFilter: String? = nil
    @State private var selectedDateRange: DateRangeFilter = .allTime

    // Multi-Select & Batch Mode
    @State private var isSelectionMode: Bool = false
    @State private var selectedIds: Set<UUID> = []
    @State private var showingBatchEditSheet: Bool = false

    // Delete Confirmation
    @State private var transactionToDelete: Transaction? = nil
    @State private var isShowingDeleteConfirmation: Bool = false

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

    private var hasActiveFilters: Bool {
        !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
        selectedTypeFilter != nil ||
        selectedBankFilter != nil ||
        selectedDateRange != .allTime
    }

    private var childrenMap: [UUID: [Transaction]] {
        TransactionGroup.groupedChildrenMap(from: store.transactions)
    }

    private var transferPairs: [InternalTransferPair] {
        InternalTransferMatcher.findTransferPairs(transactions: store.transactions)
    }

    private var splitRefundCandidates: [SplitRefundCandidate] {
        SplitRefundMatcher.findCandidates(transactions: store.transactions)
    }

    public var body: some View {
        ZStack(alignment: .bottom) {
            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 16) {
                    // 1. Screen Header
                    screenHeader
                        .padding(.horizontal, 20)
                        .padding(.top, 12)

                    // 2. Smart Match Banners (Internal Transfers & Split Refunds)
                    if !transferPairs.isEmpty || !splitRefundCandidates.isEmpty {
                        smartMatchBanners
                            .padding(.horizontal, 20)
                    }

                    // 3. Glass Search Bar Capsule
                    searchBarCapsule
                        .padding(.horizontal, 20)

                    // 4. Multi-Criteria Filter Chips Row
                    filterChipsRow

                    // 5. Summary Bar
                    summaryMetricsBar
                        .padding(.horizontal, 20)

                    // 6. Grouped Transaction List or Honest Empty State
                    if filteredTransactions.isEmpty {
                        emptyStateView
                            .padding(.horizontal, 20)
                            .padding(.top, 28)
                    } else {
                        groupedTransactionSections
                            .padding(.horizontal, 20)
                    }

                    Spacer().frame(height: isSelectionMode && !selectedIds.isEmpty ? 150 : 84)
                }
            }

            // Floating Batch Action Bar
            if isSelectionMode && !selectedIds.isEmpty {
                batchActionBar
                    .padding(.horizontal, 20)
                    .padding(.bottom, 82)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .sheet(isPresented: $showingBatchEditSheet) {
            BatchEditSheet(transactionIds: Array(selectedIds)) {
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    selectedIds.removeAll()
                    isSelectionMode = false
                }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .confirmationDialog(
            loc.confirmDeleteTitle,
            isPresented: $isShowingDeleteConfirmation,
            titleVisibility: .visible
        ) {
            Button(loc.delete, role: .destructive) {
                if let tx = transactionToDelete {
                    HapticFeedback.heavy()
                    store.deleteTransactionWithTombstone(id: tx.id)
                }
            }
            Button(loc.cancel, role: .cancel) {}
        } message: {
            Text(loc.confirmDeleteMessage)
        }
        .onAppear {
            consumePendingTransactionFilter()
        }
        .onChange(of: appState.pendingTransactionFilter) { _, _ in
            consumePendingTransactionFilter()
        }
    }

    private func consumePendingTransactionFilter() {
        guard let pending = appState.pendingTransactionFilter?.trimmingCharacters(in: .whitespacesAndNewlines),
              !pending.isEmpty else {
            return
        }
        searchText = pending
        selectedTypeFilter = nil
        selectedBankFilter = nil
        selectedDateRange = .allTime
        appState.pendingTransactionFilter = nil
    }

    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navTransactions)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text("\(filteredTransactions.count) \(loc.totalTxCount)")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            // Multi-Select Toggle
            Button {
                HapticFeedback.selection()
                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                    isSelectionMode.toggle()
                    if !isSelectionMode {
                        selectedIds.removeAll()
                    }
                }
            } label: {
                Image(systemName: isSelectionMode ? "checkmark.circle.fill" : "checklist")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(isSelectionMode ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textPrimary)
                    .frame(width: 36, height: 36)
                    .background(isSelectionMode ? LiquidGlassTheme.Colors.cyan.opacity(0.16) : LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))

            // Add Transaction Button
            Button {
                HapticFeedback.light()
                appState.isShowingRapidAddSheet = true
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

            DapterHeaderUtilityButtons()
        }
    }

    // MARK: - 2. Smart Match Banners
    private var smartMatchBanners: some View {
        VStack(spacing: 10) {
            if let pair = transferPairs.first {
                let formatted = CurrencyService.shared.format(amount: pair.expenseTransaction.amount, currency: pair.expenseTransaction.currency, maximumFractionDigits: 0)
                HStack(spacing: 12) {
                    Image(systemName: "arrow.left.arrow.right.circle.fill")
                        .font(.system(size: 22))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(internalTransferMatchTitle)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text("\(pair.expenseTransaction.bankSource) → \(pair.incomeTransaction.bankSource) • \(formatted)")
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .lineLimit(1)
                    }

                    Spacer()

                    Button {
                        HapticFeedback.success()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            store.applyInternalTransferPair(pair)
                        }
                    } label: {
                        Text(mergeLabel)
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(LiquidGlassTheme.Colors.cyan)
                            .clipShape(Capsule())
                    }
                }
                .padding(12)
                .liquidGlass(cornerRadius: 16, strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.35))
            }

            if let candidate = splitRefundCandidates.first {
                let refundFmt = CurrencyService.shared.format(amount: candidate.totalRefund, currency: candidate.parentExpense.currency, maximumFractionDigits: 0)
                let netFmt = CurrencyService.shared.format(amount: candidate.adjustedExpenseAmount, currency: candidate.parentExpense.currency, maximumFractionDigits: 0)
                HStack(spacing: 12) {
                    Image(systemName: "arrow.triangle.merge")
                        .font(.system(size: 20))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(splitRefundMatchTitle)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text("\(candidate.parentExpense.title) (-\(refundFmt) → \(netFmt))")
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .lineLimit(1)
                    }

                    Spacer()

                    Button {
                        HapticFeedback.success()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            store.applySplitRefundCandidate(candidate)
                        }
                    } label: {
                        Text(loc.groupTransactions)
                            .font(.system(size: 11, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(LiquidGlassTheme.Colors.emerald)
                            .clipShape(Capsule())
                    }
                }
                .padding(12)
                .liquidGlass(cornerRadius: 16, strokeColor: LiquidGlassTheme.Colors.emerald.opacity(0.35))
            }
        }
    }

    // MARK: - 3. Search Bar Capsule
    private var searchBarCapsule: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(LiquidGlassTheme.Colors.cyan)

            TextField(loc.searchPlaceholder, text: $searchText)
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                .tint(LiquidGlassTheme.Colors.cyan)

            if !searchText.isEmpty {
                Button {
                    searchText = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 14))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .liquidGlass(cornerRadius: LiquidGlassTheme.Radii.pill)
    }

    // MARK: - 4. Filter Chips
    private var filterChipsRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                LiquidGlassPill(
                    title: loc.filterAll,
                    isSelected: selectedTypeFilter == nil && selectedBankFilter == nil,
                    accentColor: LiquidGlassTheme.Colors.cyan
                ) {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedTypeFilter = nil
                        selectedBankFilter = nil
                    }
                }

                LiquidGlassPill(
                    title: loc.expense,
                    icon: "arrow.up.right",
                    isSelected: selectedTypeFilter == .expense,
                    accentColor: LiquidGlassTheme.Colors.crimson
                ) {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedTypeFilter = selectedTypeFilter == .expense ? nil : .expense
                    }
                }

                LiquidGlassPill(
                    title: loc.income,
                    icon: "arrow.down.left",
                    isSelected: selectedTypeFilter == .income,
                    accentColor: LiquidGlassTheme.Colors.emerald
                ) {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedTypeFilter = selectedTypeFilter == .income ? nil : .income
                    }
                }

                LiquidGlassPill(
                    title: loc.transfer,
                    icon: "arrow.left.arrow.right",
                    isSelected: selectedTypeFilter == .transfer,
                    accentColor: LiquidGlassTheme.Colors.indigo
                ) {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedTypeFilter = selectedTypeFilter == .transfer ? nil : .transfer
                    }
                }

                ForEach(["Kaspi Bank", "Freedom Bank", "Halyk Bank", "Bank CenterCredit"], id: \.self) { bank in
                    let shortName = bank.replacingOccurrences(of: " Bank", with: "").replacingOccurrences(of: "Bank CenterCredit", with: "BCC")
                    LiquidGlassPill(
                        title: shortName,
                        isSelected: selectedBankFilter == bank,
                        accentColor: LiquidGlassTheme.Colors.indigo
                    ) {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                            selectedBankFilter = selectedBankFilter == bank ? nil : bank
                        }
                    }
                }
            }
            .padding(.horizontal, 20)
        }
    }

    // MARK: - 5. Summary Metrics Bar
    private var summaryMetricsBar: some View {
        HStack {
            HStack(spacing: 6) {
                Text(filteredTotalTitle)
                    .font(.system(size: 13, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                Text(isHidden ? "••••" : formattedFilteredTotal)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(filteredTotalColor)
            }

            Spacer()

            Menu {
                ForEach(DateRangeFilter.allCases) { range in
                    Button {
                        selectedDateRange = range
                    } label: {
                        HStack {
                            Text(rangeTitle(for: range))
                            if selectedDateRange == range {
                                Image(systemName: "checkmark")
                            }
                        }
                    }
                }
            } label: {
                HStack(spacing: 4) {
                    Text(rangeTitle(for: selectedDateRange))
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                    Image(systemName: "chevron.down")
                        .font(.system(size: 10, weight: .bold))
                }
                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    // MARK: - 6. Grouped Transaction Sections
    private var groupedTransactionSections: some View {
        let cMap = childrenMap
        return LazyVStack(spacing: 18) {
            ForEach(groupedDates, id: \.self) { dateGroupKey in
                let transactionsInGroup = groupedTransactionsDict[dateGroupKey] ?? []

                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text(dateGroupKey)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .textCase(.uppercase)
                            .tracking(0.5)

                        Spacer()

                        let daySum = transactionsInGroup.reduce(0.0) { sum, tx in
                            let net = TransactionGroup.calculateNetAmount(parent: tx, children: cMap[tx.id] ?? [])
                            let converted = CurrencyService.shared.convert(amount: net, from: tx.currency, to: primaryCurrency)
                            return tx.type == .expense ? sum - converted : (tx.type == .income ? sum + converted : sum)
                        }
                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: daySum, currency: primaryCurrency, showSign: true, maximumFractionDigits: 0))
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(daySum >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textSecondary)
                    }
                    .padding(.horizontal, 4)

                    VStack(spacing: 8) {
                        ForEach(transactionsInGroup) { tx in
                            let children = cMap[tx.id] ?? []
                            TransactionRowView(
                                transaction: tx,
                                children: children,
                                isBalanceHidden: isHidden,
                                isSelectionMode: isSelectionMode,
                                isSelected: selectedIds.contains(tx.id)
                            ) {
                                if isSelectionMode {
                                    HapticFeedback.selection()
                                    if selectedIds.contains(tx.id) {
                                        selectedIds.remove(tx.id)
                                    } else {
                                        selectedIds.insert(tx.id)
                                    }
                                } else {
                                    appState.openRoute(.transactionDetail(tx))
                                }
                            }
                            .contextMenu {
                                Button {
                                    appState.openRoute(.transactionDetail(tx))
                                } label: {
                                    Label(loc.transactionDetails, systemImage: "info.circle")
                                }

                                Button {
                                    isSelectionMode = true
                                    selectedIds.insert(tx.id)
                                } label: {
                                    Label(loc.batchEdit, systemImage: "checklist")
                                }

                                Button(role: .destructive) {
                                    transactionToDelete = tx
                                    isShowingDeleteConfirmation = true
                                } label: {
                                    Label(loc.delete, systemImage: "trash")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // MARK: - Batch Action Bar
    private var batchActionBar: some View {
        HStack(spacing: 10) {
            Text("\(loc.selectedCountLabel): \(selectedIds.count)")
                .font(.system(size: 13, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            Spacer()

            if selectedIds.count >= 2 {
                Button {
                    let ordered = filteredTransactions.filter { selectedIds.contains($0.id) }
                    if let parent = ordered.first {
                        let childIds = ordered.dropFirst().map { $0.id }
                        store.addTransactionsToGroup(parentId: parent.id, childIds: childIds)
                        HapticFeedback.success()
                        withAnimation {
                            selectedIds.removeAll()
                            isSelectionMode = false
                        }
                    }
                } label: {
                    Text(loc.groupTransactions)
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.purple)
                        .clipShape(Capsule())
                }
            }

            Button {
                showingBatchEditSheet = true
            } label: {
                Text(loc.batchEdit)
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(LiquidGlassTheme.Gradients.brandPrimary)
                    .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .liquidGlass(cornerRadius: 22, strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.45))
    }

    // MARK: - Honest Empty State View
    private var emptyStateView: some View {
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                    .frame(width: 76, height: 76)

                Image(systemName: hasActiveFilters ? "magnifyingglass" : "tray.fill")
                    .font(.system(size: 32))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }

            Text(loc.noTransactionsFound)
                .font(.system(size: 17, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            if hasActiveFilters {
                Button {
                    HapticFeedback.light()
                    withAnimation {
                        searchText = ""
                        selectedTypeFilter = nil
                        selectedBankFilter = nil
                        selectedDateRange = .allTime
                    }
                } label: {
                    Text(resetFiltersLabel)
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .liquidGlassPill(strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.35), isInteractive: true)
                }
            } else {
                LiquidGlassButton(
                    title: loc.addTransaction,
                    icon: "plus",
                    style: .primary(),
                    isFullWidth: false
                ) {
                    appState.isShowingRapidAddSheet = true
                }
            }
        }
        .padding(.vertical, 36)
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity)
        .liquidGlass(cornerRadius: 24)
    }

    // MARK: - Computed Filtering & Grouping

    private var filteredTransactions: [Transaction] {
        store.transactions.filter { tx in
            // Only show top-level transactions (grouped children live under parent)
            guard tx.splitParentId == nil else { return false }

            if !searchText.isEmpty {
                let term = searchText.lowercased()
                let matchesTitle = tx.title.lowercased().contains(term)
                let matchesNote = tx.note.lowercased().contains(term)
                let matchesBank = tx.bankSource.lowercased().contains(term)
                let matchesTag = tx.tags.contains(where: { $0.lowercased().contains(term) })
                if !matchesTitle && !matchesNote && !matchesBank && !matchesTag {
                    return false
                }
            }

            if let typeFilter = selectedTypeFilter, tx.type != typeFilter {
                return false
            }

            if let bankFilter = selectedBankFilter, !tx.bankSource.localizedCaseInsensitiveContains(bankFilter) {
                return false
            }

            let calendar = Calendar.current
            let now = Date()
            switch selectedDateRange {
            case .allTime:
                break
            case .today:
                if !calendar.isDateInToday(tx.date) { return false }
            case .thisWeek:
                if !calendar.isDate(tx.date, equalTo: now, toGranularity: .weekOfYear) { return false }
            case .thisMonth:
                if !calendar.isDate(tx.date, equalTo: now, toGranularity: .month) { return false }
            }

            return true
        }
    }

    private var groupedTransactionsDict: [String: [Transaction]] {
        Dictionary(grouping: filteredTransactions) { tx in
            formatDateGroupHeader(tx.date)
        }
    }

    private var groupedDates: [String] {
        var orderedKeys: [String] = []
        for tx in filteredTransactions {
            let key = formatDateGroupHeader(tx.date)
            if !orderedKeys.contains(key) {
                orderedKeys.append(key)
            }
        }
        return orderedKeys
    }

    private func formatDateGroupHeader(_ date: Date) -> String {
        let calendar = Calendar.current
        if calendar.isDateInToday(date) {
            return loc.today
        } else if calendar.isDateInYesterday(date) {
            return loc.yesterday
        } else {
            let formatter = DateFormatter()
            formatter.locale = Locale(identifier: appState.selectedLanguage.code)
            formatter.dateFormat = "d MMMM, EEEE"
            return formatter.string(from: date).capitalized
        }
    }

    private var filteredTotalAmount: Double {
        let cMap = childrenMap
        return filteredTransactions.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: cMap[tx.id] ?? [])
            let converted = CurrencyService.shared.convert(amount: net, from: tx.currency, to: primaryCurrency)
            return tx.type == .expense ? sum - converted : (tx.type == .income ? sum + converted : sum)
        }
    }

    private var formattedFilteredTotal: String {
        CurrencyService.shared.format(amount: filteredTotalAmount, currency: primaryCurrency, showSign: true, maximumFractionDigits: 0)
    }

    private var filteredTotalColor: Color {
        filteredTotalAmount >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.crimson
    }

    private func rangeTitle(for range: DateRangeFilter) -> String {
        switch range {
        case .allTime: return loc.allTime
        case .today: return loc.today
        case .thisWeek: return loc.thisWeek
        case .thisMonth: return loc.thisMonth
        }
    }

    private var filteredTotalTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Итого по фильтру:"
        case .kk: return "Сүзгі бойынша:"
        case .en: return "Filtered Total:"
        }
    }

    private var internalTransferMatchTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Найден внутренний перевод"
        case .kk: return "Ішкі аударым табылды"
        case .en: return "Internal Transfer Match"
        }
    }

    private var splitRefundMatchTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Найден возврат по сплиту"
        case .kk: return "Бөлу қайтарымы табылды"
        case .en: return "Split Refund Match"
        }
    }

    private var mergeLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Объединить"
        case .kk: return "Біріктіру"
        case .en: return "Merge"
        }
    }

    private var resetFiltersLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Сбросить фильтры"
        case .kk: return "Сүзгілерді тазалау"
        case .en: return "Reset Filters"
        }
    }
}

public enum DateRangeFilter: String, CaseIterable, Identifiable {
    case allTime = "all_time"
    case today = "today"
    case thisWeek = "this_week"
    case thisMonth = "this_month"

    public var id: String { rawValue }
}
