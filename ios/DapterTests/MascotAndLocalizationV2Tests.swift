//
//  MascotAndLocalizationV2Tests.swift
//  DapterTests
//
//  XCTest suite for M3 Mascot types, WidgetKit DapyMascotSnapshot persistence,
//  FinanceStore.syncWidgetSnapshot, and AppLocalization v2.0.1 completeness
//  across Kazakh (KK), Russian (RU), and English (EN).
//

import XCTest
@testable import Dapter

final class MascotAndLocalizationV2Tests: XCTestCase {

    private var tempDir: URL!

    override func setUp() {
        super.setUp()
        tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("DapterMascotLocTests_\(UUID().uuidString)", isDirectory: true)
        try? FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
    }

    override func tearDown() {
        if let tempDir {
            try? FileManager.default.removeItem(at: tempDir)
        }
        super.tearDown()
    }

    private struct FullStoreSnapshot {
        let accounts: [Account]
        let transactions: [Transaction]
        let categories: [FinancialCategory]
        let subcategories: [Subcategory]
        let goals: [FinancialGoal]
        let budgets: [CategoryBudget]
        let leaks: [SubscriptionLeak]
        let debts: [Debt]
        let recurringRules: [RecurringRule]
        let impulseCooldowns: [ImpulseCooldown]
        let p2pRules: [P2PRule]
        let customParserRules: [CustomParserRule]
        let deletedTransactionHashes: Set<String>
        let chatMessages: [PersistedChatMessage]
        let lastLearnedMove: LearnedCategoryMove?
        let userProfile: UserProfile

        init(store: FinanceStore) {
            self.accounts = store.accounts
            self.transactions = store.transactions
            self.categories = store.categories
            self.subcategories = store.subcategories
            self.goals = store.goals
            self.budgets = store.budgets
            self.leaks = store.leaks
            self.debts = store.debts
            self.recurringRules = store.recurringRules
            self.impulseCooldowns = store.impulseCooldowns
            self.p2pRules = store.p2pRules
            self.customParserRules = store.customParserRules
            self.deletedTransactionHashes = store.deletedTransactionHashes
            self.chatMessages = store.chatMessages
            self.lastLearnedMove = store.lastLearnedMove
            self.userProfile = store.userProfile
        }

        func restore(to store: FinanceStore) {
            store.accounts = accounts
            store.transactions = transactions
            store.categories = categories
            store.subcategories = subcategories
            store.goals = goals
            store.budgets = budgets
            store.leaks = leaks
            store.debts = debts
            store.recurringRules = recurringRules
            store.impulseCooldowns = impulseCooldowns
            store.p2pRules = p2pRules
            store.customParserRules = customParserRules
            store.deletedTransactionHashes = deletedTransactionHashes
            store.chatMessages = chatMessages
            store.lastLearnedMove = lastLearnedMove
            store.userProfile = userProfile
            store.saveChanges()
            store.syncWidgetSnapshot()
        }
    }

    // MARK: - Mascot Personas, Moods & Widget Projection

