//
//  AiModels.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core AI configuration enums, local model profiles, chat persistence models,
//  grounding/fact-check types, tool ledger, and review draft models.
//

import Foundation

// MARK: - AI Engine Mode
public enum AiEngineMode: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case local = "LOCAL"
    case localEndpoint = "LOCAL_ENDPOINT"
    case cloudHydrogen = "CLOUD_HYDROGEN"

    public var id: String { rawValue }

    public static func fromRaw(_ raw: String?) -> AiEngineMode {
        let normalized = raw?.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() ?? ""
        switch normalized {
        case "LOCAL_ENDPOINT", "ENDPOINT", "LOCAL_SERVER":
            return .localEndpoint
        case "CLOUD_HYDROGEN", "CLOUD", "HYDROGEN", "GOOGLE_HYDROGEN":
            return .cloudHydrogen
        default:
            return .local
        }
    }

    public func localizedTitle(for language: AppLanguage) -> String {
        switch self {
        case .local:
            switch language {
            case .kk: return "Жергілікті ЖИ"
            case .en: return "Local AI"
            case .ru: return "Локальный ИИ"
            }
        case .localEndpoint:
            switch language {
            case .kk: return "Өз сервері"
            case .en: return "Local Server"
            case .ru: return "Свой сервер"
            }
        case .cloudHydrogen:
            switch language {
            case .kk: return "Google Hydrogen"
            case .en: return "Google Hydrogen"
            case .ru: return "Google Hydrogen"
            }
        }
    }
}

// MARK: - Cloud Google AI Models & Thinking Level
public enum CloudGoogleAiModel: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case hydrogen = "gemini-4-hydrogen"
    case neon = "gemini-4-neon"
    case helium = "gemini-4-helium"

    public var id: String { rawValue }

    public var modelId: String { rawValue }

    public var displayName: String {
        switch self {
        case .hydrogen: return "Hydrogen"
        case .neon: return "Neon"
        case .helium: return "Helium"
        }
    }

    public var fullDisplayName: String {
        switch self {
        case .hydrogen: return "Google Hydrogen"
        case .neon: return "Google Neon"
        case .helium: return "Google Helium"
        }
    }

    public var supportsThinking: Bool { true }

    public var maxOutputTokens: Int {
        switch self {
        case .hydrogen: return 2048
        case .neon: return 4096
        case .helium: return 4096
        }
    }

    public static func fromKey(_ raw: String?) -> CloudGoogleAiModel {
        let normalized = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
        if let exact = allCases.first(where: {
            $0.modelId.lowercased() == normalized ||
            $0.displayName.lowercased() == normalized ||
            $0.fullDisplayName.lowercased() == normalized
        }) {
            return exact
        }
        return .hydrogen
    }

    public static func sanitizedModelId(_ raw: String) -> String {
        let cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if cleaned.hasPrefix("gemini-") {
            return cleaned
        }
        return CloudGoogleAiModel.hydrogen.modelId
    }
}

public enum AiThinkingLevel: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case low = "low"
    case medium = "medium"
    case high = "high"
    case xhigh = "xhigh"

    public var id: String { rawValue }

    public static func fromRaw(_ raw: String?) -> AiThinkingLevel {
        let normalized = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
        return allCases.first(where: { $0.rawValue == normalized }) ?? .medium
    }

    public func localizedTitle(for language: AppLanguage) -> String {
        switch self {
        case .low:
            switch language {
            case .kk: return "Төмен"
            case .en: return "Low"
            case .ru: return "Низкий"
            }
        case .medium:
            switch language {
            case .kk: return "Орташа"
            case .en: return "Medium"
            case .ru: return "Средний"
            }
        case .high:
            switch language {
            case .kk: return "Жоғары"
            case .en: return "High"
            case .ru: return "Высокий"
            }
        case .xhigh:
            switch language {
            case .kk: return "Максимум"
            case .en: return "Max (XHigh)"
            case .ru: return "Максимум"
            }
        }
    }
}

// MARK: - Local AI Model Profiles (On-Device Catalog & RAM Advisor)
public enum LocalAiModelFamily: String, Codable, Hashable, Sendable {
    case qwen3 = "QWEN3"
    case gemma4 = "GEMMA4"
}

