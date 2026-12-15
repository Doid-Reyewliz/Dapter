//
//  TeachMessageSheet.swift
//  Dapter (iOS - Liquid Glass)
//
//  Visual word-tap rule builder: tokenizes a bank SMS/Push message into tappable words
//  via MessageTemplate.tokenizeWords -> fromTokenizedWords, tests live in CustomRuleEngine.testSandbox,
//  and saves a CustomParserRule to FinanceStore.
//

import SwiftUI

public struct TeachMessageSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    private let initialMessageText: String
    private let onSaved: ((CustomParserRule) -> Void)?

    @State private var messageText: String = ""
    @State private var ruleName: String = ""
    @State private var activeTokenBrush: TokenType? = .amount
    @State private var assignments: [Int: TokenType] = [:]
    @State private var transactionType: TransactionType = .expense
    @State private var targetAccountId: UUID? = nil
    @State private var defaultCategoryId: UUID? = nil

    public init(rawMessageText: String = "", onSaved: ((CustomParserRule) -> Void)? = nil) {
        self.initialMessageText = rawMessageText
        self.onSaved = onSaved
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var words: [String] {
        MessageTemplate.tokenizeWords(messageText)
    }

    private var generatedTemplate: MessageTemplate {
        MessageTemplate.fromTokenizedWords(words: words, assignments: assignments)
    }

    private var compiledPattern: String {
        generatedTemplate.toPatternString()
    }

    private var sandboxPreview: SandboxMatchResult {
        CustomRuleEngine.testSandbox(
            pattern: compiledPattern,
            isRegexMode: false,
            sampleText: messageText,
            defaultType: transactionType,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 16) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(loc.teachMessageTitle)
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            Text(loc.teachMessageHint)
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    // Message Input
                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.pasteBankMessage)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        TextEditor(text: $messageText)
                            .frame(minHeight: 72, maxHeight: 110)
                            .padding(8)
                            .scrollContentBackground(.hidden)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .onChange(of: messageText) { _, _ in
                                let validCount = words.count
                                assignments = assignments.filter { $0.key < validCount }
                            }
                    }

                    // Token Brush Selector
                    VStack(alignment: .leading, spacing: 8) {
                        Text(brushLabel)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(TokenType.allCases, id: \.self) { token in
                                    let isSelected = activeTokenBrush == token
                                    let color = colorForToken(token)
                                    Button {
                                        HapticFeedback.selection()
                                        activeTokenBrush = isSelected ? nil : token
                                    } label: {
                                        HStack(spacing: 5) {
                                            Circle().fill(color).frame(width: 8, height: 8)
                                            Text(localizedTokenLabel(token))
                                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                        }
                                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)
                                        .padding(.horizontal, 11)
                                        .padding(.vertical, 7)
                                        .background(isSelected ? color : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .clipShape(Capsule())
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                            }
                        }
                    }

                    // Interactive Tokenized Words
                    if !words.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(tapWordsLabel)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                Spacer()
                                if !assignments.isEmpty {
                                    Button(clearTokensLabel) {
                                        HapticFeedback.light()
                                        assignments.removeAll()
                                    }
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                }
                            }

                            TokenFlowLayout(spacing: 8) {
                                ForEach(Array(words.enumerated()), id: \.offset) { index, word in
                                    let assigned = assignments[index]
                                    let chipColor = assigned.map { colorForToken($0) } ?? LiquidGlassTheme.Colors.glassFillSubtle

                                    Button {
                                        HapticFeedback.selection()
                                        if let brush = activeTokenBrush {
                                            if assignments[index] == brush {
                                                assignments.removeValue(forKey: index)
                                            } else {
                                                assignments[index] = brush
                                            }
                                        } else {
                                            assignments.removeValue(forKey: index)
                                        }
                                    } label: {
                                        VStack(spacing: 2) {
                                            Text(word)
                                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                                .foregroundStyle(assigned != nil ? Color.white : LiquidGlassTheme.Colors.textPrimary)
                                            if let assigned {
                                                Text(assigned.toPlaceholder())
                                                    .font(.system(size: 9, weight: .bold, design: .monospaced))
                                                    .foregroundStyle(Color.white.opacity(0.9))
                                            }
                                        }
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(assigned != nil ? chipColor : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                                .strokeBorder(
                                                    assigned != nil ? Color.white.opacity(0.35) : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                                    lineWidth: 0.8
                                                )
                                        )
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                            }
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        }
                    }

                    // Compiled Pattern & Sandbox Preview
                    if !compiledPattern.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(compiledPattern)
                                .font(.system(size: 12, design: .monospaced))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .padding(10)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                            sandboxResultView
                        }
                    }

                    // Rule Metadata
                    TextField(ruleNamePlaceholder, text: $ruleName)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    HStack(spacing: 8) {
                        ForEach(TransactionType.allCases) { t in
                            let selected = transactionType == t
                            Button {
                                transactionType = t
                            } label: {
                                Text(t.localizedName(for: appState.selectedLanguage))
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(selected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    HStack(spacing: 10) {
                        Picker("", selection: $targetAccountId) {
                            Text(loc.account).tag(UUID?.none)
                            ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                Text(acc.name).tag(Optional(acc.id))
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                        Picker("", selection: $defaultCategoryId) {
                            Text(loc.category).tag(UUID?.none)
                            ForEach(store.categories.filter { $0.type == transactionType }) { cat in
                                Text(loc.localizeCategory(cat.name)).tag(Optional(cat.id))
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        saveRule()
                    }
                    .disabled(!sandboxPreview.isMatch)
                    .opacity(sandboxPreview.isMatch ? 1.0 : 0.5)
                }
                .padding(20)
            }
        }
        .onAppear {
            if !initialMessageText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                messageText = initialMessageText
            } else {
                messageText = defaultSampleMessage
            }
        }
    }

    @ViewBuilder
    private var sandboxResultView: some View {
        let preview = sandboxPreview
        if preview.isMatch {
            HStack(spacing: 10) {
                Image(systemName: "checkmark.seal.fill")
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                VStack(alignment: .leading, spacing: 2) {
                    Text("\(CurrencyService.shared.format(amount: preview.amount ?? 0, currency: preview.currency ?? "KZT")) • \(preview.merchant ?? "—")")
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    if preview.cardLastFour != nil || preview.accountBalance != nil {
                        Text([
                            preview.cardLastFour.map { "*\($0)" },
                            preview.accountBalance.map { "\(CurrencyService.shared.format(amount: $0, currency: preview.currency ?? "KZT"))" }
                        ].compactMap { $0 }.joined(separator: " • "))
                        .font(.system(size: 11))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                Spacer()
            }
            .padding(10)
            .background(LiquidGlassTheme.Colors.emerald.opacity(0.14))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        } else if let reason = preview.failureReason {
            HStack(spacing: 8) {
                Image(systemName: "info.circle.fill")
                    .foregroundStyle(LiquidGlassTheme.Colors.amber)
                Text(reason)
                    .font(.system(size: 12))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                Spacer()
            }
            .padding(10)
            .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
    }

    private func saveRule() {
        let finalName = ruleName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? (sandboxPreview.merchant ?? loc.navParserRules)
            : ruleName.trimmingCharacters(in: .whitespacesAndNewlines)

        let rule = CustomRuleEngine.createRule(
            name: finalName,
            pattern: compiledPattern,
            action: .parseTransaction,
            sourceFilter: "",
            transactionType: transactionType,
            targetAccountId: targetAccountId,
            defaultCategoryId: defaultCategoryId
        )
        store.addCustomParserRule(rule)
        onSaved?(rule)
        HapticFeedback.success()
        dismiss()
    }

    private func colorForToken(_ token: TokenType) -> Color {
        switch token {
        case .amount: return LiquidGlassTheme.Colors.emerald
        case .merchant: return LiquidGlassTheme.Colors.indigo
        case .account: return LiquidGlassTheme.Colors.cyan
        case .balance: return LiquidGlassTheme.Colors.purple
        case .currency: return LiquidGlassTheme.Colors.amber
        }
    }

    private func localizedTokenLabel(_ token: TokenType) -> String {
        switch (token, appState.selectedLanguage) {
        case (.amount, .ru): return "Сумма"
        case (.amount, .kk): return "Сома"
        case (.amount, .en): return "Amount"
        case (.merchant, .ru): return "Получатель"
        case (.merchant, .kk): return "Алушы"
        case (.merchant, .en): return "Merchant"
        case (.account, .ru): return "Карта"
        case (.account, .kk): return "Карта"
        case (.account, .en): return "Card"
        case (.balance, .ru): return "Остаток"
        case (.balance, .kk): return "Қалдық"
        case (.balance, .en): return "Balance"
        case (.currency, .ru): return "Валюта"
        case (.currency, .kk): return "Валюта"
        case (.currency, .en): return "Currency"
        }
    }

    private var brushLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "1. Выберите тип токена:"
        case .kk: return "1. Токен түрін таңдаңыз:"
        case .en: return "1. Select token type:"
        }
    }

    private var tapWordsLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "2. Нажмите на нужные слова:"
        case .kk: return "2. Сәйкес сөздерді түртіңіз:"
        case .en: return "2. Tap matching words:"
        }
    }

    private var clearTokensLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Сбросить"
        case .kk: return "Тазалау"
        case .en: return "Reset"
        }
    }

    private var ruleNamePlaceholder: String {
        switch appState.selectedLanguage {
        case .ru: return "Название правила (например, Kaspi Покупка)"
        case .kk: return "Ереже атауы (мысалы, Kaspi Сатып алу)"
        case .en: return "Rule name (e.g. Kaspi Purchase)"
        }
    }

    private var defaultSampleMessage: String {
        switch appState.selectedLanguage {
        case .ru: return "Покупка 3 500 ₸ в Coffee Boom карта *4821 остаток 125 000 ₸"
        case .kk: return "Сатып алу 3 500 ₸ Coffee Boom карта *4821 қалдық 125 000 ₸"
        case .en: return "Purchase 3,500 KZT at Coffee Boom card *4821 balance 125,000 KZT"
        }
    }
}

// MARK: - Cross-Platform Wrapping Flow Layout

private struct TokenFlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? 320
        var x: CGFloat = 0
        var y: CGFloat = 0
        var lineHeight: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x + size.width > maxWidth && x > 0 {
                x = 0
                y += lineHeight + spacing
                lineHeight = 0
            }
            x += size.width + spacing
            lineHeight = max(lineHeight, size.height)
        }
        return CGSize(width: maxWidth, height: y + lineHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        var y = bounds.minY
        var lineHeight: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x + size.width > bounds.maxX && x > bounds.minX {
                x = bounds.minX
                y += lineHeight + spacing
                lineHeight = 0
            }
            subview.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
            x += size.width + spacing
            lineHeight = max(lineHeight, size.height)
        }
    }
}
