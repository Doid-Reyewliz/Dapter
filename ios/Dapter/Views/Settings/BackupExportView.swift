//
//  BackupExportView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Backup & Data Export hub:
//  - Plaintext v2 JSON export & restore (.fileImporter + JSON paste fallback)
//  - AES-256-GCM password-protected backup export & restore
//  - 5-copy Auto-Backup trigger + history list
//  - CSV export for Excel / Numbers
//  - Danger Zone reset
//

import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct BackupExportView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var toastMessage: String? = nil
    @State private var toastIsError: Bool = false

    @State private var backupPassword: String = ""
    @State private var restorePasswordPromptData: Data? = nil
    @State private var restorePasswordInput: String = ""

    @State private var isShowingFileImporter: Bool = false
    @State private var isShowingPasteRestoreSheet: Bool = false
    @State private var pasteJsonInput: String = ""
    @State private var isShowingClearConfirmation: Bool = false

    @State private var autoBackupFiles: [URL] = []

    #if canImport(UIKit)
    @State private var shareFileURL: URL? = nil
    #endif

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        VStack(spacing: 20) {
            if let msg = toastMessage {
                let color = toastIsError ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.emerald
                HStack(spacing: 8) {
                    Image(systemName: toastIsError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                        .foregroundStyle(color)
                    Text(msg)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                }
                .padding(12)
                .background(color.opacity(0.15))
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }

            // 1. Database Overview Stats Card
            LiquidGlassCard(
                title: databaseOverviewTitle,
                subtitle: loc.offlinePromise,
                icon: "internaldrive.fill",
                iconColor: LiquidGlassTheme.Colors.cyan
            ) {
                HStack(spacing: 10) {
                    DataStatMiniBadge(count: store.transactions.count, title: loc.navTransactions)
                    DataStatMiniBadge(count: store.accounts.count, title: loc.account)
                    DataStatMiniBadge(count: store.debts.count, title: loc.navDebts)
                    DataStatMiniBadge(count: store.customParserRules.count, title: loc.navParserRules)
                }
            }

            // 2. Plaintext Export & Restore
            LiquidGlassCard(
                title: loc.dataSection,
                subtitle: exportSubtitle,
                icon: "square.and.arrow.up.fill",
                iconColor: LiquidGlassTheme.Colors.indigo
            ) {
                VStack(spacing: 10) {
                    actionRowButton(
                        icon: "tablecells",
                        color: LiquidGlassTheme.Colors.emerald,
                        title: loc.exportCsvTransactions,
                        subtitle: "Excel / Numbers (UTF-8)"
                    ) {
                        handleExportCsv()
                    }

                    actionRowButton(
                        icon: "doc.badge.gearshape.fill",
                        color: LiquidGlassTheme.Colors.cyan,
                        title: loc.exportJsonBackup,
                        subtitle: jsonSnapshotSubtitle
                    ) {
                        handleExportPlainJson()
                    }

                    actionRowButton(
                        icon: "arrow.down.doc.fill",
                        color: LiquidGlassTheme.Colors.purple,
                        title: loc.importJsonBackup,
                        subtitle: restoreFromFileSubtitle
                    ) {
                        isShowingFileImporter = true
                    }

                    actionRowButton(
                        icon: "doc.on.clipboard",
                        color: LiquidGlassTheme.Colors.indigo,
                        title: pasteJsonTitle,
                        subtitle: pasteJsonSubtitle
                    ) {
                        isShowingPasteRestoreSheet = true
                    }
                }
            }

            // 3. AES-256-GCM Encrypted Backup
            LiquidGlassCard(
                title: loc.encryptedBackupTitle,
                subtitle: encryptedSubtitle,
                icon: "lock.shield.fill",
                iconColor: LiquidGlassTheme.Colors.emerald
            ) {
                VStack(spacing: 12) {
                    SecureField(loc.backupPasswordPlaceholder, text: $backupPassword)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    HStack(spacing: 10) {
                        LiquidGlassButton(title: exportEncryptedLabel, icon: "lock.doc.fill") {
                            handleExportEncryptedJson()
                        }
                        .disabled(backupPassword.isEmpty)
                        .opacity(backupPassword.isEmpty ? 0.5 : 1.0)

                        LiquidGlassButton(title: loc.importJsonBackup, icon: "key.fill", style: .secondary) {
                            isShowingFileImporter = true
                        }
                    }
                }
            }

            // 4. 5-Copy Auto-Backup Rotation
            LiquidGlassCard(
                title: loc.autoBackupTitle,
                subtitle: autoBackupSubtitle,
                icon: "clock.arrow.circlepath",
                iconColor: LiquidGlassTheme.Colors.amber
            ) {
                VStack(spacing: 12) {
                    LiquidGlassButton(title: loc.runAutoBackupNow, icon: "arrow.clockwise.circle.fill") {
                        if let url = store.performAutoBackup() {
                            HapticFeedback.success()
                            refreshAutoBackupFiles()
                            showFeedback("\(url.lastPathComponent)", isError: false)
                        } else {
                            HapticFeedback.error()
                            showFeedback(BackupExportError.encryptionFailed.localizedDescription, isError: true)
                        }
                    }

                    if !autoBackupFiles.isEmpty {
                        VStack(spacing: 8) {
                            ForEach(autoBackupFiles, id: \.self) { url in
                                HStack(spacing: 10) {
                                    Image(systemName: "lock.doc")
                                        .font(.system(size: 14))
                                        .foregroundStyle(LiquidGlassTheme.Colors.amber)

                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(url.lastPathComponent)
                                            .font(.system(size: 12, weight: .semibold, design: .monospaced))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                            .lineLimit(1)

                                        Text(fileMetadataSummary(for: url))
                                            .font(.system(size: 11))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                    }

                                    Spacer()

                                    Button {
                                        restoreAutoBackupFile(url)
                                    } label: {
                                        Text(restoreActionLabel)
                                            .font(.system(size: 11, weight: .bold))
                                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 5)
                                            .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                            .clipShape(Capsule())
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                                .padding(10)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            }
                        }
                    }
                }
            }

            // 5. Danger Zone / Reset
            LiquidGlassCard(
                title: dangerZoneTitle,
                subtitle: dangerZoneSubtitle,
                icon: "exclamationmark.triangle.fill",
                iconColor: LiquidGlassTheme.Colors.crimson,
                strokeColor: LiquidGlassTheme.Colors.crimson.opacity(0.35)
            ) {
                Button {
                    HapticFeedback.warning()
                    isShowingClearConfirmation = true
                } label: {
                    HStack {
                        Image(systemName: "trash.fill")
                            .font(.system(size: 14))
                        Text(loc.clearAllData)
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(LiquidGlassTheme.Colors.crimson.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.97))
            }
        }
        .onAppear {
            refreshAutoBackupFiles()
        }
        .fileImporter(
            isPresented: $isShowingFileImporter,
            allowedContentTypes: [.json],
            allowsMultipleSelection: false
        ) { result in
            handleFileRestoreResult(result)
        }
        .sheet(isPresented: $isShowingPasteRestoreSheet) {
            pasteJsonRestoreSheet
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: Binding(
            get: { restorePasswordPromptData.map { EncryptedDataBox(data: $0) } },
            set: { if $0 == nil { restorePasswordPromptData = nil; restorePasswordInput = "" } }
        )) { box in
            encryptedPasswordPromptSheet(data: box.data)
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        #if canImport(UIKit)
        .sheet(item: Binding(
            get: { shareFileURL.map { BackupShareItem(url: $0) } },
            set: { if $0 == nil { shareFileURL = nil } }
        )) { item in
            BackupActivityShareSheet(items: [item.url])
        }
        #endif
        .confirmationDialog(
            loc.clearAllData,
            isPresented: $isShowingClearConfirmation,
            titleVisibility: .visible
        ) {
            Button(resetConfirmLabel, role: .destructive) {
                HapticFeedback.heavy()
                store.resetAllData()
                showFeedback(resetDoneLabel, isError: false)
            }
            Button(loc.cancel, role: .cancel) {}
        } message: {
            Text(resetWarningMessage)
        }
    }

    // MARK: - Subviews

    private func actionRowButton(
        icon: String,
        color: Color,
        title: String,
        subtitle: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(color.opacity(0.15))
                        .frame(width: 36, height: 36)
                    Image(systemName: icon)
                        .font(.system(size: 16))
                        .foregroundStyle(color)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Text(subtitle)
                        .font(.system(size: 11))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
            .padding(12)
            .background(LiquidGlassTheme.Colors.glassFillSubtle)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }

    private var pasteJsonRestoreSheet: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            VStack(spacing: 16) {
                HStack {
                    Text(pasteJsonTitle)
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button { isShowingPasteRestoreSheet = false } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                TextEditor(text: $pasteJsonInput)
                    .font(.system(size: 12, design: .monospaced))
                    .padding(10)
                    .scrollContentBackground(.hidden)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                LiquidGlassButton(title: restoreActionLabel, icon: "checkmark.circle.fill") {
                    if let data = pasteJsonInput.data(using: .utf8) {
                        attemptRestore(data: data, password: backupPassword.isEmpty ? nil : backupPassword)
                    }
                    isShowingPasteRestoreSheet = false
                    pasteJsonInput = ""
                }
                .disabled(pasteJsonInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            .padding(20)
        }
    }

    private func encryptedPasswordPromptSheet(data: Data) -> some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            VStack(spacing: 16) {
                HStack {
                    Text(loc.encryptedBackupTitle)
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button {
                        restorePasswordPromptData = nil
                        restorePasswordInput = ""
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                SecureField(loc.backupPasswordPlaceholder, text: $restorePasswordInput)
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                LiquidGlassButton(title: restoreActionLabel, icon: "lock.open.fill") {
                    let pwd = restorePasswordInput
                    restorePasswordPromptData = nil
                    restorePasswordInput = ""
                    attemptRestore(data: data, password: pwd)
                }
                .disabled(restorePasswordInput.isEmpty)

                Spacer()
            }
            .padding(20)
        }
    }

    // MARK: - Actions

    private func handleExportCsv() {
        let csv = store.exportCsv()
        if let data = csv.data(using: .utf8) {
            shareOrSave(data: data, filename: "Dapter_Transactions.csv")
        }
        #if os(iOS)
        UIPasteboard.general.string = csv
        #endif
    }

    private func handleExportPlainJson() {
        do {
            let envelope = store.exportBackupEnvelope()
            let data = try BackupExportService.shared.exportJsonData(envelope: envelope)
            shareOrSave(data: data, filename: "Dapter_Backup_v2.json")
        } catch {
            HapticFeedback.error()
            showFeedback(error.localizedDescription, isError: true)
        }
    }

    private func handleExportEncryptedJson() {
        guard !backupPassword.isEmpty else { return }
        do {
            let data = try store.exportEncryptedBackup(password: backupPassword)
            shareOrSave(data: data, filename: "Dapter_Encrypted_Backup.json")
        } catch {
            HapticFeedback.error()
            showFeedback(error.localizedDescription, isError: true)
        }
    }

    private func handleFileRestoreResult(_ result: Result<[URL], Error>) {
        switch result {
        case .success(let urls):
            guard let url = urls.first else { return }
            let granted = url.startAccessingSecurityScopedResource()
            defer {
                if granted { url.stopAccessingSecurityScopedResource() }
            }
            do {
                let data = try Data(contentsOf: url)
                attemptRestore(data: data, password: backupPassword.isEmpty ? nil : backupPassword)
            } catch {
                HapticFeedback.error()
                showFeedback(error.localizedDescription, isError: true)
            }
        case .failure(let error):
            HapticFeedback.error()
            showFeedback(error.localizedDescription, isError: true)
        }
    }

    private func attemptRestore(data: Data, password: String?) {
        do {
            let (envelope, photoRestored) = try BackupExportService.shared.parseBackupWithMetadata(
                data: data,
                password: password,
                documentsDirectory: store.getDocumentsDirectory()
            )
            let summary = store.applyBackupEnvelope(envelope, photoRestored: photoRestored)
            store.syncWidgetSnapshot()
            HapticFeedback.success()
            showFeedback(restoreSuccessText(summary), isError: false)
        } catch BackupExportError.passwordRequired {
            restorePasswordPromptData = data
        } catch {
            HapticFeedback.error()
            showFeedback(error.localizedDescription, isError: true)
        }
    }

    private func restoreAutoBackupFile(_ url: URL) {
        guard let data = try? Data(contentsOf: url) else { return }
        let secret = SecurityService.shared.getOrCreateAutoBackupSecret()
        do {
            let summary = try store.restoreEncryptedBackup(data: data, password: secret)
            HapticFeedback.success()
            showFeedback(restoreSuccessText(summary), isError: false)
        } catch {
            attemptRestore(data: data, password: backupPassword.isEmpty ? nil : backupPassword)
        }
    }

    private func refreshAutoBackupFiles() {
        let dir = store.getDocumentsDirectory().appendingPathComponent("auto_backups", isDirectory: true)
        let files = (try? FileManager.default.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: [.fileSizeKey, .creationDateKey],
            options: [.skipsHiddenFiles]
        )) ?? []
        autoBackupFiles = files
            .filter { $0.lastPathComponent.hasPrefix("Dapter_AutoBackup_") && $0.lastPathComponent.hasSuffix(".json") }
            .sorted { $0.lastPathComponent > $1.lastPathComponent }
    }

    private func fileMetadataSummary(for url: URL) -> String {
        let attrs = try? url.resourceValues(forKeys: [.fileSizeKey, .creationDateKey])
        let sizeKb = max(1, (attrs?.fileSize ?? 0) / 1024)
        let dateStr: String
        if let date = attrs?.creationDate {
            let f = DateFormatter()
            f.locale = Locale(identifier: appState.selectedLanguage.code)
            f.dateStyle = .short
            f.timeStyle = .short
            dateStr = f.string(from: date)
        } else {
            dateStr = ""
        }
        return "\(dateStr) • \(sizeKb) KB"
    }

    private func shareOrSave(data: Data, filename: String) {
        let tempURL = FileManager.default.temporaryDirectory.appendingPathComponent(filename)
        do {
            try data.write(to: tempURL, options: .atomic)
            HapticFeedback.success()
            #if canImport(UIKit)
            shareFileURL = tempURL
            showFeedback(filename, isError: false)
            #elseif canImport(AppKit)
            let panel = NSSavePanel()
            panel.nameFieldStringValue = filename
            if panel.runModal() == .OK, let dest = panel.url {
                try data.write(to: dest, options: .atomic)
                showFeedback(dest.lastPathComponent, isError: false)
            }
            #endif
        } catch {
            HapticFeedback.error()
            showFeedback(error.localizedDescription, isError: true)
        }
    }

    private func showFeedback(_ msg: String, isError: Bool) {
        toastMessage = msg
        toastIsError = isError
    }

    // MARK: - Localized Copy

    private var databaseOverviewTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Локальное хранилище"
        case .kk: return "Жергілікті сақтау орны"
        case .en: return "On-Device Storage"
        }
    }

    private var exportSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Экспорт и восстановление снимков данных"
        case .kk: return "Деректер көшірмесін экспорттау және қалпына келтіру"
        case .en: return "Export & restore full snapshots"
        }
    }

    private var jsonSnapshotSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Полный снимок счетов, операций, долгов и правил"
        case .kk: return "Шоттар, операциялар, қарыздар мен ережелер көшірмесі"
        case .en: return "Full snapshot of accounts, transactions, debts & rules"
        }
    }

    private var restoreFromFileSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Импорт JSON файла (iOS или Android)"
        case .kk: return "JSON файлынан импорттау (iOS немесе Android)"
        case .en: return "Import JSON file (iOS or Android backup)"
        }
    }

    private var pasteJsonTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Вставить JSON из буфера"
        case .kk: return "Буферден JSON қою"
        case .en: return "Paste Backup JSON"
        }
    }

    private var pasteJsonSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Быстрое восстановление из текста"
        case .kk: return "Мәтіннен жылдам қалпына келтіру"
        case .en: return "Quick restore from pasted JSON text"
        }
    }

    private var encryptedSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Защита паролем AES-256-GCM (PBKDF2)"
        case .kk: return "AES-256-GCM құпиясөзбен қорғау (PBKDF2)"
        case .en: return "AES-256-GCM password protection (PBKDF2)"
        }
    }

    private var exportEncryptedLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Зашифровать"
        case .kk: return "Шифрлау"
        case .en: return "Encrypt"
        }
    }

    private var autoBackupSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Ротация до 5 зашифрованных копий"
        case .kk: return "5 шифрланған көшірмеге дейін сақтау"
        case .en: return "Keeps up to 5 encrypted rotating copies"
        }
    }

    private var restoreActionLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Восстановить"
        case .kk: return "Қалпына келтіру"
        case .en: return "Restore"
        }
    }

    private var dangerZoneTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Сброс данных"
        case .kk: return "Деректерді тазалау"
        case .en: return "Reset Storage"
        }
    }

    private var dangerZoneSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Возврат к начальному набору"
        case .kk: return "Бастапқы деректерге қайтару"
        case .en: return "Restore initial dataset"
        }
    }

    private var resetConfirmLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Сбросить и восстановить демо-данные"
        case .kk: return "Тазалау және демо-деректерді қайтару"
        case .en: return "Reset to Demo Data"
        }
    }

    private var resetDoneLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Данные успешно сброшены"
        case .kk: return "Деректер сәтті тазаланды"
        case .en: return "Data reset complete"
        }
    }

    private var resetWarningMessage: String {
        switch appState.selectedLanguage {
        case .ru: return "Это действие перезапишет текущие счета и операции демонстрационным набором."
        case .kk: return "Бұл әрекет ағымдағы шоттар мен операцияларды бастапқы үлгімен ауыстырады."
        case .en: return "This will replace current entries with the default demo dataset."
        }
    }

    private func restoreSuccessText(_ summary: BackupRestoreSummary) -> String {
        switch appState.selectedLanguage {
        case .ru: return "Восстановлено: \(summary.transactionsCount) операций, \(summary.accountsCount) счетов"
        case .kk: return "Қалпына келтірілді: \(summary.transactionsCount) операция, \(summary.accountsCount) шот"
        case .en: return "Restored \(summary.transactionsCount) transactions, \(summary.accountsCount) accounts"
        }
    }
}

private struct EncryptedDataBox: Identifiable {
    let id = UUID()
    let data: Data
}

#if canImport(UIKit)
private struct BackupShareItem: Identifiable {
    let id = UUID()
    let url: URL
}

private struct BackupActivityShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
#endif

// MARK: - Mini Badge Subview
private struct DataStatMiniBadge: View {
    let count: Int
    let title: String

    var body: some View {
        VStack(spacing: 3) {
            Text("\(count)")
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            Text(title)
                .font(.system(size: 10, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
