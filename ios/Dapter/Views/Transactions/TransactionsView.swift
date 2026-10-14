//
//  TransactionsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Full Transactions ledger with real-time glass search capsule,
//  multi-criteria filter chips (Type, Bank, Date range), grouped date sections,
//  swipe-to-delete with balance restoration, and rapid transaction sheet launch.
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
    
    // Action sheet states
    @State private var transactionToDelete: Transaction? = nil
    @State private var isShowingDeleteConfirmation: Bool = false
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 18) {
                // 1. Screen Header
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
                
                // 2. Glass Search Bar Capsule
                searchBarCapsule
                    .padding(.horizontal, 20)
                
                // 3. Multi-Criteria Filter Chips Row
                filterChipsRow
                
                // 4. Summary Bar (Total Count & Net Sum)
                summaryMetricsBar
                    .padding(.horizontal, 20)
                
                // 5. Grouped Transaction List
                if filteredTransactions.isEmpty {
                    emptyStateView
                        .padding(.horizontal, 20)
                        .padding(.top, 40)
                } else {
                    groupedTransactionSections
                        .padding(.horizontal, 20)
                }
                
                // Bottom spacing for tab bar dock
                Spacer().frame(height: 80)
            }
        }
        .confirmationDialog(
            loc.confirmDeleteTitle,
            isPresented: $isShowingDeleteConfirmation,
            titleVisibility: .visible
        ) {
            Button(loc.delete, role: .destructive) {
                if let tx = transactionToDelete {
                    HapticFeedback.heavy()
                    store.deleteTransaction(id: tx.id)
                }
            }
            Button(loc.cancel, role: .cancel) {}
        } message: {
            Text(loc.confirmDeleteMessage)
        }
    }
    
    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navTransactions)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                
                Text("\(filteredTransactions.count) \(loc.totalTxCount)")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            
            Spacer()
            
            // Add Transaction Button
            Button(action: {
                HapticFeedback.light()
                appState.isShowingRapidAddSheet = true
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
    
    // MARK: - 2. Search Bar Capsule
    private var searchBarCapsule: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
            
            TextField(loc.searchPlaceholder, text: $searchText)
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(Color.white)
                .tint(LiquidGlassTheme.Colors.cyan)
            
            if !searchText.isEmpty {
                Button(action: {
                    searchText = ""
                }) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 14))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background {
            Capsule()
                .fill(.ultraThinMaterial)
                .overlay(Capsule().fill(Color.white.opacity(0.06)))
        }
        .overlay(Capsule().strokeBorder(Color.white.opacity(0.14), lineWidth: 0.8))
        .clipShape(Capsule())
    }
    
    // MARK: - 3. Filter Chips
    private var filterChipsRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                // "All" filter chip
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
                
                // Expense filter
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
                
                // Income filter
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
                
                // Banks Filters
                ForEach(["Kaspi Bank", "Freedom Bank", "Halyk Bank", "Bank CenterCredit"], id: \.self) { bank in
                    let shortName = bank.replacingOccurrences(of: " Bank", with: "").replacingOccurrences(of: "Bank CenterCredit", with: "BCC")
                    let isSelected = selectedBankFilter == bank
                    
                    LiquidGlassPill(
                        title: shortName,
                        isSelected: isSelected,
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
    
    // MARK: - 4. Summary Metrics Bar
    private var summaryMetricsBar: some View {
        HStack {
            HStack(spacing: 6) {
                Text(appState.selectedLanguage == .ru ? "Итого по фильтру:" : "Filtered Total:")
                    .font(.system(size: 13, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Text(formattedFilteredTotal)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(filteredTotalColor)
            }
            
            Spacer()
            
            // Date range filter menu
            Menu {
                ForEach(DateRangeFilter.allCases) { range in
                    Button(action: {
                        selectedDateRange = range
                    }) {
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
                .background(Color.white.opacity(0.06))
                .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(Color.white.opacity(0.03))
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
    
    // MARK: - 5. Grouped Transaction Sections
    private var groupedTransactionSections: some View {
        LazyVStack(spacing: 18) {
            ForEach(groupedDates, id: \.self) { dateGroupKey in
                let transactionsInGroup = groupedTransactionsDict[dateGroupKey] ?? []
                
                VStack(alignment: .leading, spacing: 10) {
                    // Date Section Header
                    HStack {
                        Text(dateGroupKey)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .textCase(.uppercase)
                            .tracking(0.5)
                        
                        Spacer()
                        
                        let daySum = transactionsInGroup.reduce(0.0) { sum, tx in
                            tx.type == .expense ? sum - tx.amount : sum + tx.amount
                        }
                        Text(CurrencyService.shared.format(amount: daySum, currency: "KZT", showSign: true))
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(daySum >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textSecondary)
                    }
                    .padding(.horizontal, 4)
                    
                    // Transaction Rows with Swipe Actions
                    VStack(spacing: 8) {
                        ForEach(transactionsInGroup) { tx in
                            TransactionRowView(transaction: tx)
                                .contextMenu {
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
    
    // MARK: - Empty State View
    private var emptyStateView: some View {
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(Color.white.opacity(0.04))
                    .frame(width: 80, height: 80)
                
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 36))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
            
            Text(loc.noTransactionsFound)
                .font(.system(size: 17, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            
            Text(appState.selectedLanguage == .ru ? "Попробуйте изменить параметры поиска или фильтров" : "Try changing search terms or filter filters")
                .font(.system(size: 13, weight: .regular))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .multilineTextAlignment(.center)
        }
        .padding(.vertical, 40)
        .frame(maxWidth: .infinity)
        .liquidGlass(cornerRadius: 24)
    }
    
    // MARK: - Computed Filtering & Grouping
    
    private var filteredTransactions: [Transaction] {
        store.transactions.filter { tx in
            // Search text
            if !searchText.isEmpty {
                let term = searchText.lowercased()
                let matchesTitle = tx.title.lowercased().contains(term)
                let matchesNote = tx.note.lowercased().contains(term)
                let matchesBank = tx.bankSource.lowercased().contains(term)
                if !matchesTitle && !matchesNote && !matchesBank {
                    return false
                }
            }
            
            // Type filter
            if let typeFilter = selectedTypeFilter, tx.type != typeFilter {
                return false
            }
            
            // Bank filter
            if let bankFilter = selectedBankFilter, !tx.bankSource.localizedCaseInsensitiveContains(bankFilter) {
                return false
            }
            
            // Date Range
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
            switch appState.selectedLanguage {
            case .ru: formatter.locale = Locale(identifier: "ru_RU")
            case .kk: formatter.locale = Locale(identifier: "kk_KZ")
            case .en: formatter.locale = Locale(identifier: "en_US")
            }
            formatter.dateFormat = "d MMMM, EEEE"
            return formatter.string(from: date).capitalized
        }
    }
    
    private var formattedFilteredTotal: String {
        let total = filteredTransactions.reduce(0.0) { sum, tx in
            tx.type == .expense ? sum - tx.amount : (tx.type == .income ? sum + tx.amount : sum)
        }
        return CurrencyService.shared.format(amount: total, currency: "KZT", showSign: true)
    }
    
    private var filteredTotalColor: Color {
        let total = filteredTransactions.reduce(0.0) { sum, tx in
            tx.type == .expense ? sum - tx.amount : (tx.type == .income ? sum + tx.amount : sum)
        }
        return total >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.crimson
    }
    
    private func rangeTitle(for range: DateRangeFilter) -> String {
        switch range {
        case .allTime: return loc.allTime
        case .today: return loc.today
        case .thisWeek: return loc.thisWeek
        case .thisMonth: return loc.thisMonth
        }
    }
}

// MARK: - Date Range Enum
public enum DateRangeFilter: String, CaseIterable, Identifiable {
    case allTime = "all_time"
    case today = "today"
    case thisWeek = "this_week"
    case thisMonth = "this_month"
    
    public var id: String { rawValue }
}