public enum LocalAiModelProfile: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case qwen3_0_6b_int4 = "qwen3_0_6b_int4"
    case qwen3_1_7b_int4 = "qwen3_1_7b_int4"
    case gemma4_e2b = "gemma4_e2b"
    case gemma4_e4b = "gemma4_e4b"

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .qwen3_0_6b_int4: return "Qwen3 0.6B"
        case .qwen3_1_7b_int4: return "Qwen3 1.7B"
        case .gemma4_e2b: return "Gemma 4 E2B"
        case .gemma4_e4b: return "Gemma 4 E4B"
        }
    }

    public var fileName: String {
        switch self {
        case .qwen3_0_6b_int4: return "qwen3-0.6b-int4.gguf"
        case .qwen3_1_7b_int4: return "qwen3-1.7b-int4.gguf"
        case .gemma4_e2b: return "gemma-4-E2B-it.gguf"
        case .gemma4_e4b: return "gemma-4-E4B-it.gguf"
        }
    }

    public var family: LocalAiModelFamily {
        switch self {
        case .qwen3_0_6b_int4, .qwen3_1_7b_int4: return .qwen3
        case .gemma4_e2b, .gemma4_e4b: return .gemma4
        }
    }

    public var approxSizeBytes: Int64 {
        switch self {
        case .qwen3_0_6b_int4: return 343_490_560
        case .qwen3_1_7b_int4: return 977_184_032
        case .gemma4_e2b: return 2_481_831_936
        case .gemma4_e4b: return 3_486_040_064
        }
    }

    public var minRecommendedRamGb: Int {
        switch self {
        case .qwen3_0_6b_int4: return 4
        case .qwen3_1_7b_int4: return 6
        case .gemma4_e2b: return 8
        case .gemma4_e4b: return 12
        }
    }

    public var supportsThinking: Bool { true }

    public var supportsVision: Bool {
        switch self {
        case .qwen3_0_6b_int4, .qwen3_1_7b_int4: return false
        case .gemma4_e2b, .gemma4_e4b: return true
        }
    }

    public var supportsAudio: Bool {
        switch self {
        case .qwen3_0_6b_int4, .qwen3_1_7b_int4: return false
        case .gemma4_e2b, .gemma4_e4b: return true
        }
    }

    public var downloadUrl: String {
        switch self {
        case .qwen3_0_6b_int4:
            return "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/main/qwen3-0.6b-q4_k_m.gguf"
        case .qwen3_1_7b_int4:
            return "https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/main/qwen3-1.7b-q4_k_m.gguf"
        case .gemma4_e2b:
            return "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/gemma-4-E2B-it-Q4_K_M.gguf"
        case .gemma4_e4b:
            return "https://huggingface.co/ggml-org/gemma-4-E4B-it-GGUF/resolve/main/gemma-4-E4B-it-Q4_K_M.gguf"
        }
    }

    public static func fromId(_ id: String?) -> LocalAiModelProfile? {
        guard let id else { return nil }
        let clean = id.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return allCases.first { $0.rawValue.lowercased() == clean }
    }

    public static func fromFileName(_ name: String) -> LocalAiModelProfile? {
        let base = (name as NSString).lastPathComponent.lowercased()
        if let exact = allCases.first(where: { $0.fileName.lowercased() == base }) {
            return exact
        }
        if base.contains("gemma-4-e4b") || base.contains("gemma4-e4b") || base.contains("gemma4_e4b") {
            return .gemma4_e4b
        }
        if base.contains("gemma-4-e2b") || base.contains("gemma4-e2b") || base.contains("gemma4_e2b") {
            return .gemma4_e2b
        }
        if base.contains("qwen3-1.7b") || base.contains("qwen3_1_7b") || base.contains("qwen3-1_7b") {
            return .qwen3_1_7b_int4
        }
        if base.contains("qwen3-0.6b") || base.contains("qwen3_0_6b") || base.contains("qwen3-0_6b") {
            return .qwen3_0_6b_int4
        }
        return nil
    }
}

// MARK: - Chat Roles, Attachments & Grounding Facts
public enum ChatMessageRole: String, Codable, Hashable, Sendable {
    case user = "user"
    case assistant = "assistant"
    case system = "system"
}

public enum ChatAttachmentKind: String, Codable, Hashable, Sendable {
    case image = "image"
    case pdf = "pdf"
    case audio = "audio"
}

public struct ChatAttachmentDraft: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var kind: ChatAttachmentKind
    public var fileName: String
    public var mimeType: String
    public var data: Data

    public init(
        id: UUID = UUID(),
        kind: ChatAttachmentKind,
        fileName: String,
        mimeType: String,
        data: Data
    ) {
        self.id = id
        self.kind = kind
        self.fileName = fileName
        self.mimeType = mimeType
        self.data = data
    }
}

