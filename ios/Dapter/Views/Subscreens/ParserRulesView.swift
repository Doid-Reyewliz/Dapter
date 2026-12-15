//
//  ParserRulesView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Custom SMS/Push parser rules manager: rules list (toggle/delete), regex & placeholder
//  rule builder, live CustomRuleEngine.testSandbox verification, manual SMS/Push paste importer,
//  and TeachMessageSheet launcher.
//

import SwiftUI

public struct ParserRulesView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var isShowingTeachSheet: Bool = false
    @State private var isShowingBuilder: Bool = false
    @State private var editingRule: CustomParserRule? = nil

    // Manual Paste Importer
    @State private var pastedMessage: String = ""
    @State private var pasteChannel: TransactionChannel = .sms
    @State private var pasteResult: (text: String, isSuccess: Bool)? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var sortedRules: [CustomParserRule] {
        store.customParserRules.sorted {
            if $0.priority != $1.priority { return $0.priority > $1.priority }
            return $0.createdAt > $1.createdAt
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

                    actionButtonsRow
                        .padding(.horizontal, 20)

                    rulesSection
                        .padding(.horizontal, 20)

                    manualImporterCard
                        .padding(.horizontal, 20)

                    Spacer().frame(height: 40)
                }
            }
        }
        .sheet(isPresented: $isShowingTeachSheet) {
            TeachMessageSheet(rawMessageText: pastedMessage)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $isShowingBuilder) {
            RuleBuilderSheet(existing: nil)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $editingRule) { rule in
            RuleBuilderSheet(existing: rule)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.parserRulesTitle)
                    .font(.system(size: 25, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Text(subtitleText)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            Spacer()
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

    private var actionButtonsRow: some View {
        HStack(spacing: 10) {
            LiquidGlassButton(title: loc.teachMessageTitle, icon: "hand.tap.fill") {
                isShowingTeachSheet = true
            }

            LiquidGlassButton(title: loc.addParserRule, icon: "slider.horizontal.3", style: .secondary) {
                isShowingBuilder = true
            }
        }
    }

    // MARK: - Rules List

    private var rulesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            if sortedRules.isEmpty {
                LiquidGlassCard {
                    VStack(spacing: 10) {
                        Image(systemName: "text.magnifyingglass")
                            .font(.system(size: 28))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        Text(loc.noRulesYet)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text(emptyHint)
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }
            } else {
                ForEach(sortedRules) { rule in
                    ruleRowCard(rule)
                }
            }
        }
    }

    private func ruleRowCard(_ rule: CustomParserRule) -> some View {
        let isBlock = CustomRuleEngine.resolveRuleAction(rule) == .block
        let badgeColor = isBlock ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.emerald

        return LiquidGlassCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 10) {
                    VStack(alignment: .leading, spacing: 3) {
                        HStack(spacing: 6) {
                            Text(rule.name)
                                .font(.system(size: 15, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                            Text(isBlock ? "[BLOCK]" : rule.transactionType.localizedName(for: appState.selectedLanguage))
                                .font(.system(size: 10, weight: .bold, design: .rounded))
                                .foregroundStyle(badgeColor)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2)
                                .background(badgeColor.opacity(0.15))
                                .clipShape(Capsule())

                            if rule.isRegexMode {
                                Text("REGEX")
                                    .font(.system(size: 9, weight: .bold, design: .monospaced))
                                    .foregroundStyle(LiquidGlassTheme.Colors.purple)
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(LiquidGlassTheme.Colors.purple.opacity(0.15))
                                    .clipShape(Capsule())
                            }
                        }

                        if !rule.sourceFilter.isEmpty {
                            Text(rule.sourceFilter)
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        }
                    }

                    Spacer()

                    Toggle("", isOn: Binding(
                        get: { rule.isEnabled },
                        set: { newVal in
                            HapticFeedback.selection()
                            store.toggleCustomParserRule(id: rule.id, isEnabled: newVal)
                        }
                    ))
                    .labelsHidden()
                    .tint(LiquidGlassTheme.Colors.cyan)
                }

                Text(rule.pattern)
                    .font(.system(size: 12, design: .monospaced))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .lineLimit(2)
                    .padding(8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                HStack {
                    Text("\(matchesLabel): \(rule.matchCount)")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)

                    Spacer()

                    Button {
                        editingRule = rule
                    } label: {
                        Image(systemName: "pencil")
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .padding(6)
                    }
                    .buttonStyle(PlainButtonStyle())

                    Button {
                        HapticFeedback.warning()
                        store.deleteCustomParserRule(id: rule.id)
                    } label: {
                        Image(systemName: "trash")
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            .padding(6)
                    }
                    .buttonStyle(PlainButtonStyle())
                }
            }
        }
    }

    // MARK: - Manual SMS/Push Paste Importer

    private var manualImporterCard: some View {
        LiquidGlassCard(
            title: loc.parseMessageButton,
            subtitle: loc.pasteBankMessage,
            icon: "tray.and.arrow.down.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 12) {
                HStack(spacing: 8) {
                    ForEach([TransactionChannel.sms, TransactionChannel.push], id: \.self) { ch in
                        let selected = pasteChannel == ch
                        Button {
                            pasteChannel = ch
                        } label: {
                            Text(ch == .sms ? "SMS" : "Push")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 6)
                                .background(selected ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(Capsule())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                    Spacer()
                }

                TextEditor(text: $pastedMessage)
                    .frame(minHeight: 74, maxHeight: 110)
                    .padding(8)
                    .scrollContentBackground(.hidden)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                LiquidGlassButton(title: loc.parseMessageButton, icon: "bolt.fill") {
                    if let tx = store.ingestNotificationMessage(
                        pastedMessage,
                        source: pasteChannel,
                        bankHint: nil,
                        language: appState.selectedLanguage
                    ) {
                        HapticFeedback.success()
                        pasteResult = ("\(tx.title) • \(CurrencyService.shared.format(amount: tx.amount, currency: tx.currency))", true)
                        pastedMessage = ""
                    } else {
                        HapticFeedback.warning()
                        pasteResult = (noMatchText, false)
                    }
                }
                .disabled(pastedMessage.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if let res = pasteResult {
                    Text(res.text)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(res.isSuccess ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
        }
    }

    // MARK: - Localized Strings

    private var subtitleText: String {
        switch appState.selectedLanguage {
        case .ru: return "Шаблоны, регулярные выражения и [BLOCK] фильтры"
        case .kk: return "Үлгілер, regex және [BLOCK] сүзгілері"
        case .en: return "Templates, regex patterns & [BLOCK] filters"
        }
    }

    private var emptyHint: String {
        switch appState.selectedLanguage {
        case .ru: return "Нажмите «Обучить по сообщению» или создайте шаблон с токенами {amount} и {merchant}."
        case .kk: return "«Хабарлама арқылы үйрету» түймесін басыңыз немесе {amount} пен {merchant} үлгісін жасаңыз."
        case .en: return "Tap \"Teach from Message\" or build a rule with {amount} and {merchant} tokens."
        }
    }

    private var matchesLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Срабатываний"
        case .kk: return "Сәйкестіктер"
        case .en: return "Matches"
        }
    }

    private var noMatchText: String {
        switch appState.selectedLanguage {
        case .ru: return "Не удалось распознать или сообщение заблокировано / дубликат"
        case .kk: return "Танылмады, бұғатталды немесе қайталанған хабарлама"
        case .en: return "Unrecognized, blocked by rule, or duplicate transaction"
        }
    }
}

// MARK: - Rule Builder + Live Sandbox Sheet

private struct RuleBuilderSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let existing: CustomParserRule?

    @State private var name: String = ""
    @State private var sourceFilter: String = ""
    @State private var action: RuleAction = .parseTransaction
    @State private var isRegexMode: Bool = false
    @State private var pattern: String = "Покупка {amount} ₸ в {merchant}"
    @State private var transactionType: TransactionType = .expense
    @State private var targetAccountId: UUID? = nil
    @State private var defaultCategoryId: UUID? = nil
    @State private var sampleText: String = "Покупка 4 200 ₸ в Magnum карта *4821 остаток 120 000 ₸"

    private let placeholderChips = ["{amount}", "{merchant}", "{card}", "{balance}", "{currency}", "[BLOCK]"]

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var effectivePattern: String {
        CustomRuleEngine.encodePatternWithAction(pattern, action: action)
    }

    private var validation: PatternValidationResult {
        CustomRuleEngine.validatePattern(effectivePattern, isRegexMode: isRegexMode, language: appState.selectedLanguage)
    }

    private var sandboxResult: SandboxMatchResult {
        CustomRuleEngine.testSandbox(
            pattern: effectivePattern,
            isRegexMode: isRegexMode,
            sampleText: sampleText,
            defaultType: transactionType,
            language: appState.selectedLanguage
        )
    }

    private var canSave: Bool {
        if name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return false }
        if case .error = validation { return false }
        return true
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 14) {
                    HStack {
                        Text(loc.addParserRule)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    TextField(namePlaceholder, text: $name)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    TextField(sourceFilterPlaceholder, text: $sourceFilter)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    // Action & Regex Mode
                    HStack(spacing: 8) {
                        ForEach(RuleAction.allCases) { act in
                            let selected = action == act
                            Button {
                                action = act
                                if act == .block { isRegexMode = false }
                            } label: {
                                Text(act == .parseTransaction ? loc.ruleActionParse : loc.ruleActionBlock)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(selected ? (act == .block ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.indigo) : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    if action == .parseTransaction {
                        Toggle("Regex (?<amount>...)", isOn: $isRegexMode)
                            .tint(LiquidGlassTheme.Colors.purple)
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .padding(.horizontal, 4)

                        // Quick token chips
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(placeholderChips, id: \.self) { chip in
                                    Button {
                                        HapticFeedback.selection()
                                        if chip == "[BLOCK]" {
                                            action = .block
                                        } else {
                                            pattern += (pattern.isEmpty || pattern.hasSuffix(" ") ? "" : " ") + chip
                                        }
                                    } label: {
                                        Text(chip)
                                            .font(.system(size: 12, weight: .semibold, design: .monospaced))
                                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                            .clipShape(Capsule())
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                            }
                        }
                    }

                    TextEditor(text: $pattern)
                        .font(.system(size: 13, design: .monospaced))
                        .frame(minHeight: 68, maxHeight: 100)
                        .padding(8)
                        .scrollContentBackground(.hidden)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    if case .error(let err, let sug) = validation {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(err)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            if let sug {
                                Text(sug)
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    // Live Test Sandbox
                    VStack(alignment: .leading, spacing: 8) {
                        Text(loc.ruleTestSandbox)
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        TextEditor(text: $sampleText)
                            .font(.system(size: 12))
                            .frame(minHeight: 60, maxHeight: 90)
                            .padding(8)
                            .scrollContentBackground(.hidden)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        let res = sandboxResult
                        if action == .block {
                            Text(effectivePattern)
                                .font(.system(size: 11, design: .monospaced))
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                        } else if res.isMatch {
                            HStack(spacing: 8) {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                                Text("\(CurrencyService.shared.format(amount: res.amount ?? 0, currency: res.currency ?? "KZT")) • \(res.merchant ?? "—")")
                                    .font(.system(size: 13, weight: .bold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            }
                        } else if let reason = res.failureReason {
                            Text(reason)
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.amber)
                        }
                    }
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                    if action == .parseTransaction {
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
                    }

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        saveRule()
                    }
                    .disabled(!canSave)
                    .opacity(canSave ? 1.0 : 0.5)
                }
                .padding(20)
            }
        }
        .onAppear {
            if let existing {
                name = existing.name
                sourceFilter = existing.sourceFilter
                action = CustomRuleEngine.resolveRuleAction(existing)
                isRegexMode = existing.isRegexMode
                pattern = CustomRuleEngine.stripActionMarker(existing.pattern)
                transactionType = existing.transactionType
                targetAccountId = existing.targetAccountId
                defaultCategoryId = existing.defaultCategoryId
            }
        }
    }

    private func saveRule() {
        let encoded = CustomRuleEngine.encodePatternWithAction(pattern, action: action)
        if var updated = existing {
            updated.name = name.trimmingCharacters(in: .whitespacesAndNewlines)
            updated.sourceFilter = sourceFilter.trimmingCharacters(in: .whitespacesAndNewlines)
            updated.pattern = encoded
            updated.action = action
            updated.isRegexMode = isRegexMode
            updated.transactionType = transactionType
            updated.targetAccountId = targetAccountId
            updated.defaultCategoryId = defaultCategoryId
            store.updateCustomParserRule(updated)
        } else {
            let created = CustomParserRule(
                name: name.trimmingCharacters(in: .whitespacesAndNewlines),
                sourceFilter: sourceFilter.trimmingCharacters(in: .whitespacesAndNewlines),
                pattern: encoded,
                transactionType: transactionType,
                action: action,
                isRegexMode: isRegexMode,
                targetAccountId: targetAccountId,
                defaultCategoryId: defaultCategoryId,
                priority: action == .block ? 100 : 10
            )
            store.addCustomParserRule(created)
        }
        HapticFeedback.success()
        dismiss()
    }

    private var namePlaceholder: String {
        switch appState.selectedLanguage {
        case .ru: return "Название правила"
        case .kk: return "Ереже атауы"
        case .en: return "Rule Name"
        }
    }

    private var sourceFilterPlaceholder: String {
        switch appState.selectedLanguage {
        case .ru: return "Фильтр источника (например, kaspi или 2424)"
        case .kk: return "Дереккөз сүзгісі (мысалы, kaspi немесе 2424)"
        case .en: return "Source filter (optional, e.g. kaspi or 2424)"
        }
    }
}
