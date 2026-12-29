//
//  ReceiptAndVoiceTests.swift
//  DapterTests
//
//  XCTest suite for M2 Receipt & Voice pipelines and AiChatCoordinator:
//  - AiReceiptStructurer (Kaspi/Halyk transfer OCR, RU/KK/EN fiscal receipts, Vision JSON)
//  - WavAudioEncoder (exact 44-byte 16 kHz mono 16-bit PCM RIFF/WAVE header & validation)
//  - AiChatCoordinator (.local end-to-end safety: drafts never mutate FinanceStore until confirmed)
//

import XCTest
@testable import Dapter

final class ReceiptAndVoiceTests: XCTestCase {

    // MARK: - Store Snapshot Helper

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
        }
    }

    // MARK: - AiReceiptStructurer

    func testAiReceiptStructurerParsesKaspiHalykTransfersAndFiscalReceipts() throws {
        // 1. Kaspi transfer screenshot
        let kaspiOcr = """
        Kaspi Gold
        Перевод клиенту
        Получатель: Арман Б.
        -15 000 ₸
        15.09.2026 14:30
        Перевод успешно совершен
        """
        let kaspiDraft = try XCTUnwrap(AiReceiptStructurer.parseOcrText(kaspiOcr, language: .ru))
        XCTAssertEqual(kaspiDraft.merchant, "Арман Б.")
        XCTAssertEqual(kaspiDraft.total, 15_000, accuracy: 0.01)
        XCTAssertEqual(kaspiDraft.currency, "KZT")
        XCTAssertEqual(kaspiDraft.bank, "Kaspi")
        XCTAssertEqual(kaspiDraft.transactionType, .expense)

        // 2. Halyk incoming transfer
        let halykOcr = """
        Halyk Bank
        Входящий перевод
        Отправитель: Айдана К.
        25 000 ₸
        15.09.2026 11:00
        """
        let halykDraft = try XCTUnwrap(AiReceiptStructurer.parseOcrText(halykOcr, language: .ru))
        XCTAssertEqual(halykDraft.merchant, "Айдана К.")
        XCTAssertEqual(halykDraft.total, 25_000, accuracy: 0.01)
        XCTAssertEqual(halykDraft.bank, "Halyk")
        XCTAssertEqual(halykDraft.transactionType, .income)

        // 3. Fiscal cash receipt (ИТОГО + line items)
        let fiscalRu = """
        ТОО "Magnum Cash & Carry"
        БИН 070840001234
        Молоко 2.5%   650 ₸
        Хлеб бородинский   320 ₸
        НДС 12%   103.93 ₸
        ИТОГО К ОПЛАТЕ: 970 ₸
        15.09.2026 18:10
        """
        let ruReceipt = try XCTUnwrap(AiReceiptStructurer.parseOcrText(fiscalRu, language: .ru))
        XCTAssertEqual(ruReceipt.merchant, "Magnum Cash & Carry")
        XCTAssertEqual(ruReceipt.total, 970, accuracy: 0.01)
        XCTAssertEqual(ruReceipt.items.count, 2)
        XCTAssertEqual(ruReceipt.items[0].name, "Молоко 2.5%")
        XCTAssertEqual(ruReceipt.items[0].price, 650, accuracy: 0.01)

        // 4. Kazakh fiscal receipt (БАРЛЫҒЫ)
        let fiscalKk = """
        Small Supermarket
        Шай   1 200 ₸
        Қант   1 250 ₸
        БАРЛЫҒЫ: 2 450 ₸
        """
        let kkReceipt = try XCTUnwrap(AiReceiptStructurer.parseOcrText(fiscalKk, language: .kk))
        XCTAssertEqual(kkReceipt.total, 2_450, accuracy: 0.01)
        XCTAssertEqual(kkReceipt.items.count, 2)

        // 5. English receipt (TOTAL)
        let fiscalEn = """
        Coffee Boom
        Flat White   4.50 USD
        TOTAL: 4.50 USD
        """
        let enReceipt = try XCTUnwrap(AiReceiptStructurer.parseOcrText(fiscalEn, language: .en))
        XCTAssertEqual(enReceipt.total, 4.50, accuracy: 0.01)
        XCTAssertEqual(enReceipt.currency, "USD")
    }

    func testAiReceiptStructurerParseVisionJsonIncludingMarkdownFence() throws {
        let fencedJson = """
        ```json
        {
          "merchant": "ТОО \\"Galmart\\"",
          "total": 12450.5,
          "currency": "KZT",
          "type": "EXPENSE",
          "bank": "Kaspi",
          "date": "2026-09-15",
          "items": [
            {"name": "Авокадо", "price": 2450.5, "quantity": 2},
            {"name": "Лосось", "price": 10000, "quantity": 1}
          ]
        }
        ```
        """
        let draft = try XCTUnwrap(AiReceiptStructurer.parseVisionJson(fencedJson))
        XCTAssertEqual(draft.merchant, "Galmart")
        XCTAssertEqual(draft.total, 12_450.5, accuracy: 0.01)
        XCTAssertEqual(draft.currency, "KZT")
        XCTAssertEqual(draft.transactionType, .expense)
        XCTAssertEqual(draft.bank, "Kaspi")
        XCTAssertEqual(draft.items.count, 2)
        XCTAssertEqual(draft.items[0].quantity, 2, accuracy: 0.01)

        XCTAssertNil(AiReceiptStructurer.parseVisionJson("not json at all"))
        XCTAssertNil(AiReceiptStructurer.parseVisionJson("{}"))
    }

    // MARK: - WavAudioEncoder

    func testWavAudioEncoderHeaderLayoutAndValidation() {
        let samples: [Int16] = [0, 1000, -1000, 32767, -32768]
        let wav = WavAudioEncoder.encode16kHzMonoPcmWav(samples: samples)

        XCTAssertEqual(wav.count, 44 + samples.count * 2)
        XCTAssertTrue(WavAudioEncoder.validateWavHeader(wav))

        let bytes = [UInt8](wav)
        func leUInt16(_ offset: Int) -> UInt16 {
            UInt16(bytes[offset]) | (UInt16(bytes[offset + 1]) << 8)
        }
        func leUInt32(_ offset: Int) -> UInt32 {
            UInt32(bytes[offset])
                | (UInt32(bytes[offset + 1]) << 8)
                | (UInt32(bytes[offset + 2]) << 16)
                | (UInt32(bytes[offset + 3]) << 24)
        }

        XCTAssertEqual(String(bytes: bytes[0..<4], encoding: .ascii), "RIFF")
        XCTAssertEqual(leUInt32(4), UInt32(36 + samples.count * 2))
        XCTAssertEqual(String(bytes: bytes[8..<12], encoding: .ascii), "WAVE")
        XCTAssertEqual(String(bytes: bytes[12..<16], encoding: .ascii), "fmt ")
        XCTAssertEqual(leUInt32(16), 16)     // Subchunk1Size (PCM)
        XCTAssertEqual(leUInt16(20), 1)      // AudioFormat = PCM
        XCTAssertEqual(leUInt16(22), 1)      // Channels = 1 (mono)
        XCTAssertEqual(leUInt32(24), 16_000) // SampleRate = 16 kHz
        XCTAssertEqual(leUInt32(28), 32_000) // ByteRate = 16000 * 1 * 2
        XCTAssertEqual(leUInt16(32), 2)      // BlockAlign = 2
        XCTAssertEqual(leUInt16(34), 16)     // BitsPerSample = 16
        XCTAssertEqual(String(bytes: bytes[36..<40], encoding: .ascii), "data")
        XCTAssertEqual(leUInt32(40), UInt32(samples.count * 2))

        // Empty sample buffer still yields valid 44-byte WAV header
        let emptyWav = WavAudioEncoder.encode16kHzMonoPcmWav(samples: [])
        XCTAssertEqual(emptyWav.count, 44)
        XCTAssertTrue(WavAudioEncoder.validateWavHeader(emptyWav))

        // Truncated or corrupted headers return false
        XCTAssertFalse(WavAudioEncoder.validateWavHeader(Data(bytes.prefix(43))))
        XCTAssertFalse(WavAudioEncoder.validateWavHeader(Data()))

        var badMagic = bytes
        badMagic[0] = 0x58 // 'X' instead of 'R'
        XCTAssertFalse(WavAudioEncoder.validateWavHeader(Data(badMagic)))

        var badRate = bytes
        badRate[24] = 0x44 // Corrupt sample rate
        XCTAssertFalse(WavAudioEncoder.validateWavHeader(Data(badRate)))

        var badChannels = bytes
        badChannels[22] = 2 // Stereo instead of mono
        XCTAssertFalse(WavAudioEncoder.validateWavHeader(Data(badChannels)))
    }

    // MARK: - AiChatCoordinator (.local End-to-End & Safety Invariant)

    @MainActor
    func testAiChatCoordinatorLocalPipelineDraftConfirmationDismissalAndSavingsGoal() async throws {
        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        let acc = Account(
            name: "Kaspi Gold",
            bankName: "Kaspi Bank",
            accountNumber: "*4821",
            balance: 300_000,
            currency: "KZT",
            isDefault: true
        )
        store.accounts = [acc]
        store.transactions = []
        store.categories = FinancialCategory.defaultCategories
        store.subcategories = FinancialCategory.defaultSubcategories
        store.goals = []
        store.budgets = []
        store.debts = []
        store.impulseCooldowns = []
        store.chatMessages = []
        store.userProfile = UserProfile(
            name: "Диас",
            primaryCurrency: "KZT",
            monthlyIncomeTarget: 500_000,
            appLanguage: .ru,
            aiEngineModeRaw: AiEngineMode.local.rawValue
        )
        store.saveChanges()

        let coordinator = AiChatCoordinator(securityService: SecurityService())
        coordinator.clearHistory(store: store)

        // 1. Mutation intent creates pending AddReviewDraft WITHOUT mutating FinanceStore
        await coordinator.processUserMessage("Кофе 1 800 ₸ с Каспи", store: store)

        XCTAssertEqual(store.transactions.count, 0, "Draft MUST NOT auto-save transaction before explicit confirmation")
        XCTAssertEqual(store.accounts.first?.balance ?? 0, 300_000, accuracy: 0.01)
        XCTAssertEqual(store.chatMessages.count, 2)

        let assistantMsg1 = try XCTUnwrap(store.chatMessages.last)
        XCTAssertEqual(assistantMsg1.role, .assistant)
        let coffeeDraft = try XCTUnwrap(assistantMsg1.reviewDrafts.first)
        XCTAssertEqual(coffeeDraft.toolType, .addTransaction)
        XCTAssertEqual(coffeeDraft.amount, 1_800, accuracy: 0.01)
        XCTAssertFalse(coffeeDraft.isConfirmed)
        XCTAssertFalse(coffeeDraft.isDismissed)

        // 2. Explicit confirmAddReviewDraft writes transaction & updates balance
        XCTAssertTrue(coordinator.confirmAddReviewDraft(coffeeDraft, forMessageId: assistantMsg1.id, store: store))
        XCTAssertEqual(store.transactions.count, 1)
        XCTAssertEqual(store.transactions.first?.amount ?? 0, 1_800, accuracy: 0.01)
        XCTAssertEqual(store.accounts.first?.balance ?? 0, 298_200, accuracy: 0.01)

        let confirmedDraft = try XCTUnwrap(store.chatMessages.first(where: { $0.id == assistantMsg1.id })?.reviewDrafts.first)
        XCTAssertTrue(confirmedDraft.isConfirmed)
        XCTAssertFalse(coordinator.confirmAddReviewDraft(confirmedDraft, forMessageId: assistantMsg1.id, store: store))

        // 3. dismissDraft keeps FinanceStore completely unchanged
        await coordinator.processUserMessage("Такси 2 500 ₸", store: store)
        XCTAssertEqual(store.transactions.count, 1)
        let assistantMsg2 = try XCTUnwrap(store.chatMessages.last)
        let taxiDraft = try XCTUnwrap(assistantMsg2.reviewDrafts.first)
        coordinator.dismissDraft(taxiDraft.id, forMessageId: assistantMsg2.id, store: store)
        XCTAssertEqual(store.transactions.count, 1)
        XCTAssertEqual(store.accounts.first?.balance ?? 0, 298_200, accuracy: 0.01)

        let dismissedDraft = try XCTUnwrap(store.chatMessages.first(where: { $0.id == assistantMsg2.id })?.reviewDrafts.first)
        XCTAssertTrue(dismissedDraft.isDismissed)
        XCTAssertFalse(coordinator.confirmAddReviewDraft(dismissedDraft, forMessageId: assistantMsg2.id, store: store))

        // 4. SavingsPlanCoachEngine -> proposeGoalDraft -> requires explicit confirmation
        await coordinator.processUserMessage("Как накопить 120 000 ₸ за 3 месяца на ноутбук?", store: store)
        XCTAssertEqual(store.goals.count, 0)
        let planMsg = try XCTUnwrap(store.chatMessages.last)
        let savingsReport = try XCTUnwrap(coordinator.savingsPlanReports[planMsg.id])
        XCTAssertEqual(savingsReport.targetAmountKzt, 120_000, accuracy: 0.01)

        coordinator.proposeGoalDraft(from: savingsReport, store: store)
        XCTAssertEqual(store.goals.count, 0, "proposeGoalDraft must still wait for user confirmation")
        let goalDraftMsg = try XCTUnwrap(store.chatMessages.last)
        let goalDraft = try XCTUnwrap(goalDraftMsg.reviewDrafts.first)
        XCTAssertEqual(goalDraft.toolType, .addGoal)

        XCTAssertTrue(coordinator.confirmAddReviewDraft(goalDraft, forMessageId: goalDraftMsg.id, store: store))
        XCTAssertEqual(store.goals.count, 1)
        XCTAssertEqual(store.goals.first?.targetAmount ?? 0, 120_000, accuracy: 0.01)

        // 5. clearHistory cleans up persisted messages & in-memory reports
        coordinator.clearHistory(store: store)
        XCTAssertTrue(store.chatMessages.isEmpty)
        XCTAssertTrue(coordinator.savingsPlanReports.isEmpty)
    }

    @MainActor
    func testAiChatCoordinatorProcessAttachmentInvalidImageReturnsHonestFailureNoFabricatedFallback() async throws {
        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        let acc = Account(name: "Kaspi Gold", bankName: "Kaspi Bank", balance: 250_000, currency: "KZT", isDefault: true)
        store.accounts = [acc]
        store.transactions = []
        store.chatMessages = []
        store.userProfile = UserProfile(
            name: "Диас",
            primaryCurrency: "KZT",
            appLanguage: .ru,
            aiEngineModeRaw: AiEngineMode.local.rawValue
        )
        store.saveChanges()

        let coordinator = AiChatCoordinator(securityService: SecurityService())
        let invalidBytes = Data("not-a-valid-image-or-pdf".utf8)
        await coordinator.processAttachment(imageData: invalidBytes, mimeType: "image/jpeg", store: store, language: .ru)

        XCTAssertTrue(store.transactions.isEmpty, "Invalid attachment must not mutate transactions")
        let reply = try XCTUnwrap(store.chatMessages.last)
        XCTAssertEqual(reply.role, .assistant)
        XCTAssertTrue(reply.reviewDrafts.isEmpty, "Invalid attachment must NOT produce a fabricated fallback draft (e.g. 4 250 ₸)")
        XCTAssertFalse(reply.text.contains("4 250"))
        XCTAssertFalse(reply.text.contains("4250"))
        XCTAssertFalse(reply.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
    }

    @MainActor
    func testAiChatCoordinatorAllSevenMutationToolTypesAndUpdateMatching() throws {
        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        let acc = Account(name: "Kaspi Gold", bankName: "Kaspi Bank", accountNumber: "*4821", balance: 400_000, currency: "KZT", isDefault: true)
        store.accounts = [acc]
        store.transactions = []
        store.categories = FinancialCategory.defaultCategories
        store.subcategories = FinancialCategory.defaultSubcategories
        store.goals = []
        store.budgets = []
        store.debts = []
        store.impulseCooldowns = []
        store.chatMessages = []
        store.userProfile = UserProfile(
            name: "Диас",
            primaryCurrency: "KZT",
            appLanguage: .ru,
            aiEngineModeRaw: AiEngineMode.local.rawValue
        )
        store.saveChanges()

        let coordinator = AiChatCoordinator(securityService: SecurityService())

        // 1. .addTransaction
        let addDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "Кофе 1500 ₸ с Каспи",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let addDraft = try XCTUnwrap(addDrafts.first)
        XCTAssertEqual(addDraft.toolType, .addTransaction)
        XCTAssertEqual(addDraft.amount, 1_500, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(addDraft, store: store))
        XCTAssertEqual(store.transactions.count, 1)
        let addedTx = try XCTUnwrap(store.transactions.first)
        XCTAssertEqual(addedTx.amount, 1_500, accuracy: 0.01)

        // 2a. .updateTransaction ("измени кофе с 1500 на 2000" -> updates 1500 -> 2000)
        let updateFromToDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "измени кофе с 1500 на 2000",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let updateFromTo = try XCTUnwrap(updateFromToDrafts.first)
        XCTAssertEqual(updateFromTo.toolType, .updateTransaction)
        XCTAssertEqual(updateFromTo.targetTransactionId, addedTx.id)
        XCTAssertEqual(updateFromTo.amount, 2_000, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(updateFromTo, store: store))
        XCTAssertEqual(store.transactions.first(where: { $0.id == addedTx.id })?.amount ?? 0, 2_000, accuracy: 0.01)

        // 2b. .updateTransaction ("измени кофе на 2500" -> matches by merchant)
        let updateMerchantDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "измени кофе на 2500",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let updateByMerchant = try XCTUnwrap(updateMerchantDrafts.first)
        XCTAssertEqual(updateByMerchant.toolType, .updateTransaction)
        XCTAssertEqual(updateByMerchant.targetTransactionId, addedTx.id)
        XCTAssertEqual(updateByMerchant.amount, 2_500, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(updateByMerchant, store: store))
        XCTAssertEqual(store.transactions.first(where: { $0.id == addedTx.id })?.amount ?? 0, 2_500, accuracy: 0.01)

        // 3. .deleteTransaction
        let deleteDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "удали кофе 2500",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let deleteDraft = try XCTUnwrap(deleteDrafts.first)
        XCTAssertEqual(deleteDraft.toolType, .deleteTransaction)
        XCTAssertEqual(deleteDraft.targetTransactionId, addedTx.id)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(deleteDraft, store: store))
        XCTAssertTrue(store.transactions.isEmpty)

        // 4. .addDebt
        let debtDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "дал в долг Арману 15000 ₸",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let debtDraft = try XCTUnwrap(debtDrafts.first)
        XCTAssertEqual(debtDraft.toolType, .addDebt)
        XCTAssertEqual(debtDraft.amount, 15_000, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(debtDraft, store: store))
        XCTAssertEqual(store.debts.count, 1)
        XCTAssertEqual(store.debts.first?.initialAmount ?? 0, 15_000, accuracy: 0.01)

        // 5. .setBudget
        let budgetDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "поставь лимит на продукты 120000 ₸",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let budgetDraft = try XCTUnwrap(budgetDrafts.first)
        XCTAssertEqual(budgetDraft.toolType, .setBudget)
        XCTAssertEqual(budgetDraft.amount, 120_000, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(budgetDraft, store: store))
        XCTAssertEqual(store.budgets.count, 1)
        XCTAssertEqual(store.budgets.first?.monthlyLimit ?? 0, 120_000, accuracy: 0.01)

        // 6. .addGoal
        let goalDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "создай цель Отпуск 500000 ₸",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let goalDraft = try XCTUnwrap(goalDrafts.first)
        XCTAssertEqual(goalDraft.toolType, .addGoal)
        XCTAssertEqual(goalDraft.amount, 500_000, accuracy: 0.01)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(goalDraft, store: store))
        XCTAssertEqual(store.goals.count, 1)
        XCTAssertEqual(store.goals.first?.targetAmount ?? 0, 500_000, accuracy: 0.01)

        // 7. .addImpulseCooldown
        let cooldownDrafts = AiChatCoordinator.extractMutationDrafts(
            from: "отложи наушники 85000 ₸ на 48 часов",
            snapshot: AiFinanceSnapshot(store: store)
        )
        let cooldownDraft = try XCTUnwrap(cooldownDrafts.first)
        XCTAssertEqual(cooldownDraft.toolType, .addImpulseCooldown)
        XCTAssertEqual(cooldownDraft.amount, 85_000, accuracy: 0.01)
        XCTAssertEqual(cooldownDraft.cooldownHours, 48)
        XCTAssertTrue(coordinator.confirmAddReviewDraft(cooldownDraft, store: store))
        XCTAssertEqual(store.impulseCooldowns.count, 1)
        XCTAssertEqual(store.impulseCooldowns.first?.targetAmount ?? 0, 85_000, accuracy: 0.01)
    }
}