public enum MutationToolType: String, CaseIterable, Codable, Hashable, Sendable {
    case addTransaction = "add_transaction"
    case updateTransaction = "update_transaction"
    case deleteTransaction = "delete_transaction"
    case addDebt = "add_debt"
    case setBudget = "set_budget"
    case addGoal = "add_goal"
    case addImpulseCooldown = "add_impulse_cooldown"
}

public enum FactViolation: String, CaseIterable, Codable, Hashable, Sendable {
    case claimedActionWithoutExecution = "CLAIMED_ACTION_WITHOUT_EXECUTION"
    case unverifiedToolCall = "UNVERIFIED_TOOL_CALL"
    case ungroundedTransactionClaim = "UNGROUNDED_TRANSACTION_CLAIM"
    case ungroundedAnalyticalNumber = "UNGROUNDED_ANALYTICAL_NUMBER"
    case ungroundedBankName = "UNGROUNDED_BANK_NAME"
}

public struct FactCheckResult: Codable, Hashable, Sendable {
    public var passed: Bool
    public var violations: [FactViolation]
    public var warnings: [String]

    public init(
        passed: Bool = true,
        violations: [FactViolation] = [],
        warnings: [String] = []
    ) {
        self.passed = passed
        self.violations = violations
        self.warnings = warnings
    }

    public static let ok = FactCheckResult(passed: true, violations: [], warnings: [])
}

public struct GroundedSourceChip: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var label: String
    public var amountText: String?
    public var filterQuery: String?

    public init(
        id: UUID = UUID(),
        label: String,
        amountText: String? = nil,
        filterQuery: String? = nil
    ) {
        self.id = id
        self.label = label
        self.amountText = amountText
        self.filterQuery = filterQuery
    }
}

public struct AnalyticalGroundingResult: Codable, Hashable, Sendable {
    public var passed: Bool
    public var violations: [FactViolation]
    public var sourceChips: [GroundedSourceChip]
    public var ungroundedNumbers: [Double]
    public var ungroundedBanks: [String]

    public init(
        passed: Bool = true,
        violations: [FactViolation] = [],
        sourceChips: [GroundedSourceChip] = [],
        ungroundedNumbers: [Double] = [],
        ungroundedBanks: [String] = []
    ) {
        self.passed = passed
        self.violations = violations
        self.sourceChips = sourceChips
        self.ungroundedNumbers = ungroundedNumbers
        self.ungroundedBanks = ungroundedBanks
    }
}

// MARK: - Tool Ledger (Read-Only Grounding Audit)
public struct ToolLedgerEntry: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var toolName: String
    public var argumentsJson: String
    public var resultJson: String
    public var extractedAmounts: [Double]
    public var extractedAccountNames: [String]
    public var extractedBanks: [String]
    public var groundingChips: [GroundedSourceChip]
    public var timestamp: Date

    public init(
        id: UUID = UUID(),
        toolName: String,
        argumentsJson: String = "{}",
        resultJson: String = "{}",
        extractedAmounts: [Double] = [],
        extractedAccountNames: [String] = [],
        extractedBanks: [String] = [],
        groundingChips: [GroundedSourceChip] = [],
        timestamp: Date = Date()
    ) {
        self.id = id
        self.toolName = toolName
        self.argumentsJson = argumentsJson
        self.resultJson = resultJson
        self.extractedAmounts = extractedAmounts
        self.extractedAccountNames = extractedAccountNames
        self.extractedBanks = extractedBanks
        self.groundingChips = groundingChips
        self.timestamp = timestamp
    }
}

public final class TurnToolLedger: @unchecked Sendable {
    private let lock = NSLock()
    private var _entries: [ToolLedgerEntry] = []
    private var _calledToolNames: [String] = []
    private var _verifiedNumbers: [Double] = []
    private var _verifiedAccountNames: [String] = []
    private var _verifiedBanks: [String] = []
    private var _sources: [GroundedSourceChip] = []

    public init() {}

    public var entries: [ToolLedgerEntry] {
        lock.lock()
        defer { lock.unlock() }
        return _entries
    }

    public var calledToolNames: [String] {
        lock.lock()
        defer { lock.unlock() }
        return _calledToolNames
    }

    public var verifiedNumbers: [Double] {
        lock.lock()
        defer { lock.unlock() }
        return _verifiedNumbers
    }

    public var verifiedAccountNames: [String] {
        lock.lock()
        defer { lock.unlock() }
        return _verifiedAccountNames
    }

