//
//  AiChatCoordinator.swift
//  Dapter (iOS - Liquid Glass)
//
//  Headless @MainActor @Observable AI chat coordinator connecting FinanceStore,
//  SecurityService, GoogleHydrogenClient, LocalOpenAiEndpointClient,
//  DapterFinanceToolSet, FinancialHistoryQueryEngine, ChatMessageFacts,
//  AffordabilityCoachEngine, SavingsPlanCoachEngine, AiReceiptStructurer,
//  and VoiceInputController.
//
//  Safety invariant: NEVER mutates FinanceStore transactions, budgets, debts,
//  goals, or cooldowns except inside explicit confirmAddReviewDraft / confirmAllDrafts.
//

import Foundation
import Observation

@MainActor
@Observable
public final class AiChatCoordinator {
    public static let shared = AiChatCoordinator()
    public static let maxHistoryTurns = 8
    public static let maxToolRounds = 3

    // MARK: - Observable UI State
    public private(set) var isGenerating: Bool = false
    public private(set) var isStreaming: Bool = false
    public private(set) var isThinking: Bool = false
    public private(set) var isAnalyzingAttachment: Bool = false
    public private(set) var streamingText: String = ""
    public private(set) var streamingMessageId: UUID? = nil
    public private(set) var activeMascotMood: AiMascotMood = .calm
    public private(set) var lastError: String? = nil
    public private(set) var activeTurnLedger: TurnToolLedger? = nil
    public private(set) var latestContext: AiFinancialContext? = nil

    // Per-message structured report attachments for ChatView cards
    public private(set) var affordabilityReports: [UUID: AffordabilityReport] = [:]
    public private(set) var savingsPlanReports: [UUID: SavingsPlanReport] = [:]
    public private(set) var historyQueryResults: [UUID: HistoryQueryResult] = [:]

    public let voiceController: VoiceInputController

    private let contextRepository: AiContextRepository
    private let hydrogenClient: GoogleHydrogenClient
    private let localEndpointClient: LocalOpenAiEndpointClient
    private let securityService: SecurityService
    private let receiptAnalyzer: ReceiptImageAnalyzer
    private var activeTask: Task<Void, Never>? = nil
    private var activeTurnId = UUID()

    public init(
        contextRepository: AiContextRepository = .shared,
        hydrogenClient: GoogleHydrogenClient = GoogleHydrogenClient(),
        localEndpointClient: LocalOpenAiEndpointClient = LocalOpenAiEndpointClient(),
        securityService: SecurityService = .shared,
        receiptAnalyzer: ReceiptImageAnalyzer = .shared,
        voiceController: VoiceInputController? = nil
    ) {
        self.contextRepository = contextRepository
        self.hydrogenClient = hydrogenClient
        self.localEndpointClient = localEndpointClient
        self.securityService = securityService
        self.receiptAnalyzer = receiptAnalyzer
        self.voiceController = voiceController ?? VoiceInputController()
    }

    // MARK: - Send Message Entry Points

    @discardableResult
    public func sendMessage(
        _ rawText: String,
        store: FinanceStore,
        language overrideLanguage: AppLanguage? = nil
    ) -> Task<Void, Never> {
        activeTask?.cancel()
        let turnId = UUID()
        activeTurnId = turnId
        let task = Task<Void, Never> { [weak self] in
            guard let self else { return }
            await self.processUserMessage(rawText, store: store, overrideLanguage: overrideLanguage, turnId: turnId)
        }
        activeTask = task
        return task
    }

    public func processUserMessage(
        _ rawText: String,
        store: FinanceStore,
        overrideLanguage: AppLanguage? = nil
    ) async {
        let turnId = UUID()
        activeTurnId = turnId
        await processUserMessage(rawText, store: store, overrideLanguage: overrideLanguage, turnId: turnId)
    }

    private func processUserMessage(
        _ rawText: String,
        store: FinanceStore,
        overrideLanguage: AppLanguage?,
        turnId: UUID
    ) async {
        let sanitizedUserText = AiContextRepository.sanitizeUserPrompt(rawText)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard !sanitizedUserText.isEmpty else { return }

        let snapshot = AiFinanceSnapshot(store: store)
        let language = overrideLanguage ?? snapshot.userProfile.appLanguage
        let engineMode = AiEngineMode.fromRaw(snapshot.userProfile.aiEngineModeRaw)
        let cloudModel = CloudGoogleAiModel.fromKey(snapshot.userProfile.cloudAiModelRaw)
        let modelDisplayName: String? = {
            switch engineMode {
            case .local: return nil
            case .localEndpoint:
                let m = snapshot.userProfile.localEndpointModel.trimmingCharacters(in: .whitespacesAndNewlines)
                return m.isEmpty ? engineMode.localizedTitle(for: language) : m
            case .cloudHydrogen:
                return cloudModel.fullDisplayName
            }
        }()

        // Snapshot bounded history BEFORE appending current user message
        let boundedHistory = Self.buildBoundedHistory(from: store.chatMessages)

        let userMsg = PersistedChatMessage(
            role: .user,
            text: sanitizedUserText,
            engineMode: engineMode,
            modelDisplayName: modelDisplayName,
            mascotMood: .calm
        )
        store.appendChatMessage(userMsg)

        isGenerating = true
        isStreaming = false
        isThinking = false
        streamingText = ""
        streamingMessageId = nil
        lastError = nil
        activeMascotMood = .thinking

        let turnLedger = TurnToolLedger()
        activeTurnLedger = turnLedger

        defer {
            if activeTurnId == turnId {
                isGenerating = false
                isStreaming = false
                isThinking = false
                streamingText = ""
                streamingMessageId = nil
            }
        }

        // 1. Check deterministic Coaches & History Query first
        if let affordability = AffordabilityCoachEngine.evaluate(userMessage: sanitizedUserText, snapshot: snapshot) {
            await handleStructuredTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                engineMode: engineMode,
                cloudModel: cloudModel,
                modelDisplayName: modelDisplayName,
                boundedHistory: boundedHistory,
                turnLedger: turnLedger,
                fallbackSummary: affordability.summaryText,
                verifiedFactsBrief: Self.formatAffordabilityFactsBrief(affordability),
                mood: affordability.verdict == .riskyWaitCooldown ? .alert : .calm,
                affordabilityReport: affordability,
                turnId: turnId
            )
            return
        }

