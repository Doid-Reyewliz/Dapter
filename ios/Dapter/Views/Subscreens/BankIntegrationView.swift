//
//  BankIntegrationView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Kazakhstan Banking Integration hub:
//  - Real PDFKit & CSV .fileImporter -> FinanceStore.importStatementData
//  - Manual SMS / Push notification paste importer -> FinanceStore.ingestNotificationMessage
//  - Apple Shortcuts automation guide
//  - Full 32-bank BankCodeRegistry searchable directory
//

import SwiftUI
import UniformTypeIdentifiers

public struct BankIntegrationView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var isShowingFileImporter: Bool = false
    @State private var selectedAccountId: UUID? = nil
    @State private var importFeedback: (message: String, isSuccess: Bool)? = nil

    @State private var pastedMessage: String = ""
    @State private var selectedChannel: TransactionChannel = .sms
    @State private var selectedBankHint: String = ""
    @State private var messageFeedback: (message: String, isSuccess: Bool)? = nil
    @State private var isShowingTeachSheet: Bool = false

    @State private var bankSearchText: String = ""

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var filteredBanks: [BankInfo] {
        let q = bankSearchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return BankCodeRegistry.allBanks }
        return BankCodeRegistry.allBanks.filter {
            $0.displayName.localizedCaseInsensitiveContains(q) ||
            $0.shortName.localizedCaseInsensitiveContains(q) ||
            $0.bik.localizedCaseInsensitiveContains(q) ||
            $0.code.localizedCaseInsensitiveContains(q)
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

                    statementImporterCard
                        .padding(.horizontal, 20)

                    manualPasteCard
                        .padding(.horizontal, 20)

                    shortcutsGuideCard
                        .padding(.horizontal, 20)

                    bankRegistryCard
                        .padding(.horizontal, 20)

                    Spacer().frame(height: 40)
                }
            }
        }
        .fileImporter(
            isPresented: $isShowingFileImporter,
            allowedContentTypes: [.pdf, .commaSeparatedText, .plainText],
            allowsMultipleSelection: false
        ) { result in
            handleFileImportResult(result)
        }
        .sheet(isPresented: $isShowingTeachSheet) {
            TeachMessageSheet(rawMessageText: pastedMessage)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navBanks)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(loc.importStatementDesc)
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

    // MARK: - 1. Statement Importer Card

    private var statementImporterCard: some View {
        LiquidGlassCard(
            title: loc.importStatement,
            subtitle: loc.importStatementDesc,
            icon: "doc.viewfinder.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 12) {
                if !store.accounts.isEmpty {
                    HStack {
                        Text(targetAccountLabel)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Picker("", selection: $selectedAccountId) {
                            Text(autoDetectAccountLabel).tag(UUID?.none)
                            ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                Text("\(acc.name) (\(acc.currency))").tag(Optional(acc.id))
                            }
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }
                    .padding(10)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }

                LiquidGlassButton(title: loc.selectFile, icon: "folder.badge.plus") {
                    isShowingFileImporter = true
                }

                if let feedback = importFeedback {
                    feedbackBanner(feedback.message, isSuccess: feedback.isSuccess)
                }
            }
        }
    }

    // MARK: - 2. Manual SMS / Push Paste Importer

    private var manualPasteCard: some View {
        LiquidGlassCard(
            title: manualPasteTitle,
            subtitle: loc.pasteBankMessage,
            icon: "message.badge.filled.fill",
            iconColor: LiquidGlassTheme.Colors.indigo
        ) {
            VStack(spacing: 12) {
                HStack(spacing: 8) {
                    ForEach([TransactionChannel.sms, TransactionChannel.push], id: \.self) { channel in
                        let selected = selectedChannel == channel
                        Button {
                            HapticFeedback.selection()
                            selectedChannel = channel
                        } label: {
                            Text(channel == .sms ? "SMS" : "Push")
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 6)
                                .background(selected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(Capsule())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }

                    Spacer()

                    Picker("", selection: $selectedBankHint) {
                        Text(autoDetectAccountLabel).tag("")
                        ForEach(BankCodeRegistry.allBanks.prefix(12)) { bank in
                            Text(bank.shortName).tag(bank.displayName)
                        }
                    }
                    .tint(LiquidGlassTheme.Colors.cyan)
                }

                TextEditor(text: $pastedMessage)
                    .frame(minHeight: 84, maxHeight: 130)
                    .padding(8)
                    .scrollContentBackground(.hidden)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .overlay(alignment: .topLeading) {
                        if pastedMessage.isEmpty {
                            Text(samplePlaceholder)
                                .font(.system(size: 13))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                .padding(14)
                                .allowsHitTesting(false)
                        }
                    }

                HStack(spacing: 10) {
                    LiquidGlassButton(title: loc.parseMessageButton, icon: "bolt.fill") {
                        parsePastedMessage()
                    }
                    .disabled(pastedMessage.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    LiquidGlassButton(
                        title: loc.teachMessageTitle,
                        icon: "hand.tap.fill",
                        style: .secondary
                    ) {
                        isShowingTeachSheet = true
                    }
                }

                if let feedback = messageFeedback {
                    feedbackBanner(feedback.message, isSuccess: feedback.isSuccess)
                }
            }
        }
    }

    // MARK: - 3. Apple Shortcuts Automation Guide

    private var shortcutsGuideCard: some View {
        LiquidGlassCard(
            title: shortcutsTitle,
            subtitle: shortcutsSubtitle,
            icon: "command",
            iconColor: LiquidGlassTheme.Colors.emerald
        ) {
            VStack(alignment: .leading, spacing: 10) {
                shortcutStep(index: "1", title: step1Title, desc: step1Desc)
                shortcutStep(index: "2", title: step2Title, desc: step2Desc)
                shortcutStep(index: "3", title: step3Title, desc: step3Desc)
            }
        }
    }

    private func shortcutStep(index: String, title: String, desc: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            ZStack {
                Circle()
                    .fill(LiquidGlassTheme.Colors.emerald.opacity(0.18))
                    .frame(width: 26, height: 26)
                Text(index)
                    .font(.system(size: 13, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Text(desc)
                    .font(.system(size: 12))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
        }
    }

    // MARK: - 4. 32-Bank Registry

    private var bankRegistryCard: some View {
        LiquidGlassCard(
            title: "\(loc.supportedBanksKZ) (\(BankCodeRegistry.allBanks.count))",
            subtitle: bankRegistrySubtitle,
            icon: "building.columns.fill",
            iconColor: LiquidGlassTheme.Colors.amber
        ) {
            VStack(spacing: 10) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    TextField(loc.searchPlaceholder, text: $bankSearchText)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .padding(10)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                LazyVStack(spacing: 8) {
                    ForEach(filteredBanks) { bank in
                        HStack(spacing: 10) {
                            ZStack {
                                Circle()
                                    .fill(Color(hex: bank.brandColorHex).opacity(0.20))
                                    .frame(width: 34, height: 34)
                                Image(systemName: bank.sfSymbol)
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(Color(hex: bank.brandColorHex))
                            }

                            VStack(alignment: .leading, spacing: 1) {
                                Text(bank.displayName)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Text("BIK \(bank.bik) • KZ..\(bank.code)")
                                    .font(.system(size: 11, design: .monospaced))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                            }

                            Spacer()
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
        }
    }

    // MARK: - Helpers

    private func feedbackBanner(_ text: String, isSuccess: Bool) -> some View {
        let color = isSuccess ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber
        return HStack(spacing: 8) {
            Image(systemName: isSuccess ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                .foregroundStyle(color)
            Text(text)
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            Spacer()
        }
        .padding(10)
        .background(color.opacity(0.15))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func handleFileImportResult(_ result: Result<[URL], Error>) {
        switch result {
        case .success(let urls):
            guard let url = urls.first else { return }
            let granted = url.startAccessingSecurityScopedResource()
            defer {
                if granted {
                    url.stopAccessingSecurityScopedResource()
                }
            }
            do {
                let data = try Data(contentsOf: url)
                let count = store.importStatementData(
                    data,
                    filename: url.lastPathComponent,
                    targetAccountId: selectedAccountId,
                    language: appState.selectedLanguage
                )
                if count > 0 {
                    HapticFeedback.success()
                    importFeedback = (importedCountMessage(count, file: url.lastPathComponent), true)
                } else {
                    HapticFeedback.warning()
                    importFeedback = (noNewTxMessage, false)
                }
            } catch {
                HapticFeedback.error()
                importFeedback = (error.localizedDescription, false)
            }
        case .failure(let error):
            HapticFeedback.error()
            importFeedback = (error.localizedDescription, false)
        }
    }

    private func parsePastedMessage() {
        let hint = selectedBankHint.isEmpty ? nil : selectedBankHint
        if let tx = store.ingestNotificationMessage(
            pastedMessage,
            source: selectedChannel,
            bankHint: hint,
            language: appState.selectedLanguage
        ) {
            HapticFeedback.success()
            let fmt = CurrencyService.shared.format(amount: tx.amount, currency: tx.currency)
            messageFeedback = ("\(tx.title) • \(fmt)", true)
            pastedMessage = ""
        } else {
            HapticFeedback.warning()
            messageFeedback = (messageNotRecognizedText, false)
        }
    }

    // MARK: - Localized Strings

    private var targetAccountLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Счёт зачисления"
        case .kk: return "Шот"
        case .en: return "Target Account"
        }
    }

    private var autoDetectAccountLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Автоопределение"
        case .kk: return "Автоматты анықтау"
        case .en: return "Auto-Detect"
        }
    }

    private var manualPasteTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Распознать SMS / Push"
        case .kk: return "SMS / Push тану"
        case .en: return "Parse SMS / Push"
        }
    }

    private var samplePlaceholder: String {
        switch appState.selectedLanguage {
        case .ru: return "Например: Покупка 4 500 ₸ в Magnum, карта *4821, доступно 120 000 ₸"
        case .kk: return "Мысалы: Сатып алу 4 500 ₸ Magnum, карта *4821, қалдық 120 000 ₸"
        case .en: return "Example: Purchase 4,500 ₸ at Magnum, card *4821, balance 120,000 ₸"
        }
    }

    private var shortcutsTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Автоматизация через Команды (Shortcuts)"
        case .kk: return "Apple Shortcuts арқылы автоматтандыру"
        case .en: return "Apple Shortcuts Automation"
        }
    }

    private var shortcutsSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Мгновенный захват банковских SMS"
        case .kk: return "Банк SMS-терін лезде тіркеу"
        case .en: return "Instant capture from bank SMS triggers"
        }
    }

    private var step1Title: String {
        switch appState.selectedLanguage {
        case .ru: return "Откройте «Команды» -> Автоматизация"
        case .kk: return "«Команды» -> Автоматтандыру бөлімін ашыңыз"
        case .en: return "Open Shortcuts -> Automation"
        }
    }

    private var step1Desc: String {
        switch appState.selectedLanguage {
        case .ru: return "Создайте автоматизацию при получении сообщения от номера банка (2424, Halyk, Freedom)."
        case .kk: return "Банк нөмірінен (2424, Halyk, Freedom) хабарлама келгенде іске қосылатын ереже жасаңыз."
        case .en: return "Create a Message automation triggered by bank senders (2424, Halyk, Freedom)."
        }
    }

    private var step2Title: String {
        switch appState.selectedLanguage {
        case .ru: return "Добавьте действие Dapter"
        case .kk: return "Dapter әрекетін қосыңыз"
        case .en: return "Add Dapter Capture Action"
        }
    }

    private var step2Desc: String {
        switch appState.selectedLanguage {
        case .ru: return "Выберите действие «Захватить банковское сообщение» и передайте текст SMS."
        case .kk: return "«Банк хабарламасын тіркеу» әрекетін таңдап, SMS мәтінін беріңіз."
        case .en: return "Select \"Capture Bank Message\" and pass the incoming SMS content."
        }
    }

    private var step3Title: String {
        switch appState.selectedLanguage {
        case .ru: return "Включите «Запуск без подтверждения»"
        case .kk: return "«Сұраусыз іске қосуды» қосыңыз"
        case .en: return "Enable Run Immediately"
        }
    }

    private var step3Desc: String {
        switch appState.selectedLanguage {
        case .ru: return "Все новые покупки будут распознаны, распределены и проверены на дубликаты."
        case .kk: return "Барлық жаңа төлемдер автоматты түрде сұрыпталып, қайталанудан қорғалады."
        case .en: return "New purchases are parsed, categorized, and deduplicated automatically."
        }
    }

    private var bankRegistrySubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Определение по БИК, IBAN и бренду"
        case .kk: return "БИК, IBAN және атауы бойынша анықтау"
        case .en: return "BIK, IBAN code & statement detection"
        }
    }

    private func importedCountMessage(_ count: Int, file: String) -> String {
        switch appState.selectedLanguage {
        case .ru: return "\(file): добавлено \(count) новых операций"
        case .kk: return "\(file): \(count) жаңа операция қосылды"
        case .en: return "\(file): imported \(count) new transactions"
        }
    }

    private var noNewTxMessage: String {
        switch appState.selectedLanguage {
        case .ru: return "Новых уникальных операций в файле не найдено"
        case .kk: return "Файлда жаңа бірегей операциялар табылмады"
        case .en: return "No new unique transactions found in file"
        }
    }

    private var messageNotRecognizedText: String {
        switch appState.selectedLanguage {
        case .ru: return "Сообщение не распознано, заблокировано или является дубликатом. Вы можете обучить парсер."
        case .kk: return "Хабарлама танылмады, бұғатталды немесе қайталанды. Талдаушыны үйрете аласыз."
        case .en: return "Message not recognized, blocked, or duplicate. Use Teach from Message to build a rule."
        }
    }
}