    public var verifiedBanks: [String] {
        lock.lock()
        defer { lock.unlock() }
        return _verifiedBanks
    }

    public var sources: [GroundedSourceChip] {
        lock.lock()
        defer { lock.unlock() }
        return _sources
    }

    public func recordToolCall(_ name: String) {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        lock.lock()
        _calledToolNames.append(clean)
        lock.unlock()
    }

    public func recordEntry(_ entry: ToolLedgerEntry) {
        lock.lock()
        _entries.append(entry)
        _calledToolNames.append(entry.toolName)
        for num in entry.extractedAmounts where num.isFinite && num > 0.0 {
            _verifiedNumbers.append(num)
        }
        for acc in entry.extractedAccountNames where !acc.isEmpty {
            _verifiedAccountNames.append(acc)
        }
        for bank in entry.extractedBanks where !bank.isEmpty {
            _verifiedBanks.append(bank)
        }
        for chip in entry.groundingChips {
            appendSourceLocked(chip)
        }
        lock.unlock()
    }

    public func recordNumber(_ value: Double) {
        guard value.isFinite, value > 0.0 else { return }
        lock.lock()
        _verifiedNumbers.append(value)
        lock.unlock()
    }

    public func recordAccountName(_ name: String) {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        lock.lock()
        _verifiedAccountNames.append(clean)
        lock.unlock()
    }

    public func recordBank(_ bank: String) {
        let clean = bank.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        lock.lock()
        _verifiedBanks.append(clean)
        lock.unlock()
    }

    public func recordSource(label: String, amountKzt: Double? = nil, filterQuery: String? = nil) {
        let cleanLabel = label.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanLabel.isEmpty else { return }
        let amountText: String? = {
            guard let amountKzt, amountKzt.isFinite, amountKzt > 0.0 else { return nil }
            return "\(MoneyMath.formatMoney(amountKzt)) ₸"
        }()
        let chip = GroundedSourceChip(label: cleanLabel, amountText: amountText, filterQuery: filterQuery)
        lock.lock()
        appendSourceLocked(chip)
        lock.unlock()
    }

    private func appendSourceLocked(_ chip: GroundedSourceChip) {
        let exists = _sources.contains {
            $0.label.caseInsensitiveCompare(chip.label) == .orderedSame &&
            $0.amountText == chip.amountText
        }
        if !exists {
            _sources.append(chip)
        }
    }
}

// MARK: - Review Draft & Receipt Structurer Models
public struct AddReviewDraft: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var toolType: MutationToolType
    public var title: String
    public var amount: Double
    public var currency: String
    public var transactionType: TransactionType
    public var categoryId: UUID?
    public var categoryName: String?
    public var accountId: UUID?
    public var accountName: String?
    public var date: Date
    public var note: String
    public var targetTransactionId: UUID?
    public var debtType: DebtType?
    public var counterparty: String?
    public var monthKey: String?
    public var cooldownHours: Int
    public var factCheck: FactCheckResult
    public var isConfirmed: Bool
    public var isDismissed: Bool

    public init(
        id: UUID = UUID(),
        toolType: MutationToolType = .addTransaction,
        title: String,
        amount: Double,
        currency: String = "KZT",
        transactionType: TransactionType = .expense,
        categoryId: UUID? = nil,
        categoryName: String? = nil,
        accountId: UUID? = nil,
        accountName: String? = nil,
        date: Date = Date(),
        note: String = "",
        targetTransactionId: UUID? = nil,
        debtType: DebtType? = nil,
        counterparty: String? = nil,
        monthKey: String? = nil,
        cooldownHours: Int = 48,
        factCheck: FactCheckResult = .ok,
        isConfirmed: Bool = false,
        isDismissed: Bool = false
    ) {
        self.id = id
        self.toolType = toolType
        self.title = title
        self.amount = amount
        self.currency = currency
        self.transactionType = transactionType
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.accountId = accountId
        self.accountName = accountName
        self.date = date
        self.note = note
        self.targetTransactionId = targetTransactionId
        self.debtType = debtType
        self.counterparty = counterparty
        self.monthKey = monthKey
        self.cooldownHours = cooldownHours
        self.factCheck = factCheck
        self.isConfirmed = isConfirmed
        self.isDismissed = isDismissed
    }
}

public struct ReceiptLineItemDraft: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var name: String
    public var price: Double
    public var quantity: Double

    public init(
        id: UUID = UUID(),
        name: String,
        price: Double,
        quantity: Double = 1.0
    ) {
        self.id = id
        self.name = name
        self.price = price
        self.quantity = quantity
    }
}