    func testMascotPersonasMoodsWidgetMappingAndTriLingualCopy() {
        XCTAssertEqual(Set(AiMascotPersona.allCases), [.dapy, .octo, .capy])
        XCTAssertEqual(AiMascotPersona.fromKey("dapy"), .dapy)
        XCTAssertEqual(AiMascotPersona.fromKey("OCTO"), .octo)
        XCTAssertEqual(AiMascotPersona.fromKey(" capy "), .capy)
        XCTAssertEqual(AiMascotPersona.fromKey("unknown"), .dapy)

        // All 5 AiMascotMood cases -> DapyWidgetMood projection
        XCTAssertEqual(AiMascotMood.allCases.count, 5)
        XCTAssertEqual(AiMascotMood.happy.widgetMood, .happy)
        XCTAssertEqual(AiMascotMood.celebrating.widgetMood, .happy)
        XCTAssertEqual(AiMascotMood.thinking.widgetMood, .thinking)
        XCTAssertEqual(AiMascotMood.alert.widgetMood, .speaking)
        XCTAssertEqual(AiMascotMood.calm.widgetMood, .idle)

        // Reverse widget -> mascot mood mapping
        XCTAssertEqual(DapyWidgetMood.idle.mascotMood, .calm)
        XCTAssertEqual(DapyWidgetMood.happy.mascotMood, .happy)
        XCTAssertEqual(DapyWidgetMood.speaking.mascotMood, .alert)
        XCTAssertEqual(DapyWidgetMood.thinking.mascotMood, .thinking)

        for persona in AiMascotPersona.allCases {
            for code in ["kk", "ru", "en"] {
                XCTAssertFalse(persona.displayName(languageCode: code).trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertFalse(persona.tagline(languageCode: code).trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                let genericHeadline = persona.greetingHeadline(languageCode: code)
                let namedHeadline = persona.greetingHeadline(languageCode: code, userName: "Алия")
                XCTAssertFalse(genericHeadline.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertTrue(namedHeadline.contains("Алия"))

                XCTAssertFalse(persona.greetingSubtitle(languageCode: code).trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertFalse(persona.systemStyleInstruction(languageCode: code).trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                let normalTip = persona.widgetTip(languageCode: code, isOverBudget: false, isWarningPace: false)
                let overTip = persona.widgetTip(languageCode: code, isOverBudget: true, isWarningPace: false)
                let warnTip = persona.widgetTip(languageCode: code, isOverBudget: false, isWarningPace: true)
                XCTAssertFalse(normalTip.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertFalse(overTip.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertFalse(warnTip.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                XCTAssertNotEqual(normalTip, overTip)
                XCTAssertNotEqual(normalTip, warnTip)
            }
        }
    }

    // MARK: - DapyMascotSnapshot & FinanceStore.syncWidgetSnapshot

    func testDapyMascotSnapshotRoundTripPlaceholderAndSyncWidgetSnapshot() throws {
        // 1. Placeholders across kk / ru / en
        for code in ["kk", "ru", "en"] {
            let ph = DapyMascotSnapshot.placeholder(languageCode: code)
            XCTAssertEqual(ph.languageCode, code)
            XCTAssertFalse(ph.headline.isEmpty)
            XCTAssertFalse(ph.tip.isEmpty)
            XCTAssertFalse(ph.safeToSpendFormatted.isEmpty)
        }

        // 2. JSON Codable round-trip
        let fixedDate = Date(timeIntervalSince1970: 1_789_000_000)
        let original = DapyMascotSnapshot(
            mascotRaw: AiMascotPersona.octo.rawValue,
            moodRaw: DapyWidgetMood.thinking.rawValue,
            safeToSpendFormatted: "14 500 ₸",
            headline: "Сәлем, Диас!",
            tip: "Көрсеткіштер тұрақты",
            languageCode: "kk",
            privacyModeEnabled: true,
            updatedAt: fixedDate
        )
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        let jsonData = try encoder.encode(original)

        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let decoded = try decoder.decode(DapyMascotSnapshot.self, from: jsonData)
        XCTAssertEqual(decoded, original)

        // 3. File-backed save & load in tempDir
        let customFile = tempDir.appendingPathComponent("widget/dapter_mascot_snapshot.json")
        XCTAssertNil(DapyMascotSnapshotStore.load(fileURL: customFile))
        DapyMascotSnapshotStore.save(original, fileURL: customFile)
        let loadedFile = try XCTUnwrap(DapyMascotSnapshotStore.load(fileURL: customFile))
        XCTAssertEqual(loadedFile, original)

        // 4. FinanceStore.syncWidgetSnapshot updates DapyMascotSnapshotStore (privacy + mascot + language)
        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        var profile = store.userProfile
        profile.name = "Темирлан"
        profile.aiMascotRaw = AiMascotPersona.capy.rawValue
        profile.appLanguage = .kk
        profile.isPrivacyModeEnabled = true
        store.userProfile = profile

        store.syncWidgetSnapshot(language: .kk)
        let syncedMasked = try XCTUnwrap(DapyMascotSnapshotStore.load())
        XCTAssertEqual(syncedMasked.mascotRaw, "capy")
        XCTAssertEqual(syncedMasked.languageCode, "kk")
        XCTAssertTrue(syncedMasked.privacyModeEnabled)
        XCTAssertEqual(syncedMasked.safeToSpendFormatted, "••••")
        XCTAssertTrue(syncedMasked.headline.contains("Темирлан"))

        store.userProfile.isPrivacyModeEnabled = false
        store.syncWidgetSnapshot(language: .en)
        let syncedVisible = try XCTUnwrap(DapyMascotSnapshotStore.load())
        XCTAssertEqual(syncedVisible.languageCode, "en")
        XCTAssertFalse(syncedVisible.privacyModeEnabled)
        XCTAssertNotEqual(syncedVisible.safeToSpendFormatted, "••••")
    }

    // MARK: - AppLocalization v2.0.1 Completeness & Zero Technical Clutter

    func testAppLocalizationV2CompletenessDisclaimerAndNoTechnicalClutter() {
        let bannedClutterPhrases = [
            "Room DB",
            "Auto-Synced",
            "100% OFFLINE & ZERO TELEMETRY",
            "Wrapped Recap",
            "Open Banking 256-bit"
        ]

        let expectedDisclaimers: [AppLanguage: String] = [
            .ru: "ИИ может ошибаться. Проверяйте важные суммы.",
            .kk: "ЖИ қателесуі мүмкін. Маңызды сомаларды тексеріңіз.",
            .en: "AI can make mistakes. Verify important amounts."
        ]

        for lang in AppLanguage.allCases {
            let loc = AppLocalization.strings(for: lang)

            XCTAssertEqual(loc.appVersion, "Dapter v2.0.1")
            XCTAssertEqual(loc.aiDisclaimer, expectedDisclaimers[lang])

            // Verify all new v2.0.1 strings are non-empty
            let v2Strings: [String] = [
                loc.aiChatTitle, loc.aiChatSubtitle, loc.aiDisclaimer, loc.aiInputPlaceholder,
                loc.aiThinking, loc.aiDeepAnalysis, loc.aiThinkingLevelLabel,
                loc.aiEngineModeLabel, loc.aiEngineLocal, loc.aiEngineCloud, loc.aiEngineEndpoint,
                loc.aiClearChat, loc.aiStopGeneration, loc.aiConfirmSave, loc.aiConfirmAll,
                loc.aiEditDraft, loc.aiDismiss, loc.aiConfirmedBadge, loc.aiDismissedBadge,
                loc.aiAttachPhoto, loc.aiTakePhoto, loc.aiChooseFile,
                loc.aiAttachmentSheetTitle, loc.aiAttachmentSheetSubtitle,
                loc.aiListening, loc.aiTapToSpeak, loc.aiModelCatalog,
                loc.aiTestConnection, loc.aiTestingConnection,
                loc.aiFactsOk, loc.aiHallucinationRisk, loc.aiSourcesLabel,
                loc.aiCreateGoal, loc.aiStartCooldown48h, loc.aiOpenTransactions,
                loc.aiApiKeyLabel, loc.aiApiKeyPlaceholder, loc.aiCloudModelLabel,
                loc.aiServerUrlLabel, loc.aiServerModelLabel, loc.aiServerTokenLabel,
                loc.aiDetectedRamLabel, loc.aiImportModelFile, loc.aiRemoveModel,
                loc.aiRecommendedBadge, loc.aiActiveBadge, loc.aiHeavyModelWarning,
                loc.aiMascotSectionTitle, loc.aiMascotSelectorLabel, loc.aiAssistantSectionTitle,
                loc.aiEmptyPrompt1, loc.aiEmptyPrompt2, loc.aiEmptyPrompt3, loc.aiEmptyPrompt4,
                loc.storageSectionTitle, loc.storageFootprintTitle,
                loc.storageDatabaseLabel, loc.storageAiModelsLabel,
                loc.storageCacheLabel, loc.storageBackupsLabel, loc.storageNotInstalled,
                loc.storageOptimizeDb, loc.storageClearCache, loc.storageManageModels,
                loc.lockoutCountdownLabel,
                loc.recapMonthlyTab, loc.recapYearlyTab, loc.recapYearlyTitle,
                loc.aiInsightTitle, loc.collapseLabel, loc.expandLabel
            ]
            for value in v2Strings {
                XCTAssertFalse(value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty, "Empty v2.0.1 localization string for \(lang.code)")
            }

            // Mirror over EVERY String property on LocalizedStrings to guarantee 0 empty strings & 0 banned clutter labels
            let mirror = Mirror(reflecting: loc)
            for child in mirror.children {
                guard let label = child.label, let text = child.value as? String else { continue }
                XCTAssertFalse(
                    text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                    "LocalizedStrings.\(label) is empty for \(lang.code)"
                )
                for banned in bannedClutterPhrases {
                    XCTAssertFalse(
                        text.localizedCaseInsensitiveContains(banned),
                        "Banned clutter '\(banned)' found in LocalizedStrings.\(label) (\(lang.code)): \(text)"
                    )
                }
            }
        }
    }
}