        if let savingsPlan = SavingsPlanCoachEngine.evaluate(userMessage: sanitizedUserText, snapshot: snapshot) {
            await handleStructuredTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                engineMode: engineMode,
                cloudModel: cloudModel,
                modelDisplayName: modelDisplayName,
                boundedHistory: boundedHistory,
                turnLedger: turnLedger,
                fallbackSummary: savingsPlan.summaryText,
                verifiedFactsBrief: Self.formatSavingsPlanFactsBrief(savingsPlan),
                mood: .happy,
                savingsPlanReport: savingsPlan,
                turnId: turnId
            )
            return
        }

        if let historyReq = FinancialHistoryQueryEngine.parseNaturalLanguageQuery(sanitizedUserText, snapshot: snapshot) {
            let result = FinancialHistoryQueryEngine.execute(historyReq, snapshot: snapshot)
            Self.seedLedger(turnLedger, from: result)
            await handleStructuredTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                engineMode: engineMode,
                cloudModel: cloudModel,
                modelDisplayName: modelDisplayName,
                boundedHistory: boundedHistory,
                turnLedger: turnLedger,
                fallbackSummary: result.summaryText,
                verifiedFactsBrief: Self.formatHistoryQueryFactsBrief(result),
                mood: .happy,
                historyQueryResult: result,
                turnId: turnId
            )
            return
        }

        // 2. Check Mutation Intents (all 7 MutationToolTypes -> AddReviewDrafts, ZERO auto-mutations)
        let drafts = Self.extractMutationDrafts(from: sanitizedUserText, snapshot: snapshot)
        if !drafts.isEmpty {
            let replyText = Self.buildContextualDraftMessage(drafts, language: language)
            let msg = PersistedChatMessage(
                role: .assistant,
                text: replyText,
                engineMode: engineMode,
                modelDisplayName: modelDisplayName,
                mascotMood: .happy,
                reviewDrafts: drafts,
                factCheck: drafts.first?.factCheck ?? .ok
            )
            if activeTurnId == turnId {
                activeMascotMood = .happy
            }
            store.appendChatMessage(msg)
            return
        }

        // 3. Engine-specific Open-Ended Reasoning
        let context = contextRepository.buildContext(
            snapshot: snapshot,
            language: language,
            isCloudFrontier: engineMode == .cloudHydrogen
        )
        latestContext = context
        let toolSet = DapterFinanceToolSet(snapshot: snapshot, ledger: turnLedger)

        switch engineMode {
        case .local:
            let honestMsg = Self.localOfflineOpenEndedFallback(language: language)
            if activeTurnId == turnId {
                activeMascotMood = .calm
            }
            store.appendChatMessage(PersistedChatMessage(
                role: .assistant,
                text: honestMsg,
                engineMode: .local,
                mascotMood: .calm
            ))

        case .cloudHydrogen:
            await runCloudHydrogenTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                cloudModel: cloudModel,
                context: context,
                toolSet: toolSet,
                turnLedger: turnLedger,
                boundedHistory: boundedHistory,
                turnId: turnId
            )

        case .localEndpoint:
            await runLocalEndpointTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                modelDisplayName: modelDisplayName,
                context: context,
                toolSet: toolSet,
                turnLedger: turnLedger,
                boundedHistory: boundedHistory,
                turnId: turnId
            )
        }
    }

    // MARK: - Attachment Processing (Cloud Vision JSON + Apple Vision OCR -> AddReviewDraft)

    public func processAttachment(
        imageData: Data,
        mimeType: String = "image/jpeg",
        store: FinanceStore,
        language overrideLanguage: AppLanguage? = nil
    ) async {
        guard !imageData.isEmpty, !isAnalyzingAttachment else { return }
        isAnalyzingAttachment = true
        activeMascotMood = .thinking
        lastError = nil

        defer {
            isAnalyzingAttachment = false
        }

        let snapshot = AiFinanceSnapshot(store: store)
        let language = overrideLanguage ?? snapshot.userProfile.appLanguage
        let engineMode = AiEngineMode.fromRaw(snapshot.userProfile.aiEngineModeRaw)
        let cloudModel = CloudGoogleAiModel.fromKey(snapshot.userProfile.cloudAiModelRaw)

        var structured: StructuredReceiptDraft? = nil
        var usedCloudVision = false

        // 1. Try Cloud Vision JSON when .cloudHydrogen and API key present
        if engineMode == .cloudHydrogen,
           let apiKey = securityService.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount),
           !apiKey.isEmpty {
            let visionPrompt = """
            Extract structured financial data from this receipt photo or bank transfer screenshot.
            Reply ONLY with valid JSON:
            {"merchant":"string","total":number,"currency":"KZT","type":"EXPENSE","bank":"string","date":"YYYY-MM-DD","items":[{"name":"string","price":number}]}
            """
            if let res = try? await hydrogenClient.generateContent(
                apiKey: apiKey,
                systemPrompt: visionPrompt,
                history: [],
                userMessage: "Extract receipt fields as strict JSON.",
                attachments: [CloudAiInlineData(mimeType: mimeType, data: imageData)],
                thinkingLevel: "low",
                language: language,
                modelId: cloudModel.modelId
            ), let parsed = AiReceiptStructurer.parseVisionJson(res.text) {
                structured = parsed
                usedCloudVision = true
            }
        }

        // 2. Fallback to local Apple Vision OCR / QR parser -> AiReceiptStructurer
        if structured == nil {
            let analysis = await receiptAnalyzer.analyzeImageData(imageData, source: .gallery, language: language)
            if !analysis.isFallback {
                if let qr = analysis.fiscalQr, qr.totalAmount > 0.0 {
                    let title: String
                    switch language {
                    case .kk: title = "Фискалдық чек"
                    case .ru: title = "Фискальный чек"
                    case .en: title = "Fiscal Receipt"
                    }
                    structured = StructuredReceiptDraft(
                        merchant: title,
                        total: qr.totalAmount,
                        currency: "KZT",
                        transactionType: .expense,
                        bank: nil,
                        date: qr.date,
                        items: [],
                        rawText: analysis.rawText
                    )
                } else if let parsed = analysis.structuredReceipt {
                    structured = parsed
                } else if !analysis.rawText.isEmpty {
                    structured = AiReceiptStructurer.parseOcrText(analysis.rawText, language: language)
                }
            }
        }

        guard let receipt = structured, receipt.total > 0.0 else {
            activeMascotMood = .calm
            let failText: String
            switch language {
            case .kk: failText = "Фотодан нақты соманы табу мүмкін болмады. Анығырақ чек немесе соманы мәтінмен жазыңыз."
            case .ru: failText = "Не удалось разобрать сумму на фото. Попробуйте более чёткий чек или напишите сумму текстом."
            case .en: failText = "Couldn't read a clear total from the image. Try a sharper photo or type the amount."
            }
            store.appendChatMessage(PersistedChatMessage(
                role: .assistant,
                text: failText,
                engineMode: engineMode,
                mascotMood: .calm
            ))
            return
        }

        let cleanMerchant = AiContextRepository.sanitizePromptField(receipt.merchant)
        let finalMerchant = cleanMerchant.isEmpty ? (receipt.bank ?? "Receipt") : cleanMerchant
        let itemsNote = receipt.items.prefix(4).map { $0.name }.joined(separator: ", ")

        let matchedAccount = receipt.bank.flatMap { bankHint in
            snapshot.accounts.first(where: {
                !$0.isArchived && (
                    $0.bankName.localizedCaseInsensitiveContains(bankHint) ||
                    $0.name.localizedCaseInsensitiveContains(bankHint)
                )
            })
        } ?? snapshot.accounts.first(where: { $0.isDefault && !$0.isArchived })
          ?? snapshot.accounts.first(where: { !$0.isArchived })

        let tempTx = Transaction(
            title: finalMerchant,
            amount: receipt.total,
            currency: receipt.currency,
            type: receipt.transactionType,
            categoryId: FinancialCategory.idOther,
            date: receipt.date,
            accountId: matchedAccount?.id ?? UUID(),
            note: itemsNote
        )
        let suggestedCat = AiMerchantCategorizer.suggestCategory(
            transaction: tempTx,
            categories: snapshot.categories,
            subcategories: snapshot.subcategories,
            userHistory: snapshot.transactions,
            p2pRules: snapshot.p2pRules
        )?.suggestedCategory ?? snapshot.categories.first(where: { $0.type == receipt.transactionType }) ?? snapshot.categories.first

        let amtToken = receipt.total.truncatingRemainder(dividingBy: 1.0) == 0
            ? "\(Int64(receipt.total.rounded()))"
            : String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), receipt.total)
        let fact = ChatMessageFacts.verifyToolCall(
            userMessage: "\(finalMerchant) \(amtToken) \(receipt.currency)",
            toolName: MutationToolType.addTransaction.rawValue,
            toolAmount: receipt.total,
            isPaymentIntent: true,
            language: language
        )

        let draft = AddReviewDraft(
            toolType: .addTransaction,
            title: finalMerchant,
            amount: receipt.total,
            currency: receipt.currency,
            transactionType: receipt.transactionType,
            categoryId: suggestedCat?.id,
            categoryName: suggestedCat.map { AppLocalization.strings(for: language).localizeCategory($0.name) },
            accountId: matchedAccount?.id,
            accountName: matchedAccount?.name,
            date: receipt.date,
            note: itemsNote,
            factCheck: fact
        )

        let formattedTotal = "\(MoneyMath.formatMoney(receipt.total)) \(CurrencyService.shared.symbol(for: receipt.currency))"
        let visionTag = usedCloudVision ? " (Vision)" : ""
        let itemsSuffix = itemsNote.isEmpty ? "" : " — \(itemsNote)"
        let replyText: String
        switch language {
        case .kk:
            replyText = "Фотодан танылды\(visionTag): \(finalMerchant) — \(formattedTotal)\(itemsSuffix). Төмендегі жобаны тексеріп, растаңыз."
        case .ru:
            replyText = "Распознал с фото\(visionTag): \(finalMerchant) — \(formattedTotal)\(itemsSuffix). Проверьте черновик ниже и подтвердите запись."
        case .en:
            replyText = "Extracted from photo\(visionTag): \(finalMerchant) — \(formattedTotal)\(itemsSuffix). Review and confirm the draft below."
        }

        activeMascotMood = .happy
        store.appendChatMessage(PersistedChatMessage(
            role: .assistant,
            text: replyText,
            engineMode: engineMode,
            modelDisplayName: engineMode == .cloudHydrogen ? cloudModel.fullDisplayName : nil,
            mascotMood: .happy,
            reviewDrafts: [draft],
            factCheck: fact,
            attachmentSummary: finalMerchant
        ))
    }

    // MARK: - Explicit Draft Confirm / Dismiss (ONLY place mutations occur)

    @discardableResult
    public func confirmAddReviewDraft(
        _ draft: AddReviewDraft,
        forMessageId messageId: UUID? = nil,
        store: FinanceStore
    ) -> Bool {
        guard !draft.isConfirmed, !draft.isDismissed else { return false }

        let loc = LocalizedStrings.forLanguage(store.userProfile.appLanguage)
        let cleanTitle = AiContextRepository.sanitizeText(draft.title).trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanNote = AiContextRepository.sanitizeText(draft.note).trimmingCharacters(in: .whitespacesAndNewlines)
        let fallbackAccount = store.accounts.first(where: { $0.id == draft.accountId })
            ?? store.accounts.first(where: { $0.isDefault && !$0.isArchived })
            ?? store.accounts.first(where: { !$0.isArchived })
            ?? store.accounts.first

        switch draft.toolType {
        case .addTransaction:
            guard draft.amount > 0.0, let acc = fallbackAccount else { return false }
            let catId = draft.categoryId
                ?? store.categories.first(where: { $0.type == draft.transactionType })?.id
                ?? FinancialCategory.idOther
            let tx = Transaction(
                title: cleanTitle.isEmpty ? loc.aiDefaultOperationTitle : cleanTitle,
                amount: draft.amount,
                currency: draft.currency.isEmpty ? acc.currency : draft.currency,
                type: draft.transactionType,
                categoryId: catId,
                date: draft.date,
                accountId: acc.id,
                bankSource: acc.bankName,
                note: cleanNote
            )
            store.addTransaction(tx)

        case .updateTransaction:
            guard let targetId = draft.targetTransactionId,
                  var existing = store.transactions.first(where: { $0.id == targetId }) else {
                return false
            }
            if draft.amount > 0.0 { existing.amount = draft.amount }
            if !cleanTitle.isEmpty { existing.title = cleanTitle }
            if let catId = draft.categoryId { existing.categoryId = catId }
            if let accId = draft.accountId { existing.accountId = accId }
            if !cleanNote.isEmpty { existing.note = cleanNote }
            existing.type = draft.transactionType
            store.editTransaction(existing)

        case .deleteTransaction:
            guard let targetId = draft.targetTransactionId,
                  store.transactions.contains(where: { $0.id == targetId }) else {
                return false
            }
            store.deleteTransactionWithTombstone(id: targetId)

        case .addDebt:
            guard draft.amount > 0.0 else { return false }
            let counterparty = draft.counterparty?.trimmingCharacters(in: .whitespacesAndNewlines)
            let resolvedPerson = !cleanTitle.isEmpty
                ? cleanTitle
                : ((counterparty?.isEmpty == false) ? counterparty! : loc.aiDefaultContactTitle)
            let debt = Debt(
                personName: resolvedPerson,
                initialAmount: draft.amount,
                currentAmount: draft.amount,
                type: draft.debtType ?? .lent,
                currency: draft.currency.isEmpty ? store.userProfile.primaryCurrency : draft.currency,
                dueDate: draft.date,
                isSettled: false,
                note: cleanNote,
                linkedAccountId: fallbackAccount?.id
            )
            store.addDebt(debt)

        case .setBudget:
            guard draft.amount > 0.0 else { return false }
            let catId = draft.categoryId
                ?? store.categories.first(where: { $0.type == .expense })?.id
                ?? FinancialCategory.idFood
            let monthKey = (draft.monthKey?.isEmpty == false) ? draft.monthKey! : CategoryBudget.currentMonthKey()
            let budget = CategoryBudget(
                categoryId: catId,
                monthlyLimit: draft.amount,
                monthKey: monthKey
            )
            store.setBudget(budget)

        case .addGoal:
            guard draft.amount > 0.0 else { return false }
            let goal = FinancialGoal(
                title: cleanTitle.isEmpty ? loc.aiDefaultGoalTitle : cleanTitle,
                targetAmount: draft.amount,
                currentAmount: 0.0,
                currency: draft.currency.isEmpty ? store.userProfile.primaryCurrency : draft.currency,
                targetDate: draft.date,
                notes: cleanNote
            )
            store.addGoal(goal)

        case .addImpulseCooldown:
            guard draft.amount > 0.0 else { return false }
            let cooldown = ImpulseCooldown(
                title: cleanTitle.isEmpty ? loc.aiDefaultPurchaseTitle : cleanTitle,
                targetAmount: draft.amount,
                currency: draft.currency.isEmpty ? store.userProfile.primaryCurrency : draft.currency,
                createdAt: Date(),
                durationHours: max(1, draft.cooldownHours),
                status: .pending,
                note: cleanNote
            )
            store.addImpulseCooldown(cooldown)
        }

        // Update persisted message draft state
        updateDraftState(draftId: draft.id, forMessageId: messageId, isConfirmed: true, isDismissed: false, store: store)
        store.syncWidgetSnapshot()
        activeMascotMood = .celebrating
        return true
    }

    @discardableResult
    public func confirmAllDrafts(forMessageId messageId: UUID, store: FinanceStore) -> Int {
        guard let msg = store.chatMessages.first(where: { $0.id == messageId }) else { return 0 }
        var confirmedCount = 0
        for draft in msg.reviewDrafts where !draft.isConfirmed && !draft.isDismissed {
            if confirmAddReviewDraft(draft, forMessageId: messageId, store: store) {
                confirmedCount += 1
            }
        }
        return confirmedCount
    }

    public func dismissDraft(_ draftId: UUID, forMessageId messageId: UUID? = nil, store: FinanceStore) {
        updateDraftState(draftId: draftId, forMessageId: messageId, isConfirmed: false, isDismissed: true, store: store)
        activeMascotMood = .calm
    }

    public func proposeGoalDraft(from report: SavingsPlanReport, store: FinanceStore) {
        let lang = store.userProfile.appLanguage
        let draft = report.toCreateGoalDraft()
        let text: String
        switch lang {
        case .kk: text = "«\(draft.title)» мақсатының жобасы дайын. Төменде растаңыз."
        case .ru: text = "Подготовил черновик цели «\(draft.title)». Подтвердите сохранение ниже."
        case .en: text = "Prepared a goal draft for \"\(draft.title)\". Confirm below to save."
        }
        store.appendChatMessage(PersistedChatMessage(
            role: .assistant,
            text: text,
            engineMode: AiEngineMode.fromRaw(store.userProfile.aiEngineModeRaw),
            mascotMood: .happy,
            reviewDrafts: [draft],
            factCheck: draft.factCheck
        ))
    }

    public func proposeCooldownDraft(from report: AffordabilityReport, hours: Int = 48, store: FinanceStore) {
        let lang = store.userProfile.appLanguage
        let draft = report.toCooldownDraft(hours: hours)
        let text: String
        switch lang {
        case .kk: text = "«\(draft.title)» үшін \(hours) сағаттық кідіріс жобасы дайын. Төменде растаңыз."
        case .ru: text = "Подготовил черновик паузы на \(hours) ч для «\(draft.title)». Подтвердите ниже."
        case .en: text = "Prepared a \(hours)h cooldown draft for \"\(draft.title)\". Confirm below to start the timer."
        }
        store.appendChatMessage(PersistedChatMessage(
            role: .assistant,
            text: text,
            engineMode: AiEngineMode.fromRaw(store.userProfile.aiEngineModeRaw),
            mascotMood: .calm,
            reviewDrafts: [draft],
            factCheck: draft.factCheck
        ))
    }

    public func cancelGeneration() {
        activeTask?.cancel()
        activeTask = nil
        activeTurnId = UUID()
        isGenerating = false
        isStreaming = false
        isThinking = false
        streamingText = ""
        streamingMessageId = nil
        activeMascotMood = .calm
    }

    public func clearHistory(store: FinanceStore) {
        cancelGeneration()
        affordabilityReports.removeAll()
        savingsPlanReports.removeAll()
        historyQueryResults.removeAll()
        latestContext = nil
        activeTurnLedger = nil
        lastError = nil
        activeMascotMood = .calm
        store.clearChatHistory()
    }

    // MARK: - Cloud & Local Endpoint Turn Runners

    private func runCloudHydrogenTurn(
        sanitizedUserText: String,
        snapshot: AiFinanceSnapshot,
        store: FinanceStore,
        language: AppLanguage,
        cloudModel: CloudGoogleAiModel,
        context: AiFinancialContext,
        toolSet: DapterFinanceToolSet,
        turnLedger: TurnToolLedger,
        boundedHistory: [CloudAiChatTurn],
        extraSystemInstruction: String? = nil,
        extraAllowedNumbers: Set<Double> = [],
        attachAffordability: AffordabilityReport? = nil,
        attachSavingsPlan: SavingsPlanReport? = nil,
        attachHistoryQuery: HistoryQueryResult? = nil,
        fallbackOnFailure: String? = nil,
        turnId: UUID? = nil
    ) async {
        let isCurrentTurn: () -> Bool = { [weak self] in
            guard let self else { return false }
            return turnId == nil || self.activeTurnId == turnId
        }
        let apiKey = securityService.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount) ?? ""
        guard !apiKey.isEmpty else {
            if let fallbackOnFailure {
                appendStructuredFallback(
                    text: fallbackOnFailure,
                    engineMode: .cloudHydrogen,
                    modelDisplayName: cloudModel.fullDisplayName,
                    store: store,
                    turnLedger: turnLedger,
                    affordability: attachAffordability,
                    savingsPlan: attachSavingsPlan,
                    historyQuery: attachHistoryQuery
                )
            } else {
                let msg = CloudAiError.missingApiKey(
                    modelName: cloudModel.fullDisplayName,
                    message: GoogleHydrogenClient.missingApiKeyError(language: language, modelDisplayName: cloudModel.fullDisplayName)
                ).localizedDescription
                if isCurrentTurn() {
                    activeMascotMood = .alert
                }
                store.appendChatMessage(PersistedChatMessage(
                    role: .system,
                    text: msg,
                    engineMode: .cloudHydrogen,
                    modelDisplayName: cloudModel.fullDisplayName,
                    mascotMood: .alert,
                    isError: true
                ))
            }
            return
        }

        let effectiveThinkingLevel = snapshot.userProfile.aiEnableThinking
            ? AiThinkingLevel.fromRaw(snapshot.userProfile.aiThinkingLevelRaw).rawValue
            : AiThinkingLevel.low.rawValue
        let fullSystemPrompt = [context.toSystemPrompt(), extraSystemInstruction]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")

        var conversationTurns = boundedHistory
        var currentPrompt = sanitizedUserText
        var finalText = ""
        let targetMsgId = UUID()

        attachReportsIfAny(
            messageId: targetMsgId,
            affordability: attachAffordability,
            savingsPlan: attachSavingsPlan,
            historyQuery: attachHistoryQuery
        )

        do {
            for round in 0..<Self.maxToolRounds {
                try Task.checkCancellation()
                var roundBuffer = ""
                var collectedCalls: [CloudAiFunctionCall] = []

                let stream = hydrogenClient.streamResponse(
                    apiKey: apiKey,
                    systemPrompt: fullSystemPrompt,
                    history: conversationTurns,
                    userMessage: currentPrompt,
                    attachments: [],
                    thinkingLevel: effectiveThinkingLevel,
                    functionDeclarations: DapterFinanceToolSet.functionDeclarations,
                    language: language,
                    modelId: cloudModel.modelId
                )

                for try await event in stream {
                    try Task.checkCancellation()
                    switch event {
                    case .thinking:
                        if isCurrentTurn() {
                            isThinking = true
                        }
                    case .textDelta(let delta):
                        roundBuffer += delta
                        let preview = AiContextRepository.sanitizeAssistantReply(
                            LocalOpenAiEndpointClient.stripThinkBlocks(from: roundBuffer)
                        )
                        if isCurrentTurn() {
                            isThinking = false
                            isStreaming = true
                            streamingMessageId = targetMsgId
                            streamingText = preview
                        }
                    case .functionCall(let call):
                        collectedCalls.append(call)
                    }
                }

                if !collectedCalls.isEmpty && round < (Self.maxToolRounds - 1) {
                    if round == 0 && !currentPrompt.isEmpty {
                        conversationTurns.append(CloudAiChatTurn(role: .user, text: currentPrompt))
                        currentPrompt = ""
                    }
                    var responses: [CloudAiFunctionResponse] = []
                    responses.reserveCapacity(collectedCalls.count)
                    for call in collectedCalls {
                        let toolResultJson = toolSet.executeToolCall(name: call.name, argumentsJson: call.argumentsJson, ledger: turnLedger)
                        responses.append(CloudAiFunctionResponse(name: call.name, responseJson: toolResultJson))
                    }
                    conversationTurns.append(CloudAiChatTurn(role: .assistant, text: "", functionCalls: collectedCalls))
                    conversationTurns.append(CloudAiChatTurn(role: .user, text: "", functionResponses: responses))
                    continue
                } else {
                    finalText = roundBuffer
                    break
                }
            }

            let sanitizedFinal = AiContextRepository.sanitizeAssistantReply(
                LocalOpenAiEndpointClient.stripThinkBlocks(from: finalText)
            )
            guard !sanitizedFinal.isEmpty else {
                if let fallbackOnFailure {
                    appendStructuredFallback(
                        text: fallbackOnFailure,
                        engineMode: .cloudHydrogen,
                        modelDisplayName: cloudModel.fullDisplayName,
                        store: store,
                        turnLedger: turnLedger,
                        messageId: targetMsgId,
                        affordability: attachAffordability,
                        savingsPlan: attachSavingsPlan,
                        historyQuery: attachHistoryQuery
                    )
                    return
                }
                throw CloudAiError.emptyResponse
            }

            let mutationCheck = ChatMessageFacts.verifyAssistantReply(
                sanitizedFinal,
                executedMutationCount: 0,
                turnExecutedMutation: false,
                language: language
            )
            if !mutationCheck.passed {
                if let fallbackOnFailure {
                    appendStructuredFallback(
                        text: fallbackOnFailure,
                        engineMode: .cloudHydrogen,
                        modelDisplayName: cloudModel.fullDisplayName,
                        store: store,
                        turnLedger: turnLedger,
                        messageId: targetMsgId,
                        affordability: attachAffordability,
                        savingsPlan: attachSavingsPlan,
                        historyQuery: attachHistoryQuery
                    )
                } else {
                    if isCurrentTurn() {
                        activeMascotMood = .alert
                    }
                    store.appendChatMessage(PersistedChatMessage(
                        id: targetMsgId,
                        role: .system,
                        text: Self.factBlockedMessage(language: language),
                        engineMode: .cloudHydrogen,
                        modelDisplayName: cloudModel.fullDisplayName,
                        mascotMood: .alert,
                        factCheck: mutationCheck
                    ))
                }
                return
            }

            let grounding = ChatMessageFacts.verifyAnalyticalReply(
                sanitizedFinal,
                ledger: turnLedger,
                context: context,
                allowedNumbers: extraAllowedNumbers,
                userMessage: sanitizedUserText,
                language: language
            )
            let loc = LocalizedStrings.forLanguage(language)
            let factResult = FactCheckResult(
                passed: grounding.passed,
                violations: grounding.violations,
                warnings: grounding.passed ? [] : [loc.aiUnverifiedFiguresWarning]
            )
            let mood: AiMascotMood = grounding.passed ? .happy : .alert
            if isCurrentTurn() {
                activeMascotMood = mood
            }

            store.appendChatMessage(PersistedChatMessage(
                id: targetMsgId,
                role: .assistant,
                text: sanitizedFinal,
                engineMode: .cloudHydrogen,
                modelDisplayName: cloudModel.fullDisplayName,
                mascotMood: mood,
                sourceChips: Array(grounding.sourceChips.prefix(4)),
                factCheck: factResult
            ))
        } catch is CancellationError {
            if isCurrentTurn() {
                activeMascotMood = .calm
            }
        } catch let err as CloudAiError where err == .cancelled {
            if isCurrentTurn() {
                activeMascotMood = .calm
            }
        } catch {
            if let fallbackOnFailure {
                appendStructuredFallback(
                    text: fallbackOnFailure,
                    engineMode: .cloudHydrogen,
                    modelDisplayName: cloudModel.fullDisplayName,
                    store: store,
                    turnLedger: turnLedger,
                    messageId: targetMsgId,
                    affordability: attachAffordability,
                    savingsPlan: attachSavingsPlan,
                    historyQuery: attachHistoryQuery
                )
            } else {
                if isCurrentTurn() {
                    lastError = error.localizedDescription
                    activeMascotMood = .alert
                }
                store.appendChatMessage(PersistedChatMessage(
                    id: targetMsgId,
                    role: .system,
                    text: error.localizedDescription,
                    engineMode: .cloudHydrogen,
                    modelDisplayName: cloudModel.fullDisplayName,
                    mascotMood: .alert,
                    isError: true
                ))
            }
        }
    }

    private func runLocalEndpointTurn(
        sanitizedUserText: String,
        snapshot: AiFinanceSnapshot,
        store: FinanceStore,
        language: AppLanguage,
        modelDisplayName: String?,
        context: AiFinancialContext,
        toolSet: DapterFinanceToolSet,
        turnLedger: TurnToolLedger,
        boundedHistory: [CloudAiChatTurn],
        extraSystemInstruction: String? = nil,
        extraAllowedNumbers: Set<Double> = [],
        attachAffordability: AffordabilityReport? = nil,
        attachSavingsPlan: SavingsPlanReport? = nil,
        attachHistoryQuery: HistoryQueryResult? = nil,
        fallbackOnFailure: String? = nil,
        turnId: UUID? = nil
    ) async {
        let isCurrentTurn: () -> Bool = { [weak self] in
            guard let self else { return false }
            return turnId == nil || self.activeTurnId == turnId
        }
        let baseUrl = snapshot.userProfile.localEndpointUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        let model = snapshot.userProfile.localEndpointModel.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !baseUrl.isEmpty else {
            if let fallbackOnFailure {
                appendStructuredFallback(
                    text: fallbackOnFailure,
                    engineMode: .localEndpoint,
                    modelDisplayName: modelDisplayName,
                    store: store,
                    turnLedger: turnLedger,
                    affordability: attachAffordability,
                    savingsPlan: attachSavingsPlan,
                    historyQuery: attachHistoryQuery
                )
            } else {
                let errMsg: String
                switch language {
                case .kk: errMsg = "Баптауларда жергілікті сервердің (MLX / Ollama) мекенжайын көрсетіңіз."
                case .ru: errMsg = "Укажите URL локального сервера (MLX / Ollama) в Настройках → ИИ-ассистент."
                case .en: errMsg = "Configure your local server URL (MLX / Ollama) in Settings → AI Assistant."
                }
                if isCurrentTurn() {
                    activeMascotMood = .alert
                }
                store.appendChatMessage(PersistedChatMessage(
                    role: .system,
                    text: errMsg,
                    engineMode: .localEndpoint,
                    modelDisplayName: modelDisplayName,
                    mascotMood: .alert,
                    isError: true
                ))
            }
            return
        }

        // Pre-execute read-only tools into TurnToolLedger so local LLM outputs are grounded & chip-attributed
        let balJson = toolSet.getAccountBalances(ledger: turnLedger)
        let catJson = toolSet.getCategoryBreakdown(monthsAgo: 0, ledger: turnLedger)
        let budgetJson = toolSet.getBudgetStatus(ledger: turnLedger)
        let recentJson = toolSet.getRecentTransactions(limit: 5, filter: nil, ledger: turnLedger)
        let preExecutedBrief = """
        [TOOL_SNAPSHOT]
        balances: \(balJson)
        categories: \(catJson)
        budgets: \(budgetJson)
        recent: \(recentJson)
        [/TOOL_SNAPSHOT]
        """

        let fullSystemPrompt = [context.toSystemPrompt(), preExecutedBrief, extraSystemInstruction]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")

        let bearer = securityService.readAiSecret(account: SecurityService.aiLocalEndpointTokenAccount)
        let targetMsgId = UUID()
        attachReportsIfAny(
            messageId: targetMsgId,
            affordability: attachAffordability,
            savingsPlan: attachSavingsPlan,
            historyQuery: attachHistoryQuery
        )

        var buffer = ""
        do {
            let stream = localEndpointClient.streamChatCompletion(
                baseUrl: baseUrl,
                model: model,
                bearerToken: bearer,
                systemPrompt: fullSystemPrompt,
                history: boundedHistory,
                userMessage: sanitizedUserText,
                language: language
            )

            for try await delta in stream {
                try Task.checkCancellation()
                buffer += delta
                let preview = AiContextRepository.sanitizeAssistantReply(
                    LocalOpenAiEndpointClient.stripThinkBlocks(from: buffer)
                )
                if isCurrentTurn() {
                    isStreaming = true
                    streamingMessageId = targetMsgId
                    streamingText = preview
                }
            }

            let sanitizedFinal = AiContextRepository.sanitizeAssistantReply(
                LocalOpenAiEndpointClient.stripThinkBlocks(from: buffer)
            )
            guard !sanitizedFinal.isEmpty else {
                if let fallbackOnFailure {
                    appendStructuredFallback(
                        text: fallbackOnFailure,
                        engineMode: .localEndpoint,
                        modelDisplayName: modelDisplayName,
                        store: store,
                        turnLedger: turnLedger,
                        messageId: targetMsgId,
                        affordability: attachAffordability,
                        savingsPlan: attachSavingsPlan,
                        historyQuery: attachHistoryQuery
                    )
                    return
                }
                throw CloudAiError.emptyResponse
            }

            let mutationCheck = ChatMessageFacts.verifyAssistantReply(
                sanitizedFinal,
                executedMutationCount: 0,
                turnExecutedMutation: false,
                language: language
            )
            if !mutationCheck.passed {
                if let fallbackOnFailure {
                    appendStructuredFallback(
                        text: fallbackOnFailure,
                        engineMode: .localEndpoint,
                        modelDisplayName: modelDisplayName,
                        store: store,
                        turnLedger: turnLedger,
                        messageId: targetMsgId,
                        affordability: attachAffordability,
                        savingsPlan: attachSavingsPlan,
                        historyQuery: attachHistoryQuery
                    )
                } else {
                    if isCurrentTurn() {
                        activeMascotMood = .alert
                    }
                    store.appendChatMessage(PersistedChatMessage(
                        id: targetMsgId,
                        role: .system,
                        text: Self.factBlockedMessage(language: language),
                        engineMode: .localEndpoint,
                        modelDisplayName: modelDisplayName,
                        mascotMood: .alert,
                        factCheck: mutationCheck
                    ))
                }
                return
            }

            let grounding = ChatMessageFacts.verifyAnalyticalReply(
                sanitizedFinal,
                ledger: turnLedger,
                context: context,
                allowedNumbers: extraAllowedNumbers,
                userMessage: sanitizedUserText,
                language: language
            )
            let loc = LocalizedStrings.forLanguage(language)
            let factResult = FactCheckResult(
                passed: grounding.passed,
                violations: grounding.violations,
                warnings: grounding.passed ? [] : [loc.aiUnverifiedFiguresWarning]
            )
            let mood: AiMascotMood = grounding.passed ? .happy : .alert
            if isCurrentTurn() {
                activeMascotMood = mood
            }

            store.appendChatMessage(PersistedChatMessage(
                id: targetMsgId,
                role: .assistant,
                text: sanitizedFinal,
                engineMode: .localEndpoint,
                modelDisplayName: modelDisplayName,
                mascotMood: mood,
                sourceChips: Array(grounding.sourceChips.prefix(4)),
                factCheck: factResult
            ))
        } catch is CancellationError {
            if isCurrentTurn() {
                activeMascotMood = .calm
            }
        } catch let err as CloudAiError where err == .cancelled {
            if isCurrentTurn() {
                activeMascotMood = .calm
            }
        } catch {
            if let fallbackOnFailure {
                appendStructuredFallback(
                    text: fallbackOnFailure,
                    engineMode: .localEndpoint,
                    modelDisplayName: modelDisplayName,
                    store: store,
                    turnLedger: turnLedger,
                    messageId: targetMsgId,
                    affordability: attachAffordability,
                    savingsPlan: attachSavingsPlan,
                    historyQuery: attachHistoryQuery
                )
            } else {
                if isCurrentTurn() {
                    lastError = error.localizedDescription
                    activeMascotMood = .alert
                }
                store.appendChatMessage(PersistedChatMessage(
                    id: targetMsgId,
                    role: .system,
                    text: error.localizedDescription,
                    engineMode: .localEndpoint,
                    modelDisplayName: modelDisplayName,
                    mascotMood: .alert,
                    isError: true
                ))
            }
        }
    }

    private func handleStructuredTurn(
        sanitizedUserText: String,
        snapshot: AiFinanceSnapshot,
        store: FinanceStore,
        language: AppLanguage,
        engineMode: AiEngineMode,
        cloudModel: CloudGoogleAiModel,
        modelDisplayName: String?,
        boundedHistory: [CloudAiChatTurn],
        turnLedger: TurnToolLedger,
        fallbackSummary: String,
        verifiedFactsBrief: String,
        mood: AiMascotMood,
        affordabilityReport: AffordabilityReport? = nil,
        savingsPlanReport: SavingsPlanReport? = nil,
        historyQueryResult: HistoryQueryResult? = nil,
        turnId: UUID? = nil
    ) async {
        let extraNumbers = Set(ChatMessageFacts.extractAmounts(from: verifiedFactsBrief))
        for n in extraNumbers {
            turnLedger.recordNumber(n)
        }

        let canCommentLive: Bool
        switch engineMode {
        case .local:
            canCommentLive = false
        case .cloudHydrogen:
            canCommentLive = !(securityService.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount) ?? "").isEmpty
        case .localEndpoint:
            canCommentLive = !snapshot.userProfile.localEndpointUrl.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        }

        guard canCommentLive else {
            appendStructuredFallback(
                text: fallbackSummary,
                engineMode: engineMode,
                modelDisplayName: modelDisplayName,
                store: store,
                turnLedger: turnLedger,
                mood: mood,
                affordability: affordabilityReport,
                savingsPlan: savingsPlanReport,
                historyQuery: historyQueryResult
            )
            return
        }

        let context = contextRepository.buildContext(
            snapshot: snapshot,
            language: language,
            isCloudFrontier: engineMode == .cloudHydrogen
        )
        latestContext = context
        let toolSet = DapterFinanceToolSet(snapshot: snapshot, ledger: turnLedger)
        let hybridInstruction = Self.hybridInstruction(verifiedFactsBrief: verifiedFactsBrief, language: language)

        switch engineMode {
        case .cloudHydrogen:
            await runCloudHydrogenTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                cloudModel: cloudModel,
                context: context,
                toolSet: toolSet,
                turnLedger: turnLedger,
                boundedHistory: boundedHistory,
                extraSystemInstruction: hybridInstruction,
                extraAllowedNumbers: extraNumbers,
                attachAffordability: affordabilityReport,
                attachSavingsPlan: savingsPlanReport,
                attachHistoryQuery: historyQueryResult,
                fallbackOnFailure: fallbackSummary,
                turnId: turnId
            )
        case .localEndpoint:
            await runLocalEndpointTurn(
                sanitizedUserText: sanitizedUserText,
                snapshot: snapshot,
                store: store,
                language: language,
                modelDisplayName: modelDisplayName,
                context: context,
                toolSet: toolSet,
                turnLedger: turnLedger,
                boundedHistory: boundedHistory,
                extraSystemInstruction: hybridInstruction,
                extraAllowedNumbers: extraNumbers,
                attachAffordability: affordabilityReport,
                attachSavingsPlan: savingsPlanReport,
                attachHistoryQuery: historyQueryResult,
                fallbackOnFailure: fallbackSummary,
                turnId: turnId
            )
        case .local:
            break
        }
    }

    private func appendStructuredFallback(
        text: String,
        engineMode: AiEngineMode,
        modelDisplayName: String?,
        store: FinanceStore,
        turnLedger: TurnToolLedger,
        messageId: UUID = UUID(),
        mood: AiMascotMood = .happy,
        affordability: AffordabilityReport? = nil,
        savingsPlan: SavingsPlanReport? = nil,
        historyQuery: HistoryQueryResult? = nil
    ) {
        attachReportsIfAny(
            messageId: messageId,
            affordability: affordability,
            savingsPlan: savingsPlan,
            historyQuery: historyQuery
        )
        activeMascotMood = mood
        store.appendChatMessage(PersistedChatMessage(
            id: messageId,
            role: .assistant,
            text: text,
            engineMode: engineMode,
            modelDisplayName: modelDisplayName,
            mascotMood: mood,
            sourceChips: Array(turnLedger.sources.prefix(4)),
            factCheck: .ok
        ))
    }

    private func attachReportsIfAny(
        messageId: UUID,
        affordability: AffordabilityReport?,
        savingsPlan: SavingsPlanReport?,
        historyQuery: HistoryQueryResult?
    ) {
        if let affordability { affordabilityReports[messageId] = affordability }
        if let savingsPlan { savingsPlanReports[messageId] = savingsPlan }
        if let historyQuery { historyQueryResults[messageId] = historyQuery }
    }

    private func updateDraftState(
        draftId: UUID,
        forMessageId messageId: UUID?,
        isConfirmed: Bool,
        isDismissed: Bool,
        store: FinanceStore
    ) {
        for idx in store.chatMessages.indices {
            if let messageId, store.chatMessages[idx].id != messageId { continue }
            if let dIdx = store.chatMessages[idx].reviewDrafts.firstIndex(where: { $0.id == draftId }) {
                var updatedMsg = store.chatMessages[idx]
                updatedMsg.reviewDrafts[dIdx].isConfirmed = isConfirmed
                updatedMsg.reviewDrafts[dIdx].isDismissed = isDismissed
                store.updateChatMessage(updatedMsg)
                return
            }
        }
    }

    // MARK: - Mutation Intent Parser (All 7 MutationToolTypes)

    public static func extractMutationDrafts(
        from sanitizedUserText: String,
        snapshot: AiFinanceSnapshot
    ) -> [AddReviewDraft] {
        guard ChatMessageFacts.isPaymentOrMutationIntent(sanitizedUserText) else {
            return []
        }

        let language = snapshot.userProfile.appLanguage
        let loc = AppLocalization.strings(for: language)
        let currency = detectCurrency(sanitizedUserText, snapshot: snapshot)
        let matchedAccount = matchMentionedAccount(sanitizedUserText, snapshot: snapshot)
        let primaryAccount = matchedAccount
            ?? snapshot.accounts.first(where: { $0.isDefault && !$0.isArchived })
            ?? snapshot.accounts.first(where: { !$0.isArchived })
            ?? snapshot.accounts.first

        // 1. Impulse Cooldown
        if matchesRegex(sanitizedUserText, impulseCooldownIntentRegex) {
            let hours = extractCooldownHours(sanitizedUserText)
            let strippedDuration = replaceRegex(sanitizedUserText, durationStripRegex, with: " ")
            if let amt = ChatMessageFacts.extractAmounts(from: strippedDuration).first(where: { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }) {
                let rawTitle = cleanSpecializedTitle(strippedDuration, extraStripRegex: impulseStripRegex)
                let title = rawTitle.isEmpty ? loc.aiDefaultPurchaseTitle : rawTitle
                let fact = ChatMessageFacts.verifyToolCall(
                    userMessage: sanitizedUserText,
                    toolName: MutationToolType.addImpulseCooldown.rawValue,
                    toolAmount: amt,
                    isPaymentIntent: true,
                    language: language
                )
                return [
                    AddReviewDraft(
                        toolType: .addImpulseCooldown,
                        title: title,
                        amount: amt,
                        currency: currency,
                        transactionType: .expense,
                        categoryName: "\(hours)h",
                        accountId: primaryAccount?.id,
                        accountName: primaryAccount?.name,
                        date: snapshot.now,
                        cooldownHours: hours,
                        factCheck: fact
                    )
                ]
            }
        }

        // 2. Budget Limit
        if matchesRegex(sanitizedUserText, budgetIntentRegex) {
            if let amt = ChatMessageFacts.extractAmounts(from: sanitizedUserText).first(where: { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }) {
                let cleanedForCat = cleanSpecializedTitle(sanitizedUserText, extraStripRegex: budgetStripRegex)
                let cat = matchCategory(
                    userText: cleanedForCat.isEmpty ? sanitizedUserText : cleanedForCat,
                    merchant: cleanedForCat,
                    txType: .expense,
                    snapshot: snapshot
                )
                let catDisplay = cat.map { loc.localizeCategory($0.name) } ?? (cleanedForCat.isEmpty ? "Бюджет" : cleanedForCat)
                let fact = ChatMessageFacts.verifyToolCall(
                    userMessage: sanitizedUserText,
                    toolName: MutationToolType.setBudget.rawValue,
                    toolAmount: amt,
                    isPaymentIntent: true,
                    language: language
                )
                return [
                    AddReviewDraft(
                        toolType: .setBudget,
                        title: catDisplay,
                        amount: amt,
                        currency: currency,
                        transactionType: .expense,
                        categoryId: cat?.id,
                        categoryName: catDisplay,
                        accountId: primaryAccount?.id,
                        accountName: primaryAccount?.name,
                        date: snapshot.now,
                        monthKey: snapshot.currentMonthKey,
                        factCheck: fact
                    )
                ]
            }
        }

        // 3. Savings Goal
        if matchesRegex(sanitizedUserText, goalIntentRegex) {
            let withoutDuration = replaceRegex(sanitizedUserText, durationPeriodStripRegex, with: " ")
            if let amt = ChatMessageFacts.extractAmounts(from: withoutDuration).first(where: { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }) {
                let rawTitle = cleanSpecializedTitle(withoutDuration, extraStripRegex: goalStripRegex)
                let title = rawTitle.count >= 2
                    ? rawTitle.prefix(1).uppercased(with: language.locale) + rawTitle.dropFirst()
                    : loc.aiDefaultGoalTitle
                let dueDate = extractRelativeDueDate(sanitizedUserText, now: snapshot.now) ?? snapshot.now
                let fact = ChatMessageFacts.verifyToolCall(
                    userMessage: sanitizedUserText,
                    toolName: MutationToolType.addGoal.rawValue,
                    toolAmount: amt,
                    isPaymentIntent: true,
                    language: language
                )
                return [
                    AddReviewDraft(
                        toolType: .addGoal,
                        title: title,
                        amount: amt,
                        currency: currency,
                        transactionType: .income,
                        categoryName: title,
                        accountId: primaryAccount?.id,
                        accountName: primaryAccount?.name,
                        date: dueDate,
                        factCheck: fact
                    )
                ]
            }
        }

        // 4. Debt (Lent / Borrowed)
        if matchesRegex(sanitizedUserText, debtIntentRegex) {
            if let amt = ChatMessageFacts.extractAmounts(from: sanitizedUserText).first(where: { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }) {
                let debtType: DebtType = matchesRegex(sanitizedUserText, debtBorrowedRegex) ? .borrowed : .lent
                let dueDate = extractRelativeDueDate(sanitizedUserText, now: snapshot.now)
                let person = extractDebtPersonName(sanitizedUserText, language: language)
                let fact = ChatMessageFacts.verifyToolCall(
                    userMessage: sanitizedUserText,
                    toolName: MutationToolType.addDebt.rawValue,
                    toolAmount: amt,
                    isPaymentIntent: true,
                    language: language
                )
                return [
                    AddReviewDraft(
                        toolType: .addDebt,
                        title: person,
                        amount: amt,
                        currency: currency,
                        transactionType: debtType == .lent ? .expense : .income,
                        categoryName: debtType.localizedName(for: language),
                        accountId: primaryAccount?.id,
                        accountName: primaryAccount?.name,
                        date: dueDate ?? snapshot.now,
                        debtType: debtType,
                        counterparty: person,
                        factCheck: fact
                    )
                ]
            }
        }

        // 5. Update / Delete transaction
        if matchesRegex(sanitizedUserText, deleteIntentRegex) || matchesRegex(sanitizedUserText, updateIntentRegex) {
            if let single = extractSingleTransactionDraft(
                segmentText: sanitizedUserText,
                snapshot: snapshot,
                primaryAccount: primaryAccount,
                language: language,
                strings: loc
            ) {
                return [single]
            }
            return []
        }

        // 6. Multi-transaction split ("кофе 1500 и такси 2200 с Каспи")
        let segments = splitMultiTransactionSegments(sanitizedUserText)
        if segments.count > 1 {
            let drafts = segments.compactMap { seg -> AddReviewDraft? in
                let segAcc = matchMentionedAccount(seg, snapshot: snapshot) ?? primaryAccount
                return extractSingleTransactionDraft(
                    segmentText: seg,
                    snapshot: snapshot,
                    primaryAccount: segAcc,
                    language: language,
                    strings: loc
                )
            }
            if drafts.count > 1 {
                return drafts
            }
        }

        // 7. Standard single transaction
        if let single = extractSingleTransactionDraft(
            segmentText: sanitizedUserText,
            snapshot: snapshot,
            primaryAccount: primaryAccount,
            language: language,
            strings: loc
        ) {
            return [single]
        }
        return []
    }

    private static func extractSingleTransactionDraft(
        segmentText: String,
        snapshot: AiFinanceSnapshot,
        primaryAccount: Account?,
        language: AppLanguage,
        strings: LocalizedStrings
    ) -> AddReviewDraft? {
        let mutationType: MutationToolType
        if matchesRegex(segmentText, deleteIntentRegex) {
            mutationType = .deleteTransaction
        } else if matchesRegex(segmentText, updateIntentRegex) {
            mutationType = .updateTransaction
        } else {
            mutationType = .addTransaction
        }

        let withoutIds = replaceRegex(segmentText, explicitTxIdRegex, with: " ")
        let withoutDurations = replaceRegex(withoutIds, durationPeriodStripRegex, with: " ")
        let amounts = ChatMessageFacts.extractAmounts(from: withoutDurations)
            .filter { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }
        let explicitAmount = (mutationType == .updateTransaction) ? amounts.last : amounts.first
        let currency = detectCurrency(segmentText, snapshot: snapshot)

        if mutationType == .updateTransaction || mutationType == .deleteTransaction {
            guard let targetTx = findTargetTransaction(
                segmentText: segmentText,
                amounts: amounts,
                mutationType: mutationType,
                transactions: snapshot.transactions
            ) else {
                return nil
            }
            let matchedCat = snapshot.categories.first(where: { $0.id == targetTx.categoryId })
            let targetAcc = snapshot.accounts.first(where: { $0.id == targetTx.accountId }) ?? primaryAccount
            let resolvedAmount = explicitAmount ?? targetTx.amount
            let fact = ChatMessageFacts.verifyToolCall(
                userMessage: segmentText,
                toolName: mutationType.rawValue,
                toolAmount: explicitAmount,
                isPaymentIntent: true,
                language: language
            )
            return AddReviewDraft(
                toolType: mutationType,
                title: targetTx.title,
                amount: resolvedAmount,
                currency: targetTx.currency.isEmpty ? currency : targetTx.currency,
                transactionType: targetTx.type,
                categoryId: targetTx.categoryId,
                categoryName: matchedCat.map { strings.localizeCategory($0.name) },
                accountId: targetAcc?.id,
                accountName: targetAcc?.name,
                date: targetTx.date,
                note: targetTx.note,
                targetTransactionId: targetTx.id,
                factCheck: fact
            )
        }

        guard let amount = explicitAmount else { return nil }
        let txType = detectTransactionType(segmentText)
        let merchantText = replaceRegex(segmentText, accountMentionStripRegex, with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
        let merchant = extractMerchantName(merchantText)
        let matchedCat = matchCategory(
            userText: merchantText,
            merchant: merchant,
            txType: txType,
            snapshot: snapshot
        )
        let catDisplay = matchedCat.map { strings.localizeCategory($0.name) }
        let finalTitle = merchant.isEmpty ? (catDisplay ?? strings.aiDefaultOperationTitle) : merchant
        let fact = ChatMessageFacts.verifyToolCall(
            userMessage: segmentText,
            toolName: MutationToolType.addTransaction.rawValue,
            toolAmount: amount,
            isPaymentIntent: true,
            language: language
        )

        return AddReviewDraft(
            toolType: .addTransaction,
            title: finalTitle,
            amount: amount,
            currency: currency,
            transactionType: txType,
            categoryId: matchedCat?.id,
            categoryName: catDisplay,
            accountId: primaryAccount?.id,
            accountName: primaryAccount?.name,
            date: snapshot.now,
            factCheck: fact
        )
    }

    // MARK: - Formatting & Helpers

    private static func seedLedger(_ ledger: TurnToolLedger, from result: HistoryQueryResult) {
        ledger.recordNumber(result.totalAmountKzt)
        ledger.recordNumber(result.averageAmountKzt)
        for item in result.topItems {
            ledger.recordNumber(item.amountKzt)
            ledger.recordSource(label: item.merchant, amountKzt: item.amountKzt, filterQuery: item.merchant)
        }
        for group in result.topGroups {
            ledger.recordNumber(group.totalKzt)
            if let limit = group.limitKzt { ledger.recordNumber(limit) }
            ledger.recordSource(label: group.label, amountKzt: group.totalKzt, filterQuery: result.filterQueryHint)
        }
    }

    private static func buildBoundedHistory(from messages: [PersistedChatMessage]) -> [CloudAiChatTurn] {
        messages
            .filter { ($0.role == .user || $0.role == .assistant) && !$0.isError && !$0.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .suffix(maxHistoryTurns)
            .map { CloudAiChatTurn(role: $0.role, text: $0.text) }
    }

    private static func localOfflineOpenEndedFallback(language: AppLanguage) -> String {
        switch language {
        case .kk:
            return "Бұл сұрақ еркін талқылауды қажет етеді. Жергілікті ЖИ режимінде мен нақты шығындарды, бюджеттерді, қарыздарды, чектерді және сатып алу мүмкіндігін интернетсіз есептеймін. Еркін сұхбат үшін Баптауларда Google Hydrogen (API кілті) немесе жергілікті OpenAI-серверді қосыңыз."
        case .ru:
            return "В полностью офлайн-режиме я точно считаю ваши расходы, остатки, бюджеты, долги, чеки и оцениваю покупки, но свободный диалог требует внешней модели. Подключите Google Hydrogen (API-ключ) или локальный OpenAI-совместимый сервер (MLX/Ollama) в Настройках → ИИ-ассистент."
        case .en:
            return "In pure offline mode I compute exact spending, balances, budgets, debts, receipts, and affordability simulations locally, while open-ended reasoning requires an external model. Connect Google Hydrogen (API key) or a local OpenAI-compatible server (MLX/Ollama) in Settings → AI Assistant."
        }
    }

    private static func factBlockedMessage(language: AppLanguage) -> String {
        switch language {
        case .kk: return "Жауап фактілерді тексеруден өтпеді — деректерді растамай өзгеріс енгізілмейді."
        case .ru: return "Ответ заблокирован проверкой фактов: ни одна запись не изменяется без вашего подтверждения."
        case .en: return "Reply blocked by fact verification: no records are modified without your confirmation."
        }
    }

    private static func buildContextualDraftMessage(_ drafts: [AddReviewDraft], language: AppLanguage) -> String {
        if drafts.count > 1 {
            switch language {
            case .kk: return "Бірден \(drafts.count) жобаны дайындадым — төменде сомалары мен санаттарын тексеріп, растаңыз."
            case .ru: return "Собрал сразу \(drafts.count) черновика — проверьте суммы и категории ниже и подтвердите, если всё верно."
            case .en: return "Prepared \(drafts.count) drafts at once — check the amounts and categories below and confirm when ready."
            }
        }
        guard let item = drafts.first else { return "" }
        let sym = CurrencyService.shared.symbol(for: item.currency)
        let amtText = "\(MoneyMath.formatMoney(item.amount)) \(sym)"
        let label = item.title.trimmingCharacters(in: .whitespacesAndNewlines)

        switch language {
        case .kk:
            switch item.toolType {
            case .setBudget: return "«\(label)» үшін \(amtText) лимит жобасы дайын. Төменде растаңыз."
            case .addGoal: return "«\(label)» (\(amtText)) мақсат жобасы дайын. Төменде тексеріп, растаңыз."
            case .addDebt: return "Қарыз жобасы дайын (\(label) \(amtText)). Төменде тексеріп, растаңыз."
            case .addImpulseCooldown: return "«\(label)» (\(amtText)) үшін кідіріс жобасы дайын. Төменде растаңыз."
            default: return "Жоба дайын: \(label) — \(amtText). Төменде тексеріп, растаңыз."
            }
        case .ru:
            switch item.toolType {
            case .setBudget: return "Подготовил лимит для категории «\(label)» — \(amtText) в месяц. Проверьте и подтвердите ниже."
            case .addGoal: return "Собрал цель «\(label)» на \(amtText). Если всё подходит, подтвердите ниже."
            case .addDebt: return "Подготовил черновик долга (\(label)) на \(amtText). Проверьте и подтвердите ниже."
            case .addImpulseCooldown: return "Сделал черновик паузы на покупку «\(label)» (\(amtText)). Подтвердите ниже, чтобы запустить таймер."
            case .deleteTransaction: return "Подготовил удаление операции «\(label)» (\(amtText)). Подтвердите ниже."
            case .updateTransaction: return "Подготовил изменение операции «\(label)» (\(amtText)). Подтвердите ниже."
            case .addTransaction: return "Собрал черновик: «\(label)» — \(amtText). Проверьте детали и подтвердите ниже."
            }
        case .en:
            switch item.toolType {
            case .setBudget: return "Drafted a monthly limit of \(amtText) for \(label). Confirm below if it looks right."
            case .addGoal: return "Drafted your goal \"\(label)\" for \(amtText). Confirm below to save it."
            case .addDebt: return "Drafted a debt record for \(label) (\(amtText)). Check and confirm below."
            case .addImpulseCooldown: return "Set up a cooldown draft for \(label) (\(amtText)). Confirm below to start the timer."
            case .deleteTransaction: return "Prepared deletion draft for \"\(label)\" (\(amtText)). Confirm below."
            case .updateTransaction: return "Prepared update draft for \"\(label)\" (\(amtText)). Confirm below."
            case .addTransaction: return "Draft ready: \(label) — \(amtText). Review and confirm below."
            }
        }
    }

    private static func hybridInstruction(verifiedFactsBrief: String, language: AppLanguage) -> String {
        switch language {
        case .kk:
            return "\n[НАҚТЫ ЕСЕПТЕР]\n\(verifiedFactsBrief)\n[/НАҚТЫ ЕСЕПТЕР]\nОсы нақты сандар бар карточка жауабыңның астында көрсетіледі. Тек [НАҚТЫ ЕСЕПТЕР] мен [ДЕРЕКТЕР] сандарына сүйеніп, тірі әрі пайдалы пікір жаз."
        case .ru:
            return "\n[ТОЧНЫЕ РАСЧЁТЫ]\n\(verifiedFactsBrief)\n[/ТОЧНЫЕ РАСЧЁТЫ]\nИнтерактивная карточка с этими цифрами уже показана пользователю под твоим сообщением. Опирайся строго на цифры из [ТОЧНЫЕ РАСЧЁТЫ] и [ДАННЫЕ], дай живой человеческий разбор и 1 практичный шаг."
        case .en:
            return "\n[VERIFIED FACTS]\n\(verifiedFactsBrief)\n[/VERIFIED FACTS]\nAn interactive card with these exact numbers is shown right below your reply. Use ONLY exact figures from [VERIFIED FACTS] and [DATA], and give a natural human takeaway."
        }
    }

    private static func formatAffordabilityFactsBrief(_ report: AffordabilityReport) -> String {
        var lines: [String] = [
            "Type: Affordability simulation",
            "Item: \(report.itemTitle)",
            "Price: \(MoneyMath.formatMoney(report.priceKzt)) KZT",
            "Current balance: \(MoneyMath.formatMoney(report.currentBalanceKzt)) KZT",
            "Balance after cash: \(MoneyMath.formatMoney(report.balanceAfterCashKzt)) KZT"
        ]
        if let months = report.installmentMonths, let monthly = report.monthlyPaymentKzt {
            lines.append("Installment: \(months) months, \(MoneyMath.formatMoney(monthly)) KZT/mo")
        }
        if let before = report.runwayBeforeDays, let after = report.runwayAfterCashDays {
            lines.append("Cash runway: \(before) days -> \(after) days")
        }
        lines.append("Verdict: \(report.verdict.rawValue)")
        return lines.joined(separator: "\n")
    }

    private static func formatSavingsPlanFactsBrief(_ report: SavingsPlanReport) -> String {
        var lines: [String] = [
            "Type: Savings plan",
            "Goal: \(report.goalTitle)",
            "Target: \(MoneyMath.formatMoney(report.targetAmountKzt)) KZT (\(report.horizonLabel))",
            "Required pace: \(MoneyMath.formatMoney(report.requiredPerDayKzt)) KZT/day, \(MoneyMath.formatMoney(report.requiredPerWeekKzt)) KZT/week, \(MoneyMath.formatMoney(report.requiredPerMonthKzt)) KZT/month",
            "Last 30d expenses: \(MoneyMath.formatMoney(report.recentMonthlyExpenseKzt)) KZT, income: \(MoneyMath.formatMoney(report.recentMonthlyIncomeKzt)) KZT"
        ]
        if let surplus = report.currentMonthlySurplusKzt {
            lines.append("Monthly surplus: \(MoneyMath.formatMoney(surplus)) KZT")
        }
        for trim in report.trimSuggestions.prefix(3) {
            lines.append("- \(trim.categoryName): \(MoneyMath.formatMoney(trim.currentMonthlyKzt)) KZT/mo -> trim ~\(MoneyMath.formatMoney(trim.suggestedCutKzt)) KZT/mo")
        }
        return lines.joined(separator: "\n")
    }

    private static func formatHistoryQueryFactsBrief(_ result: HistoryQueryResult) -> String {
        var lines: [String] = [
            "Type: \(result.intent.rawValue)",
            "Title: \(result.title)",
            "Period: \(result.periodLabel)",
            "Total: \(MoneyMath.formatMoney(result.totalAmountKzt)) KZT (\(result.matchCount) ops, avg \(MoneyMath.formatMoney(result.averageAmountKzt)) KZT)"
        ]
        if let delta = result.comparisonDeltaText {
            lines.append("Delta: \(delta)")
        }
        for g in result.topGroups.prefix(5) {
            lines.append("- \(g.label): \(MoneyMath.formatMoney(g.totalKzt)) KZT")
        }
        for item in result.topItems.prefix(4) {
            lines.append("- \(item.merchant): \(MoneyMath.formatMoney(item.amountKzt)) KZT")
        }
        return lines.joined(separator: "\n")
    }

    // MARK: - Regex Constants & Matchers

    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"

    private static let deleteIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:удали(?:те)?|удалить|убери(?:те)?|убрать|өшір|delete|remove)\(wbEnd)")
    private static let updateIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|өзгерт|update|edit)\(wbEnd)")
    private static let transferIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:перевод|перев[её]л[аи]?|аударым|transfer)\(wbEnd)")
    private static let incomeIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:доход|зарплат[ауы]?|аванс|получил[аи]?|заработал[аи]?|пополнил[аи]?|кэшбэк|кіріс|жалақы|табыс|алдым|income|salary|earned|received|cashback)\(wbEnd)")
    private static let explicitTxIdRegex = try? NSRegularExpression(pattern: "(?i)(?:#|\(wbStart)id[:\\s#]*)(\\d+)")
    private static let lastTxHintRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:последн(?:юю|ей|ий|яя)|соңғы|last|latest)\(wbEnd)")
    private static let locationMerchantRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:в|во|at|in|from)\\s+([A-Za-zА-Яа-яЁёӘІҢҒҮҰҚӨҺәіңғүұқөһ0-9][A-Za-zА-Яа-яЁёӘІҢҒҮҰҚӨҺәіңғүұқөһ0-9\\s\\-&'.]{1,40})$")
    private static let amountStripRegex = try? NSRegularExpression(pattern: "(?i)(?<![\\d.,])(?:\\d{1,3}(?:[\\s\\u00A0\\u202F,.]\\d{3})+|\\d+)(?:[.,]\\d{1,2})?(?:\\s*(?:тыс\\.?|тысяч[аи]?|мың|млн\\.?|миллион(?:ов|а)?|к|k|m|м)(?![\\p{L}]))?")
    private static let currencyStripRegex = try? NSRegularExpression(pattern: "(?i)(?:₸|\\$|€|₽|£|\(wbStart)(?:kzt|тг|тенге|теңге|usd|eur|rub|руб(?:лей|ля)?|gbp|доллар(?:ов|а)?|евро)\(wbEnd))")
    private static let commandFillerStripRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:добавь(?:те)?|добавишь|добавить|запиши(?:те)?|записать|внеси(?:те)?|внести|создай(?:те)?|создать|удали(?:те)?|удалить|убери(?:те)?|убрать|измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|потратил[аи]?|купил[аи]?|оплатил[аи]?|заплатил[аи]?|перев[её]л[аи]?|получил[аи]?|заработал[аи]?|пополнил[аи]?|расход[ыа]?|доход[ыа]?|трату|трата|покупк[аиу]|операци[юяи]|транзакци[юяи]|плат[её]ж|чек|add|log|record|create|spent|paid|bought|expense|income|transaction|қос|жаз|шығын|кіріс|жұмсадым|төледім|алдым)\(wbEnd)")
    private static let multiTxSplitRegex = try? NSRegularExpression(pattern: "(?i)(?:\\s*(?:,|;|\\n|\\+)\\s*|\\s+(?:и|плюс|және|and|plus)\\s+)")
    private static let accountMentionStripRegex = try? NSRegularExpression(pattern: "(?i)(?:(?:с|со|на|через|по|from|with|via)\\s+)?(?:карты?\\s+|счёта?\\s+|счета?\\s+)?(?:каспи(?:\\s+голд)?|kaspi(?:\\s+gold)?|халык\\p{L}*|халық\\p{L}*|halyk(?:\\s+bonus)?|фридом\\p{L}*|freedom|форте|forte|бцк|bcc|жусан|jusan|наличн\\p{L}*|қолма-қол|cash)\(wbEnd)")
    private static let impulseCooldownIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:отлож(?:и(?:те)?|ить)|пауз[ауе]|анти-?импульс|подума(?:й|ть)\\s+перед|кейінге\\s+қалдыр|кідіріс|cooldown|cool\\s*down|postpone\\s+purchase)\(wbEnd)")
    private static let impulseStripRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:хочу\\s+купить|отлож(?:и(?:те)?|ить)|поставь(?:те)?|на\\s+паузу|пауз[ауе]|анти-?импульс|покупк[аиу]|кейінге\\s+қалдыр|сатып\\s+алу|cooldown|cool\\s*down|postpone|buy|want\\s+to)\(wbEnd)")
    private static let durationStripRegex = try? NSRegularExpression(pattern: "(?i)(?:на\\s+)?\\d{1,3}\\s*(?:час(?:ов|а)?|ч\\.?|дн(?:ей|я)|день|сағ(?:ат)?|күн|hours?|hrs?|days?|h\(wbEnd))")
    private static let durationPeriodStripRegex = try? NSRegularExpression(pattern: "(?i)(?:за\\s+последни[ех]\\s+|за\\s+|на\\s+|соңғы\\s+|last\\s+|past\\s+)?\\d{1,3}\\s*(?:месяц(?:а|ев)?|мес\\.?|недел[ьиюь]|дн(?:ей|я)|день|час(?:ов|а)?|ч\\.?|год(?:а|ов)?|лет|ай|апта|күн|сағ(?:ат)?|months?|weeks?|days?|hours?|years?)")
    private static let budgetIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:лимит[ауы]?|бюджет[ау]?|limit|budget)\(wbEnd)")
    private static let budgetStripRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:поставь(?:те)?|установи(?:те)?|задай(?:те)?|лимит[ауы]?|бюджет[ау]?|в\\s+месяц|на\\s+месяц|айлық|қой|set|monthly|limit|budget)\(wbEnd)")
    private static let goalIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:цел[ьию]|накоп(?:и(?:ть)?|ление)|коп(?:илка|ить)|мақсат|жина(?:у|қ)|goal|save\\s+for|savings?\\s+goal)\(wbEnd)")
    private static let goalStripRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:создай(?:те)?|поставь(?:те)?|хочу|как|сколько|можно|накоп(?:и(?:ть)?|ление)|коп(?:илка|ить)|цел[ьию]|мақсат|жина(?:у|қ)|қалай|за\\s+месяц|в\\s+месяц|за\\s+неделю|за\\s+год|месяц(?:а|ев)?|недел[юьи]|год(?:а|ов)?|ай(?:да|ға)?|goal|save|savings|create|want\\s+to|in\\s+a\\s+month|per\\s+month|month|year)\(wbEnd)")
    private static let debtIntentRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:в\\s+долг|долг[аиу]?|одолжил[аи]?|занял[аи]?|дал[аи]?\\s+(?:в\\s+долг|\\p{Lu})|қарыз|lent|borrowed|loan|debt|owed)\(wbEnd)")
    private static let debtBorrowedRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:занял[аи]?\\s+у|взял[аи]?\\s+в\\s+долг|я\\s+должен|я\\s+должна|қарыз\\s+алдым|мен\\s+қарызбын|borrowed|i\\s+owe)\(wbEnd)")
    private static let debtStripRegex = try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:дал[аи]?|одолжил[аи]?|занял[аи]?|взял[аи]?|в\\s+долг|долг[аиу]?|мне\\s+должен|я\\s+должен|я\\s+должна|қарыз|бердім|алдым|lent|borrowed|loan|debt|owed|owe|i)\(wbEnd)")
    private static let relativeDateStripRegex = try? NSRegularExpression(pattern: "(?i)(?:(?:до|через|by|in|until)\\s+)?(?:завтра|ертең|tomorrow|неделю|месяц|next\\s+week|next\\s+month|\\d{1,2}\\s*(?:дн(?:ей|я)|день|күн|days?)|понедельник\\p{L}*|вторник\\p{L}*|сред[ауы]\\p{L}*|четверг\\p{L}*|пятниц[ауы]\\p{L}*|суббот[ауы]\\p{L}*|воскресень\\p{L}*|дүйсенбі\\p{L}*|сейсенбі\\p{L}*|сәрсенбі\\p{L}*|бейсенбі\\p{L}*|жұма\\p{L}*|сенбі\\p{L}*|жексенбі\\p{L}*|monday|tuesday|wednesday|thursday|friday|saturday|sunday)")

    private static let stopPrepositions: Set<String> = [
        "в", "во", "на", "за", "из", "по", "от", "к", "для", "с", "со", "у", "до",
        "at", "in", "on", "for", "from", "to", "via", "with"
    ]

    private static func splitMultiTransactionSegments(_ text: String) -> [String] {
        guard let regex = multiTxSplitRegex else { return [text] }
        let ns = text as NSString
        let matches = regex.matches(in: text, range: NSRange(location: 0, length: ns.length))
        guard !matches.isEmpty else { return [text] }
        var parts: [String] = []
        var cursor = 0
        for m in matches {
            if m.range.location > cursor {
                let piece = ns.substring(with: NSRange(location: cursor, length: m.range.location - cursor)).trimmingCharacters(in: .whitespacesAndNewlines)
                if !piece.isEmpty { parts.append(piece) }
            }
            cursor = m.range.location + m.range.length
        }
        if cursor < ns.length {
            let tail = ns.substring(from: cursor).trimmingCharacters(in: .whitespacesAndNewlines)
            if !tail.isEmpty { parts.append(tail) }
        }
        let valid = parts.filter { part in
            ChatMessageFacts.extractAmounts(from: part).contains { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }
        }
        return valid.count >= 2 ? valid : [text]
    }

    private static func matchMentionedAccount(_ text: String, snapshot: AiFinanceSnapshot) -> Account? {
        let lower = text.lowercased()
        let active = snapshot.accounts.filter { !$0.isArchived }
        let pool = active.isEmpty ? snapshot.accounts : active
        if let direct = pool.first(where: { $0.name.count >= 3 && lower.contains($0.name.lowercased()) }) {
            return direct
        }
        let aliases: [(String, String)] = [
            ("kaspi", "(?i)\(wbStart)(?:каспи|kaspi)\(wbEnd)"),
            ("halyk", "(?i)\(wbStart)(?:халык|халық|halyk)\(wbEnd)"),
            ("freedom", "(?i)\(wbStart)(?:фридом|freedom)\(wbEnd)"),
            ("forte", "(?i)\(wbStart)(?:форте|forte)\(wbEnd)"),
            ("bcc", "(?i)\(wbStart)(?:бцк|bcc|центркредит)\(wbEnd)"),
            ("jusan", "(?i)\(wbStart)(?:жусан|jusan)\(wbEnd)"),
            ("cash", "(?i)\(wbStart)(?:наличн\\p{L}*|кэш|қолма-қол|cash)\(wbEnd)")
        ]
        for (brand, pattern) in aliases {
            if matchesRegex(lower, try? NSRegularExpression(pattern: pattern)) {
                if let acc = pool.first(where: {
                    $0.bankName.localizedCaseInsensitiveContains(brand) ||
                    $0.name.localizedCaseInsensitiveContains(brand) ||
                    (brand == "cash" && $0.type == .cash)
                }) {
                    return acc
                }
            }
        }
        return nil
    }

    private static func extractCooldownHours(_ text: String) -> Int {
        if let d = firstGroupInt(text, try? NSRegularExpression(pattern: "(?i)(\\d{1,2})\\s*(?:дн(?:ей|я)|день|күн|days?)")), (1...30).contains(d) {
            return d * 24
        }
        if let h = firstGroupInt(text, try? NSRegularExpression(pattern: "(?i)(\\d{1,3})\\s*(?:час(?:ов|а)?|ч\\.?|сағ(?:ат)?|hours?|hrs?|h\(wbEnd))")), (1...720).contains(h) {
            return h
        }
        return 48
    }

    private static func extractRelativeDueDate(_ text: String, now: Date) -> Date? {
        let lower = text.lowercased()
        let cal = Calendar(identifier: .gregorian)
        if matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:завтра|ертең|tomorrow)\(wbEnd)")) {
            return cal.date(byAdding: .day, value: 1, to: now)
        }
        if matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:через\\s+неделю|бір\\s+аптадан|next\\s+week)\(wbEnd)")) {
            return cal.date(byAdding: .day, value: 7, to: now)
        }
        if matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:через\\s+месяц|бір\\s+айдан|next\\s+month)\(wbEnd)")) {
            return cal.date(byAdding: .month, value: 1, to: now)
        }
        if let days = firstGroupInt(lower, try? NSRegularExpression(pattern: "(?i)(?:через\\s+|in\\s+)(\\d{1,2})\\s*(?:дн(?:ей|я)|день|күн|days?)")), (1...365).contains(days) {
            return cal.date(byAdding: .day, value: days, to: now)
        }
        let weekdayMap: [(Int, String)] = [
            (2, "(?i)\(wbStart)(?:понедельник\\p{L}*|дүйсенбі\\p{L}*|monday)\(wbEnd)"),
            (3, "(?i)\(wbStart)(?:вторник\\p{L}*|сейсенбі\\p{L}*|tuesday)\(wbEnd)"),
            (4, "(?i)\(wbStart)(?:сред[ауы]\\p{L}*|сәрсенбі\\p{L}*|wednesday)\(wbEnd)"),
            (5, "(?i)\(wbStart)(?:четверг\\p{L}*|бейсенбі\\p{L}*|thursday)\(wbEnd)"),
            (6, "(?i)\(wbStart)(?:пятниц[ауы]\\p{L}*|жұма\\p{L}*|friday)\(wbEnd)"),
            (7, "(?i)\(wbStart)(?:суббот[ауы]\\p{L}*|сенбі\\p{L}*|saturday)\(wbEnd)"),
            (1, "(?i)\(wbStart)(?:воскресень\\p{L}*|жексенбі\\p{L}*|sunday)\(wbEnd)")
        ]
        let currentDow = cal.component(.weekday, from: now)
        for (targetDow, pat) in weekdayMap {
            if matchesRegex(lower, try? NSRegularExpression(pattern: pat)) {
                var diff = targetDow - currentDow
                if diff <= 0 { diff += 7 }
                return cal.date(byAdding: .day, value: diff, to: now)
            }
        }
        return nil
    }

    private static func extractDebtPersonName(_ text: String, language: AppLanguage) -> String {
        let withoutDates = replaceRegex(text, relativeDateStripRegex, with: " ")
        let cleaned = cleanSpecializedTitle(withoutDates, extraStripRegex: debtStripRegex)
        let tokens = cleaned.split(separator: " ").map(String.init).filter { $0.count >= 2 }.prefix(2)
        let joined = tokens.joined(separator: " ")
        guard !joined.isEmpty else {
            return LocalizedStrings.forLanguage(language).aiDefaultContactTitle
        }
        return joined.prefix(1).uppercased(with: language.locale) + joined.dropFirst()
    }

    private static func cleanSpecializedTitle(_ raw: String, extraStripRegex: NSRegularExpression?) -> String {
        var s = raw
        s = replaceRegex(s, amountStripRegex, with: " ")
        s = replaceRegex(s, currencyStripRegex, with: " ")
        s = replaceRegex(s, accountMentionStripRegex, with: " ")
        s = replaceRegex(s, extraStripRegex, with: " ")
        s = replaceRegex(s, commandFillerStripRegex, with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-&'.]"), with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "\\s+"), with: " ")
        let tokens = s.trimmingCharacters(in: .whitespacesAndNewlines)
            .split(separator: " ")
            .map(String.init)
            .filter { !$0.isEmpty && !stopPrepositions.contains($0.lowercased()) }
        return String(tokens.joined(separator: " ").prefix(48)).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func findTargetTransaction(
        segmentText: String,
        amounts: [Double],
        mutationType: MutationToolType,
        transactions: [Transaction]
    ) -> Transaction? {
        guard !transactions.isEmpty else { return nil }
        let sorted = transactions.sorted { $0.date > $1.date }
        let merchantQuery = cleanResidualMerchant(replaceRegex(segmentText, accountMentionStripRegex, with: " "))

        let matchesMerchant: (Transaction) -> Bool = { tx in
            let title = tx.title.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !title.isEmpty else { return false }
            if segmentText.localizedCaseInsensitiveContains(title) {
                return true
            }
            if merchantQuery.count >= 3 {
                if title.localizedCaseInsensitiveContains(merchantQuery) {
                    return true
                }
                let queryTokens = merchantQuery
                    .split(whereSeparator: { $0.isWhitespace })
                    .map(String.init)
                    .filter { $0.count >= 3 }
                if queryTokens.contains(where: { title.localizedCaseInsensitiveContains($0) }) {
                    return true
                }
            }
            return false
        }

        if mutationType == .updateTransaction && amounts.count >= 2 {
            let oldAmt = amounts[0]
            let tol = max(0.01, oldAmt * 1e-6)
            let byOldAmt = sorted.filter { abs($0.amount - oldAmt) <= tol }
            if let byMerchant = byOldAmt.first(where: matchesMerchant) {
                return byMerchant
            }
            if byOldAmt.count == 1 {
                return byOldAmt[0]
            }
            if let first = byOldAmt.first, matchesRegex(segmentText, lastTxHintRegex) {
                return first
            }
        }

        if mutationType == .updateTransaction && amounts.count == 1 {
            if let byMerchant = sorted.first(where: matchesMerchant) {
                return byMerchant
            }
        }

        if let targetAmt = amounts.first(where: { $0 > 0.0 }) {
            let tol = max(0.01, targetAmt * 1e-6)
            let byAmt = sorted.filter { abs($0.amount - targetAmt) <= tol }
            if let byMerchant = byAmt.first(where: matchesMerchant) {
                return byMerchant
            }
            if byAmt.count == 1 { return byAmt[0] }
            if let first = byAmt.first, matchesRegex(segmentText, lastTxHintRegex) {
                return first
            }
        }

        if let byMerchant = sorted.first(where: matchesMerchant) {
            return byMerchant
        }
        if matchesRegex(segmentText, lastTxHintRegex) {
            return sorted.first
        }
        return nil
    }

    private static func detectCurrency(_ userText: String, snapshot: AiFinanceSnapshot) -> String {
        let lower = userText.lowercased()
        if lower.contains("$") || matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:usd|доллар(?:ов|а)?)\(wbEnd)")) { return "USD" }
        if lower.contains("€") || matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:eur|евро)\(wbEnd)")) { return "EUR" }
        if lower.contains("₽") || matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:rub|руб(?:лей|ля)?)\(wbEnd)")) { return "RUB" }
        if lower.contains("£") || matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:gbp|фунт(?:ов|а)?)\(wbEnd)")) { return "GBP" }
        if lower.contains("₸") || matchesRegex(lower, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:kzt|тг|тенге|теңге)\(wbEnd)")) { return "KZT" }
        return snapshot.primaryCurrency
    }

    private static func detectTransactionType(_ userText: String) -> TransactionType {
        if matchesRegex(userText, transferIntentRegex) { return .transfer }
        if matchesRegex(userText, incomeIntentRegex) { return .income }
        return .expense
    }

    private static func extractMerchantName(_ userText: String) -> String {
        if let regex = locationMerchantRegex {
            let ns = userText as NSString
            if let m = regex.firstMatch(in: userText, range: NSRange(location: 0, length: ns.length)),
               m.numberOfRanges > 1,
               m.range(at: 1).location != NSNotFound {
                let candidate = cleanResidualMerchant(ns.substring(with: m.range(at: 1)))
                if !candidate.isEmpty { return candidate }
            }
        }
        return cleanResidualMerchant(userText)
    }

    private static func cleanResidualMerchant(_ raw: String) -> String {
        var s = raw
        s = replaceRegex(s, amountStripRegex, with: " ")
        s = replaceRegex(s, currencyStripRegex, with: " ")
        s = replaceRegex(s, commandFillerStripRegex, with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-&'.]"), with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "\\s+"), with: " ")
        s = s.trimmingCharacters(in: CharacterSet(charactersIn: " ,.;:-—"))
        let tokens = s.split(separator: " ").map(String.init).filter { !$0.isEmpty && !stopPrepositions.contains($0.lowercased()) }
        return String(tokens.joined(separator: " ").prefix(48)).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func matchCategory(
        userText: String,
        merchant: String,
        txType: TransactionType,
        snapshot: AiFinanceSnapshot
    ) -> FinancialCategory? {
        let categories = snapshot.categories
        guard !categories.isEmpty else { return nil }
        let typed = categories.filter { $0.type == txType }
        let pool = typed.isEmpty ? categories : typed
        let lowerText = userText.lowercased()

        if let direct = pool.first(where: { $0.name.count >= 3 && lowerText.contains($0.name.lowercased()) }) {
            return direct
        }
        let tempTx = Transaction(
            title: merchant.isEmpty ? userText : merchant,
            amount: 1.0,
            type: txType,
            categoryId: FinancialCategory.idOther,
            accountId: UUID(),
            note: userText
        )
        if let suggestion = AiMerchantCategorizer.suggestCategory(
            transaction: tempTx,
            categories: pool,
            subcategories: snapshot.subcategories,
            userHistory: snapshot.transactions,
            p2pRules: snapshot.p2pRules
        ) {
            return suggestion.suggestedCategory
        }
        return pool.first(where: { CategoryClassifier.isOtherCategory($0) }) ?? pool.first
    }

    private static func firstGroupInt(_ text: String, _ regex: NSRegularExpression?) -> Int? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              m.numberOfRanges > 1,
              m.range(at: 1).location != NSNotFound else { return nil }
        return Int(ns.substring(with: m.range(at: 1)))
    }

    private static func matchesRegex(_ text: String, _ regex: NSRegularExpression?) -> Bool {
        guard let regex, !text.isEmpty else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with template: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: template)
    }
}