public struct StructuredReceiptDraft: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var merchant: String
    public var total: Double
    public var currency: String
    public var transactionType: TransactionType
    public var bank: String?
    public var date: Date
    public var items: [ReceiptLineItemDraft]
    public var rawText: String

    public init(
        id: UUID = UUID(),
        merchant: String,
        total: Double,
        currency: String = "KZT",
        transactionType: TransactionType = .expense,
        bank: String? = nil,
        date: Date = Date(),
        items: [ReceiptLineItemDraft] = [],
        rawText: String = ""
    ) {
        self.id = id
        self.merchant = merchant
        self.total = total
        self.currency = currency
        self.transactionType = transactionType
        self.bank = bank
        self.date = date
        self.items = items
        self.rawText = rawText
    }
}

// MARK: - Persisted Chat Message
public struct PersistedChatMessage: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var role: ChatMessageRole
    public var text: String
    public var timestamp: Date
    public var engineMode: AiEngineMode
    public var modelDisplayName: String?
    public var mascotMood: AiMascotMood
    public var sourceChips: [GroundedSourceChip]
    public var reviewDrafts: [AddReviewDraft]
    public var factCheck: FactCheckResult?
    public var attachmentSummary: String?
    public var isError: Bool

    public init(
        id: UUID = UUID(),
        role: ChatMessageRole,
        text: String,
        timestamp: Date = Date(),
        engineMode: AiEngineMode = .local,
        modelDisplayName: String? = nil,
        mascotMood: AiMascotMood = .calm,
        sourceChips: [GroundedSourceChip] = [],
        reviewDrafts: [AddReviewDraft] = [],
        factCheck: FactCheckResult? = nil,
        attachmentSummary: String? = nil,
        isError: Bool = false
    ) {
        self.id = id
        self.role = role
        self.text = text
        self.timestamp = timestamp
        self.engineMode = engineMode
        self.modelDisplayName = modelDisplayName
        self.mascotMood = mascotMood
        self.sourceChips = sourceChips
        self.reviewDrafts = reviewDrafts
        self.factCheck = factCheck
        self.attachmentSummary = attachmentSummary
        self.isError = isError
    }

    enum CodingKeys: String, CodingKey {
        case id, role, text, timestamp, engineMode, modelDisplayName, mascotMood
        case sourceChips, reviewDrafts, factCheck, attachmentSummary, isError
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.role = try container.decodeIfPresent(ChatMessageRole.self, forKey: .role) ?? .assistant
        self.text = try container.decodeIfPresent(String.self, forKey: .text) ?? ""
        self.timestamp = try container.decodeIfPresent(Date.self, forKey: .timestamp) ?? Date()
        self.engineMode = try container.decodeIfPresent(AiEngineMode.self, forKey: .engineMode) ?? .local
        self.modelDisplayName = try container.decodeIfPresent(String.self, forKey: .modelDisplayName)
        self.mascotMood = try container.decodeIfPresent(AiMascotMood.self, forKey: .mascotMood) ?? .calm
        self.sourceChips = try container.decodeIfPresent([GroundedSourceChip].self, forKey: .sourceChips) ?? []
        self.reviewDrafts = try container.decodeIfPresent([AddReviewDraft].self, forKey: .reviewDrafts) ?? []
        self.factCheck = try container.decodeIfPresent(FactCheckResult.self, forKey: .factCheck)
        self.attachmentSummary = try container.decodeIfPresent(String.self, forKey: .attachmentSummary)
        self.isError = try container.decodeIfPresent(Bool.self, forKey: .isError) ?? false
    }
}

// MARK: - AppLanguage Convenience Wrappers for Mascot Persona
public extension AiMascotPersona {
    func displayName(for language: AppLanguage) -> String {
        displayName(languageCode: language.code)
    }

    func tagline(for language: AppLanguage) -> String {
        tagline(languageCode: language.code)
    }

    func greetingHeadline(for language: AppLanguage, userName: String = "") -> String {
        greetingHeadline(languageCode: language.code, userName: userName)
    }

    func greetingSubtitle(for language: AppLanguage) -> String {
        greetingSubtitle(languageCode: language.code)
    }

    func systemStyleInstruction(for language: AppLanguage) -> String {
        systemStyleInstruction(languageCode: language.code)
    }

    func widgetTip(for language: AppLanguage, isOverBudget: Bool, isWarningPace: Bool) -> String {
        widgetTip(languageCode: language.code, isOverBudget: isOverBudget, isWarningPace: isWarningPace)
    }
}
