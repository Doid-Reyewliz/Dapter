//
//  MonthlyRecapView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Interactive 5-Card Monthly Recap Story Viewer:
//  - Month/Year switcher
//  - MonthlyRecapEngine computation
//  - Privacy Mode masking toggle
//  - PNG Poster export (RecapImageExporter.renderPosterPngData) & A4 PDF export (RecapPdfExporter.generateRecapPdfData)
//  - Cross-platform share/save (UIActivityViewController on iOS / NSSavePanel on macOS)
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct MonthlyRecapView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var selectedYear: Int = Calendar.current.component(.year, from: Date())
    @State private var selectedMonth: Int = Calendar.current.component(.month, from: Date())
    @State private var isYearlyMode: Bool = false
    @State private var currentCardIndex: Int = 0
    @State private var isPrivateMode: Bool = false
    @State private var exportedFileURL: URL? = nil
    @State private var exportFeedback: String? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var recap: MonthlyRecapData {
        if isYearlyMode {
            return MonthlyRecapEngine.computeYearlyRecap(
                year: selectedYear,
                transactions: store.transactions,
                categories: store.categories,
                accounts: store.accounts,
                displayCurrency: store.userProfile.primaryCurrency,
                language: appState.selectedLanguage
            )
        }
        return MonthlyRecapEngine.computeMonthlyRecap(
            transactions: store.transactions,
            categories: store.categories,
            year: selectedYear,
            month: selectedMonth,
            primaryCurrency: store.userProfile.primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    private var recapInsight: CachedAiInsight? {
        AiFinancialInsightEngine.shared.getRecapInsight(
            recap: recap,
            language: appState.selectedLanguage,
            mascotKey: store.userProfile.aiMascotRaw
        )
    }

    private var posterSnapshot: RecapPosterTextSnapshot {
        RecapImageExporter.buildPosterTextSnapshot(
            recapData: recap,
            isPrivateMode: isPrivateMode,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            VStack(spacing: 14) {
                headerBar
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                recapModePicker
                    .padding(.horizontal, 20)

                monthSwitcherBar
                    .padding(.horizontal, 20)

                if recap.totalTransactionCount == 0 {
                    emptyRecapCard
                        .padding(.horizontal, 20)
                    Spacer()
                } else {
                    if let insight = recapInsight {
                        recapInsightCard(insight)
                            .padding(.horizontal, 20)
                    }

                    storyProgressIndicators
                        .padding(.horizontal, 20)

                    storyPager
                        .frame(maxHeight: 420)

                    exportActionsBar
                        .padding(.horizontal, 20)
                }

                if let feedback = exportFeedback {
                    Text(feedback)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        .padding(.horizontal, 20)
                }

                Spacer(minLength: 10)
            }
        }
        .onAppear {
            isPrivateMode = appState.isPrivacyModeEnabled || store.userProfile.isPrivacyModeEnabled
        }
        #if canImport(UIKit)
        .sheet(item: Binding(
            get: { exportedFileURL.map { RecapShareItem(url: $0) } },
            set: { if $0 == nil { exportedFileURL = nil } }
        )) { item in
            RecapActivityShareSheet(items: [item.url])
        }
        #endif
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(isYearlyMode ? loc.recapYearlyTitle : loc.monthlyRecapTitle)
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(recap.monthDisplayName)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
            }

            Spacer()

            Button {
                HapticFeedback.selection()
                isPrivateMode.toggle()
            } label: {
                Image(systemName: isPrivateMode ? "eye.slash.fill" : "eye.fill")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(isPrivateMode ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.textSecondary)
                    .padding(9)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
            }
            .buttonStyle(PlainButtonStyle())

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

    // MARK: - Mode Switcher (Monthly / Yearly)

    private var recapModePicker: some View {
        HStack(spacing: 6) {
            modePillButton(title: loc.recapMonthlyTab, selected: !isYearlyMode) {
                isYearlyMode = false
            }
            modePillButton(title: loc.recapYearlyTab, selected: isYearlyMode) {
                isYearlyMode = true
            }
        }
        .padding(4)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
    }

    private func modePillButton(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button {
            HapticFeedback.selection()
            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                action()
            }
        } label: {
            Text(title)
                .font(.system(size: 13, weight: selected ? .bold : .medium, design: .rounded))
                .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                .frame(maxWidth: .infinity)
                .frame(height: 34)
                .background {
                    if selected {
                        Capsule()
                            .fill(LiquidGlassTheme.Gradients.brandPrimary)
                    }
                }
        }
        .buttonStyle(PlainButtonStyle())
    }

    // MARK: - AI Recap Insight Card

    private func recapInsightCard(_ insight: CachedAiInsight) -> some View {
        let accent = insight.persona.accentColor
        return HStack(spacing: 12) {
            DapyAiMascotView(
                persona: insight.persona,
                mood: .happy,
                size: 38,
                isAnimated: false,
                showShadow: false
            )

            VStack(alignment: .leading, spacing: 2) {
                Text(insight.headline)
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(accent)
                    .lineLimit(1)
                Text(insight.body)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer(minLength: 0)
        }
        .padding(12)
        .liquidGlass(cornerRadius: 18, strokeColor: accent.opacity(0.32))
    }

    // MARK: - Month / Year Switcher

    private var monthSwitcherBar: some View {
        HStack {
            Button {
                HapticFeedback.selection()
                shiftPeriod(by: -1)
            } label: {
                Image(systemName: "chevron.left")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .padding(10)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
            }
            .buttonStyle(PlainButtonStyle())

            Spacer()

            Text(recap.monthDisplayName)
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            Spacer()

            Button {
                HapticFeedback.selection()
                shiftPeriod(by: 1)
            } label: {
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .padding(10)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
            }
            .buttonStyle(PlainButtonStyle())
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .liquidGlass(cornerRadius: 20)
    }

    private func shiftPeriod(by delta: Int) {
        if isYearlyMode {
            selectedYear = max(2000, selectedYear + delta)
            return
        }
        var comps = DateComponents()
        comps.year = selectedYear
        comps.month = selectedMonth
        comps.day = 15
        let cal = Calendar(identifier: .gregorian)
        if let date = cal.date(from: comps),
           let shifted = cal.date(byAdding: .month, value: delta, to: date) {
            selectedYear = cal.component(.year, from: shifted)
            selectedMonth = cal.component(.month, from: shifted)
        }
    }

    // MARK: - Story Progress Indicators

    private var storyProgressIndicators: some View {
        HStack(spacing: 6) {
            ForEach(0..<5, id: \.self) { index in
                Button {
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        currentCardIndex = index
                    }
                } label: {
                    Capsule()
                        .fill(index == currentCardIndex ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.glassFillSubtle)
                        .frame(height: 5)
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
    }

    // MARK: - 5-Card Story Pager

    private var storyPager: some View {
        let tabView = TabView(selection: $currentCardIndex) {
            overviewCard.padding(.horizontal, 20).tag(0)
            savingsCard.padding(.horizontal, 20).tag(1)
            topCategoriesCard.padding(.horizontal, 20).tag(2)
            largestExpenseCard.padding(.horizontal, 20).tag(3)
            sharePreviewCard.padding(.horizontal, 20).tag(4)
        }

        #if os(iOS)
        return tabView.tabViewStyle(.page(indexDisplayMode: .never))
        #else
        return tabView
        #endif
    }

    private var overviewCard: some View {
        LiquidGlassCard(accentColor: LiquidGlassTheme.Colors.cyan) {
            VStack(alignment: .leading, spacing: 18) {
                Text(recap.monthDisplayName.uppercased())
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)

                VStack(alignment: .leading, spacing: 4) {
                    Text(loc.recapSavingsSummary)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    Text(posterSnapshot.netBalanceText)
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(recap.netBalance >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.crimson)
                }

                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(loc.income)
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Text(posterSnapshot.totalIncomeText)
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                    VStack(alignment: .leading, spacing: 4) {
                        Text(loc.expense)
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Text(posterSnapshot.totalExpensesText)
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }

                Text("\(recap.totalTransactionCount) \(loc.totalTxCount)")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                Spacer(minLength: 0)
            }
        }
    }

    private var savingsCard: some View {
        LiquidGlassCard(accentColor: LiquidGlassTheme.Colors.emerald) {
            VStack(alignment: .leading, spacing: 18) {
                Text(loc.savingsRate)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)

                Text(String(format: "%.1f%%", locale: Locale(identifier: appState.selectedLanguage.code), recap.savingsRate))
                    .font(.system(size: 46, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                VStack(alignment: .leading, spacing: 4) {
                    Text(loc.dailyAverage)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    let avgText = isPrivateMode
                        ? "••••"
                        : CurrencyService.shared.format(amount: recap.dailyAverageSpending, currency: store.userProfile.primaryCurrency, maximumFractionDigits: 0)
                    Text("\(avgText) / \(loc.perDay)")
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

                Spacer(minLength: 0)
            }
        }
    }

    private var topCategoriesCard: some View {
        LiquidGlassCard(accentColor: LiquidGlassTheme.Colors.indigo) {
            VStack(alignment: .leading, spacing: 12) {
                Text(loc.topCategories)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                if recap.topCategories.isEmpty {
                    Text(loc.recapNoData)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                } else {
                    ForEach(recap.topCategories) { item in
                        let catColor = Color(hex: item.colorHex)
                        let ratio = min(max(item.percentageOfTotal / 100.0, 0.0), 1.0)
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Image(systemName: item.iconName)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(catColor)
                                Text(item.categoryName)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Spacer()
                                let amt = isPrivateMode
                                    ? "••••"
                                    : CurrencyService.shared.format(amount: item.amount, currency: store.userProfile.primaryCurrency, maximumFractionDigits: 0)
                                Text("\(amt) (\(Int(item.percentageOfTotal.rounded()))%)")
                                    .font(.system(size: 12, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }

                            GeometryReader { geo in
                                ZStack(alignment: .leading) {
                                    Capsule()
                                        .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                        .frame(height: 6)
                                    if ratio > 0 {
                                        Capsule()
                                            .fill(catColor)
                                            .frame(width: geo.size.width * ratio, height: 6)
                                    }
                                }
                            }
                            .frame(height: 6)
                        }
                    }
                }

                Spacer(minLength: 0)
            }
        }
    }

    private var largestExpenseCard: some View {
        LiquidGlassCard(accentColor: LiquidGlassTheme.Colors.amber) {
            VStack(alignment: .leading, spacing: 16) {
                Text(loc.recapLargestExpense)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.amber)

                if let largest = recap.largestExpense {
                    Text(largest.title)
                        .font(.system(size: 24, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    Text(isPrivateMode ? "••••" : CurrencyService.shared.format(amount: largest.amount, currency: largest.currency))
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)

                    Text(formattedDate(largest.date))
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                } else {
                    Text("—")
                        .font(.system(size: 32, weight: .bold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Spacer(minLength: 0)
            }
        }
    }

    private var sharePreviewCard: some View {
        LiquidGlassCard(accentColor: LiquidGlassTheme.Colors.purple) {
            VStack(alignment: .leading, spacing: 12) {
                Text(posterSnapshot.headerTitle)
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)

                Text(posterSnapshot.netBalanceText)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                HStack(spacing: 12) {
                    Text(posterSnapshot.savingsRateText)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    Text(posterSnapshot.transactionCountText)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Divider().opacity(0.25)

                ForEach(posterSnapshot.categoryRows, id: \.rankAndName) { row in
                    HStack {
                        Text(row.rankAndName)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Text(row.amountAndShare)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                Spacer(minLength: 0)

                Text(posterSnapshot.footerText)
                    .font(.system(size: 11))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
        }
    }

    // MARK: - Empty State

    private var emptyRecapCard: some View {
        LiquidGlassCard {
            VStack(spacing: 12) {
                Image(systemName: "chart.bar.doc.horizontal")
                    .font(.system(size: 34))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                Text(loc.recapNoData)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 32)
        }
    }

    // MARK: - Export Actions

    private var exportActionsBar: some View {
        HStack(spacing: 10) {
            LiquidGlassButton(title: loc.recapSharePoster, icon: "photo.fill") {
                exportPosterPng()
            }

            LiquidGlassButton(title: loc.recapExportPdf, icon: "doc.richtext.fill", style: .secondary) {
                exportPdfReport()
            }
        }
    }

    private func exportPosterPng() {
        guard let data = RecapImageExporter.renderPosterPngData(
            recapData: recap,
            isPrivateMode: isPrivateMode,
            language: appState.selectedLanguage
        ) else {
            return
        }
        presentOrSave(data: data, fileName: "Dapter_Recap_\(recap.monthKey).png")
    }

    private func exportPdfReport() {
        let data = RecapPdfExporter.generateRecapPdfData(
            recapData: recap,
            language: appState.selectedLanguage
        )
        guard !data.isEmpty else { return }
        presentOrSave(data: data, fileName: "Dapter_Recap_\(recap.monthKey).pdf")
    }

    private func presentOrSave(data: Data, fileName: String) {
        let tempURL = FileManager.default.temporaryDirectory.appendingPathComponent(fileName)
        do {
            try data.write(to: tempURL, options: .atomic)
            HapticFeedback.success()
            #if canImport(UIKit)
            exportedFileURL = tempURL
            #elseif canImport(AppKit)
            let panel = NSSavePanel()
            panel.nameFieldStringValue = fileName
            if panel.runModal() == .OK, let dest = panel.url {
                try data.write(to: dest, options: .atomic)
                exportFeedback = dest.lastPathComponent
            }
            #endif
        } catch {
            HapticFeedback.error()
        }
    }

    private func formattedDate(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: appState.selectedLanguage.code)
        f.dateStyle = .medium
        return f.string(from: date)
    }
}

#if canImport(UIKit)
private struct RecapShareItem: Identifiable {
    let id = UUID()
    let url: URL
}

private struct RecapActivityShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
#endif
