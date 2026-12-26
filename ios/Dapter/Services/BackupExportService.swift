//
//  BackupExportService.swift
//  Dapter (iOS - Liquid Glass)
//
//  Versioned JSON database backup & restore (v1->v2 migration + Android BackupManager.kt parity),
//  AES-256-GCM encryption (PBKDF2-HMAC-SHA256 65,536 iterations), 5-copy auto-backup rotation,
//  and CSV exporter with Excel UTF-8 BOM support.
//

import Foundation
import CryptoKit
import CommonCrypto
import Compression

// MARK: - Backup Envelope (v2)
public struct DapterBackupEnvelope: Codable, Sendable {
    public var version: Int
    public var exportDate: Date
    public var appVersion: String
    public var accounts: [Account]
    public var transactions: [Transaction]
    public var categories: [FinancialCategory]
    public var goals: [FinancialGoal]
    public var budgets: [CategoryBudget]
    public var leaks: [SubscriptionLeak]
    public var userProfile: UserProfile

    // v2 Collections
    public var subcategories: [Subcategory]
    public var debts: [Debt]
    public var recurringRules: [RecurringRule]
    public var impulseCooldowns: [ImpulseCooldown]
    public var p2pRules: [P2PRule]
    public var customParserRules: [CustomParserRule]
    public var deletedTransactionHashes: [String]
    public var chatMessages: [PersistedChatMessage]

    public init(
        version: Int = 2,
        exportDate: Date = Date(),
        appVersion: String = "2.0.1 (Liquid Glass)",
        accounts: [Account],
        transactions: [Transaction],
        categories: [FinancialCategory],
        goals: [FinancialGoal],
        budgets: [CategoryBudget],
        leaks: [SubscriptionLeak],
        userProfile: UserProfile,
        subcategories: [Subcategory] = [],
        debts: [Debt] = [],
        recurringRules: [RecurringRule] = [],
        impulseCooldowns: [ImpulseCooldown] = [],
        p2pRules: [P2PRule] = [],
        customParserRules: [CustomParserRule] = [],
        deletedTransactionHashes: [String] = [],
        chatMessages: [PersistedChatMessage] = []
    ) {
        self.version = version
        self.exportDate = exportDate
        self.appVersion = appVersion
        self.accounts = accounts
        self.transactions = transactions
        self.categories = categories
        self.goals = goals
        self.budgets = budgets
        self.leaks = leaks
        self.userProfile = userProfile
        self.subcategories = subcategories
        self.debts = debts
        self.recurringRules = recurringRules
        self.impulseCooldowns = impulseCooldowns
        self.p2pRules = p2pRules
        self.customParserRules = customParserRules
        self.deletedTransactionHashes = deletedTransactionHashes
        self.chatMessages = chatMessages
    }

    enum CodingKeys: String, CodingKey {
        case version, exportDate, appVersion, accounts, transactions, categories
        case goals, budgets, leaks, userProfile
        case subcategories, debts, recurringRules, impulseCooldowns
        case p2pRules, customParserRules, deletedTransactionHashes, chatMessages
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.version = try container.decodeIfPresent(Int.self, forKey: .version) ?? 1
        self.exportDate = try container.decodeIfPresent(Date.self, forKey: .exportDate) ?? Date()
        self.appVersion = try container.decodeIfPresent(String.self, forKey: .appVersion) ?? "1.0.0"
        self.accounts = try container.decodeIfPresent([Account].self, forKey: .accounts) ?? []
        self.transactions = try container.decodeIfPresent([Transaction].self, forKey: .transactions) ?? []
        self.categories = try container.decodeIfPresent([FinancialCategory].self, forKey: .categories) ?? []
        self.goals = try container.decodeIfPresent([FinancialGoal].self, forKey: .goals) ?? []
        self.budgets = try container.decodeIfPresent([CategoryBudget].self, forKey: .budgets) ?? []
        self.leaks = try container.decodeIfPresent([SubscriptionLeak].self, forKey: .leaks) ?? []
        self.userProfile = try container.decodeIfPresent(UserProfile.self, forKey: .userProfile) ?? UserProfile()

        self.subcategories = try container.decodeIfPresent([Subcategory].self, forKey: .subcategories) ?? []
        self.debts = try container.decodeIfPresent([Debt].self, forKey: .debts) ?? []
        self.recurringRules = try container.decodeIfPresent([RecurringRule].self, forKey: .recurringRules) ?? []
        self.impulseCooldowns = try container.decodeIfPresent([ImpulseCooldown].self, forKey: .impulseCooldowns) ?? []
        self.p2pRules = try container.decodeIfPresent([P2PRule].self, forKey: .p2pRules) ?? []
        self.customParserRules = try container.decodeIfPresent([CustomParserRule].self, forKey: .customParserRules) ?? []
        self.deletedTransactionHashes = try container.decodeIfPresent([String].self, forKey: .deletedTransactionHashes) ?? []
        self.chatMessages = try container.decodeIfPresent([PersistedChatMessage].self, forKey: .chatMessages) ?? []
    }
}

// MARK: - Encrypted Envelope
public struct EncryptedBackupPayload: Codable, Sendable {
    public let version: Int
    public let encrypted: Bool
    public let compression: String?
    public let salt: String
    public let iv: String
    public let ciphertext: String

    public init(
        version: Int = 2,
        encrypted: Bool = true,
        compression: String? = nil,
        salt: String,
        iv: String,
        ciphertext: String
    ) {
        self.version = version
        self.encrypted = encrypted
        self.compression = compression
        self.salt = salt
        self.iv = iv
        self.ciphertext = ciphertext
    }
}

// MARK: - Backup Parse Result
public struct BackupParseResult: Sendable {
    public let envelope: DapterBackupEnvelope
    public let photoRestored: Bool
    public let wasMigratedFromV1: Bool

    public init(
        envelope: DapterBackupEnvelope,
        photoRestored: Bool,
        wasMigratedFromV1: Bool = false
    ) {
        self.envelope = envelope
        self.photoRestored = photoRestored
        self.wasMigratedFromV1 = wasMigratedFromV1
    }
}

// MARK: - Restore Summary
public struct BackupRestoreSummary: Sendable {
    public let accountsCount: Int
    public let transactionsCount: Int
    public let categoriesCount: Int
    public let goalsCount: Int
    public let budgetsCount: Int
    public let leaksCount: Int
    public let userName: String
    public let subcategoriesCount: Int
    public let debtsCount: Int
    public let recurringRulesCount: Int
    public let impulseCooldownsCount: Int
    public let p2pRulesCount: Int
    public let customParserRulesCount: Int
    public let photoRestored: Bool

    public init(
        accountsCount: Int,
        transactionsCount: Int,
        categoriesCount: Int,
        goalsCount: Int,
        budgetsCount: Int,
        leaksCount: Int,
        userName: String,
        subcategoriesCount: Int = 0,
        debtsCount: Int = 0,
        recurringRulesCount: Int = 0,
        impulseCooldownsCount: Int = 0,
        p2pRulesCount: Int = 0,
        customParserRulesCount: Int = 0,
        photoRestored: Bool = false
    ) {
        self.accountsCount = accountsCount
        self.transactionsCount = transactionsCount
        self.categoriesCount = categoriesCount
        self.goalsCount = goalsCount
        self.budgetsCount = budgetsCount
        self.leaksCount = leaksCount
        self.userName = userName
        self.subcategoriesCount = subcategoriesCount
        self.debtsCount = debtsCount
        self.recurringRulesCount = recurringRulesCount
        self.impulseCooldownsCount = impulseCooldownsCount
        self.p2pRulesCount = p2pRulesCount
        self.customParserRulesCount = customParserRulesCount
        self.photoRestored = photoRestored
    }
}

// MARK: - Backup Errors
public enum BackupExportError: Error, LocalizedError, Sendable {
    case passwordRequired
    case invalidPasswordOrCorruptedData
    case invalidBackupFormat
    case keyDerivationFailed
    case encryptionFailed

    public var errorDescription: String? {
        switch self {
        case .passwordRequired:
            return "Backup is encrypted and requires a password."
        case .invalidPasswordOrCorruptedData:
            return "Incorrect password or corrupted backup payload."
        case .invalidBackupFormat:
            return "Invalid Dapter backup file format."
        case .keyDerivationFailed:
            return "Failed to derive AES-256 encryption key."
        case .encryptionFailed:
            return "Failed to encrypt backup payload."
        }
    }
}

// MARK: - Backup and Export Service
public final class BackupExportService: Sendable {
    public static let shared = BackupExportService()

    public static let pbkdf2Iterations: UInt32 = 65_536
    public static let keyLengthBytes: Int = 32
    public static let saltLengthBytes: Int = 16
    public static let ivLengthBytes: Int = 12
    public static let gcmTagLengthBytes: Int = 16
    public static let maxAutoBackupCopies: Int = 5

    public init() {}

    // MARK: - Envelope Creation

    public func createBackupEnvelope(
        accounts: [Account],
        transactions: [Transaction],
        categories: [FinancialCategory],
        goals: [FinancialGoal],
        budgets: [CategoryBudget],
        leaks: [SubscriptionLeak],
        userProfile: UserProfile,
        subcategories: [Subcategory] = [],
        debts: [Debt] = [],
        recurringRules: [RecurringRule] = [],
        impulseCooldowns: [ImpulseCooldown] = [],
        p2pRules: [P2PRule] = [],
        customParserRules: [CustomParserRule] = [],
        deletedTransactionHashes: [String] = [],
        chatMessages: [PersistedChatMessage] = []
    ) -> DapterBackupEnvelope {
        DapterBackupEnvelope(
            version: 2,
            accounts: accounts,
            transactions: transactions,
            categories: categories,
            goals: goals,
            budgets: budgets,
            leaks: leaks,
            userProfile: userProfile,
            subcategories: subcategories,
            debts: debts,
            recurringRules: recurringRules,
            impulseCooldowns: impulseCooldowns,
            p2pRules: p2pRules,
            customParserRules: customParserRules,
            deletedTransactionHashes: deletedTransactionHashes,
            chatMessages: chatMessages
        )
    }

    public func exportJsonData(envelope: DapterBackupEnvelope) throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        encoder.dateEncodingStrategy = .iso8601
        return try encoder.encode(envelope)
    }

    public func exportJsonString(envelope: DapterBackupEnvelope) throws -> String {
        let data = try exportJsonData(envelope: envelope)
        return String(data: data, encoding: .utf8) ?? "{}"
    }

    // MARK: - AES-256-GCM Encryption & Decryption (Android BackupManager.kt Interop)

    public func deriveKeyPBKDF2(password: String, salt: Data) throws -> SymmetricKey {
        guard !password.isEmpty else { throw BackupExportError.passwordRequired }
        guard !salt.isEmpty else { throw BackupExportError.invalidBackupFormat }
        let passwordLength = password.utf8.count
        var derived = Data(count: Self.keyLengthBytes)
        let status = derived.withUnsafeMutableBytes { derivedBytes -> Int32 in
            guard let derivedBase = derivedBytes.bindMemory(to: UInt8.self).baseAddress else {
                return Int32(kCCMemoryFailure)
            }
            return salt.withUnsafeBytes { saltBytes -> Int32 in
                guard let saltBase = saltBytes.bindMemory(to: UInt8.self).baseAddress else {
                    return Int32(kCCParamError)
                }
                return password.withCString { passPtr in
                    CCKeyDerivationPBKDF(
                        CCPBKDFAlgorithm(kCCPBKDF2),
                        passPtr,
                        passwordLength,
                        saltBase,
                        salt.count,
                        CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
                        Self.pbkdf2Iterations,
                        derivedBase,
                        Self.keyLengthBytes
                    )
                }
            }
        }
        guard status == kCCSuccess else {
            throw BackupExportError.keyDerivationFailed
        }
        return SymmetricKey(data: derived)
    }

    /// Encrypts plaintext using PBKDF2-HMAC-SHA256 + AES-256-GCM, returning `ciphertext || 16B tag`.
    public func encryptAesGcm(plaintext: Data, password: String, salt: Data, iv: Data) throws -> Data {
        let key = try deriveKeyPBKDF2(password: password, salt: salt)
        let nonce = try AES.GCM.Nonce(data: iv)
        let sealedBox = try AES.GCM.seal(plaintext, using: key, nonce: nonce)
        var combined = Data(capacity: sealedBox.ciphertext.count + sealedBox.tag.count)
        combined.append(sealedBox.ciphertext)
        combined.append(sealedBox.tag)
        return combined
    }

    /// Decrypts `ciphertext || 16B tag` using PBKDF2-HMAC-SHA256 + AES-256-GCM.
    public func decryptAesGcm(combinedCiphertextAndTag: Data, password: String, salt: Data, iv: Data) throws -> Data {
        guard combinedCiphertextAndTag.count >= Self.gcmTagLengthBytes else {
            throw BackupExportError.invalidPasswordOrCorruptedData
        }
        let key = try deriveKeyPBKDF2(password: password, salt: salt)
        let ciphertext = combinedCiphertextAndTag.dropLast(Self.gcmTagLengthBytes)
        let tag = combinedCiphertextAndTag.suffix(Self.gcmTagLengthBytes)
        let nonce = try AES.GCM.Nonce(data: iv)
        let sealedBox = try AES.GCM.SealedBox(nonce: nonce, ciphertext: ciphertext, tag: tag)
        do {
            return try AES.GCM.open(sealedBox, using: key)
        } catch {
            throw BackupExportError.invalidPasswordOrCorruptedData
        }
    }

    public func createEncryptedPayloadData(rawJsonData: Data, password: String) throws -> Data {
        guard !password.isEmpty else { throw BackupExportError.passwordRequired }
        let salt = SecurityService.generateRandomBytes(count: Self.saltLengthBytes)
        let iv = SecurityService.generateRandomBytes(count: Self.ivLengthBytes)
        let combinedCiphertext = try encryptAesGcm(plaintext: rawJsonData, password: password, salt: salt, iv: iv)

        let payload = EncryptedBackupPayload(
            version: 2,
            encrypted: true,
            salt: salt.base64EncodedString(),
            iv: iv.base64EncodedString(),
            ciphertext: combinedCiphertext.base64EncodedString()
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(payload)
    }

    public func exportEncryptedBackupData(envelope: DapterBackupEnvelope, password: String) throws -> Data {
        let jsonData = try exportJsonData(envelope: envelope)
        return try createEncryptedPayloadData(rawJsonData: jsonData, password: password)
    }

    public func decryptPayloadData(_ encryptedData: Data, password: String) throws -> Data {
        guard !password.isEmpty else { throw BackupExportError.passwordRequired }
        let payload = try JSONDecoder().decode(EncryptedBackupPayload.self, from: encryptedData)
        guard payload.encrypted,
              let salt = Data(base64Encoded: payload.salt, options: .ignoreUnknownCharacters),
              let iv = Data(base64Encoded: payload.iv, options: .ignoreUnknownCharacters),
              let ciphertextAndTag = Data(base64Encoded: payload.ciphertext, options: .ignoreUnknownCharacters) else {
            throw BackupExportError.invalidBackupFormat
        }
        let decryptedBytes = try decryptAesGcm(
            combinedCiphertextAndTag: ciphertextAndTag,
            password: password,
            salt: salt,
            iv: iv
        )
        let wantsGzip = payload.compression?.trimmingCharacters(in: .whitespacesAndNewlines)
            .caseInsensitiveCompare("gzip") == .orderedSame
        if wantsGzip || Self.isGzipBytes(decryptedBytes) {
            return try decompressGzip(decryptedBytes)
        }
        return decryptedBytes
    }

    public static func isGzipBytes(_ data: Data) -> Bool {
        guard data.count >= 2 else { return false }
        let idx0 = data.startIndex
        let idx1 = data.index(after: idx0)
        return data[idx0] == 0x1F && data[idx1] == 0x8B
    }

    /// Decompresses RFC 1952 gzip bytes by stripping the gzip header/trailer and streaming raw deflate via `Compression`.
    public func decompressGzip(_ data: Data) throws -> Data {
        let data = Data(data)
        guard data.count >= 18 else {
            throw BackupExportError.invalidBackupFormat
        }
        let base = data.startIndex
        guard data[base] == 0x1F,
              data[base + 1] == 0x8B,
              data[base + 2] == 0x08 else {
            throw BackupExportError.invalidBackupFormat
        }

        let flags = data[base + 3]
        var offset = 10

        // FEXTRA (bit 2)
        if (flags & 0x04) != 0 {
            guard offset + 2 <= data.count else { throw BackupExportError.invalidBackupFormat }
            let xlen = Int(data[base + offset]) | (Int(data[base + offset + 1]) << 8)
            offset += 2 + xlen
        }
        // FNAME (bit 3)
        if (flags & 0x08) != 0 {
            while offset < data.count && data[base + offset] != 0 {
                offset += 1
            }
            offset += 1
        }
        // FCOMMENT (bit 4)
        if (flags & 0x10) != 0 {
            while offset < data.count && data[base + offset] != 0 {
                offset += 1
            }
            offset += 1
        }
        // FHCRC (bit 1)
        if (flags & 0x02) != 0 {
            offset += 2
        }

        guard offset <= data.count - 8 else {
            throw BackupExportError.invalidBackupFormat
        }

        let deflateData = data.subdata(in: offset..<(data.count - 8))
        if deflateData.isEmpty {
            return Data()
        }

        return try deflateData.withUnsafeBytes { rawBuffer -> Data in
            guard let srcBase = rawBuffer.bindMemory(to: UInt8.self).baseAddress else {
                return Data()
            }

            let dummyDst = UnsafeMutablePointer<UInt8>.allocate(capacity: 1)
            let dummySrc = UnsafeMutablePointer<UInt8>.allocate(capacity: 1)
            defer {
                dummyDst.deallocate()
                dummySrc.deallocate()
            }

            var stream = compression_stream(
                dst_ptr: dummyDst,
                dst_size: 0,
                src_ptr: dummySrc,
                src_size: 0,
                state: nil
            )
            let initStatus = compression_stream_init(&stream, COMPRESSION_STREAM_DECODE, COMPRESSION_ZLIB)
            guard initStatus != COMPRESSION_STATUS_ERROR else {
                throw BackupExportError.invalidPasswordOrCorruptedData
            }
            defer { compression_stream_destroy(&stream) }

            stream.src_ptr = srcBase
            stream.src_size = deflateData.count

            let chunkSize = 65_536
            var chunkBuffer = [UInt8](repeating: 0, count: chunkSize)
            var output = Data()

            while true {
                let prevSrcSize = stream.src_size
                let status: compression_status = chunkBuffer.withUnsafeMutableBufferPointer { dstBuf in
                    stream.dst_ptr = dstBuf.baseAddress!
                    stream.dst_size = chunkSize
                    return compression_stream_process(&stream, Int32(COMPRESSION_STREAM_FINALIZE.rawValue))
                }

                let produced = chunkSize - stream.dst_size
                if produced > 0 {
                    output.append(chunkBuffer, count: produced)
                }

                switch status {
                case COMPRESSION_STATUS_OK:
                    if produced == 0 && stream.src_size == prevSrcSize {
                        throw BackupExportError.invalidPasswordOrCorruptedData
                    }
                    continue
                case COMPRESSION_STATUS_END:
                    return output
                default:
                    throw BackupExportError.invalidPasswordOrCorruptedData
                }
            }
        }
    }

    // MARK: - 5-Copy Auto-Backup Rotation

    @discardableResult
    public func performAutoBackup(
        envelope: DapterBackupEnvelope,
        in directory: URL? = nil,
        password: String? = nil,
        maxCopies: Int = maxAutoBackupCopies
    ) throws -> URL {
        let targetDir: URL
        if let directory = directory {
            targetDir = directory
        } else {
            let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            targetDir = docs.appendingPathComponent("auto_backups", isDirectory: true)
        }

        try FileManager.default.createDirectory(at: targetDir, withIntermediateDirectories: true)

        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyyMMdd_HHmmss_SSS"
        let timestamp = formatter.string(from: Date())
        let fileName = "Dapter_AutoBackup_\(timestamp).json"
        let fileURL = targetDir.appendingPathComponent(fileName)

        let secret = (password?.isEmpty == false)
            ? password!
            : SecurityService.shared.getOrCreateAutoBackupSecret()
        let encryptedData = try exportEncryptedBackupData(envelope: envelope, password: secret)
        try encryptedData.write(to: fileURL, options: .atomic)

        // Rotate: keep only the newest `maxCopies` sorted descending by filename
        let files = (try? FileManager.default.contentsOfDirectory(
            at: targetDir,
            includingPropertiesForKeys: nil,
            options: [.skipsHiddenFiles]
        )) ?? []
        let backupFiles = files
            .filter { url in
                let name = url.lastPathComponent
                return name.hasPrefix("Dapter_AutoBackup_") && name.hasSuffix(".json")
            }
            .sorted { $0.lastPathComponent > $1.lastPathComponent }

        if backupFiles.count > maxCopies {
            for oldURL in backupFiles.dropFirst(maxCopies) {
                try? FileManager.default.removeItem(at: oldURL)
            }
        }

        return fileURL
    }

    // MARK: - JSON Restore (iOS v1/v2 + Encrypted + Android BackupManager.kt Import)

    public func parseBackup(data: Data) throws -> DapterBackupEnvelope {
        try parseBackupResult(data: data, password: nil, documentsDirectory: nil).envelope
    }

    public func parseBackupWithMetadata(
        data: Data,
        password: String? = nil,
        documentsDirectory: URL? = nil
    ) throws -> (envelope: DapterBackupEnvelope, photoRestored: Bool) {
        let result = try parseBackupResult(
            data: data,
            password: password,
            documentsDirectory: documentsDirectory
        )
        return (result.envelope, result.photoRestored)
    }

    public func parseBackupResult(
        data: Data,
        password: String? = nil,
        documentsDirectory: URL? = nil
    ) throws -> BackupParseResult {
        let normalizedData = Self.isGzipBytes(data) ? try decompressGzip(data) : data
        let rawJsonObj = try JSONSerialization.jsonObject(with: normalizedData)
        guard let rootDict = rawJsonObj as? [String: Any] else {
            throw BackupExportError.invalidBackupFormat
        }

        // 1. Handle encrypted wrapper
        if let isEncrypted = rootDict["encrypted"] as? Bool, isEncrypted {
            guard let password = password, !password.isEmpty else {
                throw BackupExportError.passwordRequired
            }
            let decryptedData = try decryptPayloadData(normalizedData, password: password)
            return try parseBackupResult(
                data: decryptedData,
                password: nil,
                documentsDirectory: documentsDirectory
            )
        }

        // 2. Detect Android BackupManager.kt JSON format
        if isAndroidBackupFormat(rootDict) {
            let (envelope, photoRestored) = try importAndroidBackup(rootDict, documentsDirectory: documentsDirectory)
            return BackupParseResult(envelope: envelope, photoRestored: photoRestored, wasMigratedFromV1: false)
        }

        // 3. Decode native iOS v1 or v2 envelope
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .custom { decoder in
            let container = try decoder.singleValueContainer()
            let dateStr = try container.decode(String.self)

            let fractionalFormatter = ISO8601DateFormatter()
            fractionalFormatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
            if let date = fractionalFormatter.date(from: dateStr) {
                return date
            }

            let standardFormatter = ISO8601DateFormatter()
            standardFormatter.formatOptions = [.withInternetDateTime]
            if let date = standardFormatter.date(from: dateStr) {
                return date
            }

            throw DecodingError.dataCorruptedError(
                in: container,
                debugDescription: "Invalid ISO-8601 date string: \(dateStr)"
            )
        }
        var envelope = try decoder.decode(DapterBackupEnvelope.self, from: normalizedData)

        // v1 -> v2 automatic non-destructive migration
        let wasMigratedFromV1 = envelope.version < 2
        if wasMigratedFromV1 {
            if envelope.subcategories.isEmpty {
                envelope.subcategories = FinancialCategory.defaultSubcategories
            }
            envelope.version = 2
        }

        return BackupParseResult(envelope: envelope, photoRestored: false, wasMigratedFromV1: wasMigratedFromV1)
    }

    private func isAndroidBackupFormat(_ root: [String: Any]) -> Bool {
        if root["user"] != nil && root["userProfile"] == nil {
            return true
        }
        if root["custom_parser_rules"] != nil {
            return true
        }
        let androidArrayKeys = ["accounts", "categories", "subcategories", "transactions", "goals", "budgets", "debts"]
        for key in androidArrayKeys {
            if let items = root[key] as? [[String: Any]],
               let first = items.first,
               let rawId = first["id"],
               rawId is NSNumber,
               !(rawId is Bool) {
                return true
            }
        }
        return false
    }

    private func deterministicUUID(namespace: String, androidId: Int64) -> UUID {
        let input = Data("dapter.android.\(namespace).\(androidId)".utf8)
        let digest = SHA256.hash(data: input)
        var bytes = Array(digest.prefix(16))
        // Set RFC 4122 version 4 & variant bits for canonical UUID formatting
        bytes[6] = (bytes[6] & 0x0F) | 0x40
        bytes[8] = (bytes[8] & 0x3F) | 0x80
        let uuidTuple: uuid_t = (
            bytes[0], bytes[1], bytes[2], bytes[3],
            bytes[4], bytes[5], bytes[6], bytes[7],
            bytes[8], bytes[9], bytes[10], bytes[11],
            bytes[12], bytes[13], bytes[14], bytes[15]
        )
        return UUID(uuid: uuidTuple)
    }

    private func importAndroidBackup(
        _ root: [String: Any],
        documentsDirectory: URL?
    ) throws -> (envelope: DapterBackupEnvelope, photoRestored: Bool) {
        var accountMap: [Int64: UUID] = [:]
        var categoryMap: [Int64: UUID] = [:]
        var subcategoryMap: [Int64: UUID] = [:]

        // 1. User Profile + optional Base64 Avatar
        var profile = UserProfile()
        var photoRestored = false
        if let userObj = root["user"] as? [String: Any] {
            if let name = userObj["name"] as? String, !name.isEmpty {
                profile.name = name
            }
            if let avatarPreset = userObj["avatarPreset"] as? String, !avatarPreset.isEmpty {
                profile.avatarPreset = avatarPreset
            }
            if let themeStr = userObj["themeMode"] as? String {
                profile.themeMode = ThemeMode(androidValue: themeStr)
            }
            if let photoBase64 = userObj["photoBase64"] as? String,
               !photoBase64.isEmpty,
               let imageData = Data(base64Encoded: photoBase64, options: .ignoreUnknownCharacters) {
                let targetDir = documentsDirectory
                    ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
                let avatarURL = targetDir.appendingPathComponent("user_avatar.jpg")
                do {
                    try FileManager.default.createDirectory(at: targetDir, withIntermediateDirectories: true)
                    try imageData.write(to: avatarURL, options: .atomic)
                    profile.avatarPhotoFileName = "user_avatar.jpg"
                    photoRestored = true
                } catch {
                    // Preserve nil avatarPhotoFileName and photoRestored = false when disk write fails
                }
            }
        }

        // 2. Accounts
        var accounts: [Account] = []
        if let rawAccounts = root["accounts"] as? [[String: Any]] {
            for obj in rawAccounts {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(accounts.count + 1)
                let uuid = deterministicUUID(namespace: "account", androidId: rawId)
                accountMap[rawId] = uuid

                let rawType = (obj["type"] as? String ?? "DEBIT_CARD").uppercased()
                let mappedType: AccountType
                switch rawType {
                case "CREDIT_CARD": mappedType = .creditCard
                case "SAVINGS": mappedType = .savings
                case "CASH": mappedType = .cash
                case "INVESTMENT": mappedType = .investment
                default: mappedType = .debitCard
                }

                let bankBrand = obj["bankBrand"] as? String ?? "OTHER"
                let bankName = BankCodeRegistry.findById(bankBrand.lowercased())?.displayName ?? bankBrand
                let lastFour = (obj["lastFourDigits"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let accountNumber: String
                if lastFour.isEmpty {
                    accountNumber = ""
                } else if lastFour.hasPrefix("*") {
                    accountNumber = lastFour
                } else {
                    accountNumber = "*\(lastFour)"
                }

                accounts.append(
                    Account(
                        id: uuid,
                        name: obj["name"] as? String ?? "Account",
                        bankName: bankName,
                        accountNumber: accountNumber,
                        balance: (obj["balance"] as? NSNumber)?.doubleValue ?? 0.0,
                        currency: obj["currency"] as? String ?? "KZT",
                        colorHex: obj["colorHex"] as? String ?? "#06B6D4",
                        isDefault: accounts.isEmpty,
                        type: mappedType,
                        isArchived: obj["isArchived"] as? Bool ?? false
                    )
                )
            }
        }

        // 3. Categories
        var categories: [FinancialCategory] = []
        if let rawCategories = root["categories"] as? [[String: Any]] {
            for obj in rawCategories {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(categories.count + 1)
                let uuid = deterministicUUID(namespace: "category", androidId: rawId)
                categoryMap[rawId] = uuid

                let rawType = (obj["type"] as? String ?? "EXPENSE").uppercased()
                let mappedType: TransactionType
                switch rawType {
                case "INCOME": mappedType = .income
                case "TRANSFER": mappedType = .transfer
                default: mappedType = .expense
                }

                let rawKeywords = obj["keywords"] as? String ?? ""
                let keywords = rawKeywords
                    .split(separator: ",")
                    .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }

                let androidIcon = obj["iconName"] as? String ?? "tag"
                categories.append(
                    FinancialCategory(
                        id: uuid,
                        name: obj["name"] as? String ?? "Category",
                        icon: mapAndroidIconToSFSymbol(androidIcon),
                        colorHex: obj["colorHex"] as? String ?? "#06B6D4",
                        type: mappedType,
                        monthlyBudget: nil,
                        keywords: keywords
                    )
                )
            }
        }
        if categories.isEmpty {
            categories = FinancialCategory.defaultCategories
        }

        // 4. Subcategories
        var subcategories: [Subcategory] = []
        if let rawSubs = root["subcategories"] as? [[String: Any]] {
            for obj in rawSubs {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(subcategories.count + 1)
                let uuid = deterministicUUID(namespace: "subcategory", androidId: rawId)
                subcategoryMap[rawId] = uuid

                let rawCatId = (obj["categoryId"] as? NSNumber)?.int64Value ?? 0
                let catUUID = categoryMap[rawCatId] ?? categories.first?.id ?? FinancialCategory.idOther

                let rawKeywords = obj["keywords"] as? String ?? ""
                let keywords = rawKeywords
                    .split(separator: ",")
                    .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }

                subcategories.append(
                    Subcategory(
                        id: uuid,
                        categoryId: catUUID,
                        name: obj["name"] as? String ?? "Subcategory",
                        icon: mapAndroidIconToSFSymbol(obj["iconName"] as? String ?? "tag"),
                        keywords: keywords
                    )
                )
            }
        }
        if subcategories.isEmpty {
            subcategories = FinancialCategory.defaultSubcategories
        }

        // 5. Transactions
        var transactions: [Transaction] = []
        let subcategoryById = Dictionary(uniqueKeysWithValues: subcategories.map { ($0.id, $0) })
        let fallbackAccountId = accounts.first?.id ?? UUID()
        let fallbackCategoryId = categories.first(where: { $0.type == .expense })?.id ?? categories.first?.id ?? FinancialCategory.idOther
        if let rawTxs = root["transactions"] as? [[String: Any]] {
            for obj in rawTxs {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(transactions.count + 1)
                let uuid = deterministicUUID(namespace: "transaction", androidId: rawId)

                let rawAccId = (obj["accountId"] as? NSNumber)?.int64Value ?? 0
                let accountUUID = accountMap[rawAccId] ?? fallbackAccountId
                let toAccountUUID = (obj["toAccountId"] as? NSNumber).flatMap { accountMap[$0.int64Value] }

                let rawCatId = (obj["categoryId"] as? NSNumber)?.int64Value ?? 0
                let catUUID = categoryMap[rawCatId] ?? fallbackCategoryId
                let subUUID = (obj["subcategoryId"] as? NSNumber).flatMap { subcategoryMap[$0.int64Value] }

                let rawType = (obj["type"] as? String ?? "EXPENSE").uppercased()
                let mappedType: TransactionType
                switch rawType {
                case "INCOME": mappedType = .income
                case "TRANSFER": mappedType = .transfer
                default: mappedType = .expense
                }

                let tsMillis = (obj["timestamp"] as? NSNumber)?.doubleValue ?? (Date().timeIntervalSince1970 * 1000.0)
                let date = Date(timeIntervalSince1970: tsMillis / 1000.0)

                let tagsRaw = (obj["tagsString"] as? String) ?? (obj["tags"] as? String) ?? ""
                let tags = tagsRaw
                    .split(separator: ",")
                    .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }

                let bankSource = accounts.first(where: { $0.id == accountUUID })?.bankName ?? "Bank"
                let isSubscriptionByTag = tags.contains { $0.caseInsensitiveCompare("subscription") == .orderedSame }
                let isSubscriptionById = subUUID == FinancialCategory.idSubscriptionsSubcategory
                let isSubscriptionBySubcategory: Bool
                if let subId = subUUID, let sub = subcategoryById[subId] {
                    let normalized = ([sub.name] + sub.keywords)
                        .joined(separator: " ")
                        .lowercased()
                    isSubscriptionBySubcategory = normalized.contains("подписки")
                        || normalized.contains("подписка")
                        || normalized.contains("subscription")
                        || normalized.contains("streaming")
                        || normalized.contains("стриминг")
                        || normalized.contains("жазылым")
                } else {
                    isSubscriptionBySubcategory = false
                }

                transactions.append(
                    Transaction(
                        id: uuid,
                        title: obj["merchant"] as? String ?? "",
                        amount: (obj["amount"] as? NSNumber)?.doubleValue ?? 0.0,
                        currency: obj["currency"] as? String ?? "KZT",
                        type: mappedType,
                        categoryId: catUUID,
                        subcategoryId: subUUID,
                        date: date,
                        accountId: accountUUID,
                        toAccountId: toAccountUUID,
                        bankSource: bankSource,
                        note: obj["note"] as? String ?? "",
                        isSubscription: isSubscriptionByTag || isSubscriptionById || isSubscriptionBySubcategory,
                        rawNotificationText: (obj["rawNotificationText"] as? String).flatMap { $0.isEmpty ? nil : $0 },
                        tags: tags,
                        isAutoCaptured: obj["isAutoCaptured"] as? Bool ?? false
                    )
                )
            }
        }

        // 6. Goals
        var goals: [FinancialGoal] = []
        if let rawGoals = root["goals"] as? [[String: Any]] {
            for obj in rawGoals {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(goals.count + 1)
                let uuid = deterministicUUID(namespace: "goal", androidId: rawId)
                let deadlineMs = (obj["deadlineMillis"] as? NSNumber)?.doubleValue
                let targetDate = deadlineMs.map { Date(timeIntervalSince1970: $0 / 1000.0) }

                goals.append(
                    FinancialGoal(
                        id: uuid,
                        title: obj["title"] as? String ?? "Goal",
                        targetAmount: (obj["targetAmount"] as? NSNumber)?.doubleValue ?? 0.0,
                        currentAmount: (obj["currentAmount"] as? NSNumber)?.doubleValue ?? 0.0,
                        currency: obj["currency"] as? String ?? "KZT",
                        targetDate: targetDate,
                        colorHex: obj["colorHex"] as? String ?? "#06B6D4",
                        iconName: mapAndroidIconToSFSymbol(obj["iconName"] as? String ?? "target"),
                        notes: "",
                        isCompleted: obj["isCompleted"] as? Bool ?? false
                    )
                )
            }
        }

        // 7. Budgets
        var budgets: [CategoryBudget] = []
        if let rawBudgets = root["budgets"] as? [[String: Any]] {
            for obj in rawBudgets {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(budgets.count + 1)
                let uuid = deterministicUUID(namespace: "budget", androidId: rawId)
                let rawCatId = (obj["categoryId"] as? NSNumber)?.int64Value ?? 0
                let catUUID = categoryMap[rawCatId] ?? fallbackCategoryId

                budgets.append(
                    CategoryBudget(
                        id: uuid,
                        categoryId: catUUID,
                        monthlyLimit: (obj["amountLimit"] as? NSNumber)?.doubleValue ?? 0.0,
                        rolloverAmount: (obj["rolloverAmount"] as? NSNumber)?.doubleValue ?? 0.0,
                        spentAmount: 0.0,
                        alertThreshold: 0.85,
                        monthKey: obj["monthKey"] as? String ?? CategoryBudget.currentMonthKey()
                    )
                )
            }
        }

        // 8. Debts
        var debts: [Debt] = []
        if let rawDebts = root["debts"] as? [[String: Any]] {
            for obj in rawDebts {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(debts.count + 1)
                let uuid = deterministicUUID(namespace: "debt", androidId: rawId)
                let principal = (obj["principalAmount"] as? NSNumber)?.doubleValue ?? 0.0
                let paid = (obj["paidAmount"] as? NSNumber)?.doubleValue ?? 0.0
                let current = max(0.0, MoneyMath.subtract(principal, paid))
                let directionStr = (obj["direction"] as? String ?? "LENT").uppercased()
                let debtType: DebtType = directionStr == "BORROWED" ? .borrowed : .lent
                let createdAtMs = (obj["createdAt"] as? NSNumber)?.doubleValue ?? (Date().timeIntervalSince1970 * 1000.0)
                let dueMs = (obj["dueDateMillis"] as? NSNumber)?.doubleValue
                let linkedAcc = (obj["linkedAccountId"] as? NSNumber).flatMap { accountMap[$0.int64Value] }

                debts.append(
                    Debt(
                        id: uuid,
                        personName: obj["counterpartyName"] as? String ?? "",
                        phone: obj["counterpartyPhone"] as? String,
                        initialAmount: principal,
                        currentAmount: current,
                        type: debtType,
                        currency: obj["currency"] as? String ?? "KZT",
                        dueDate: dueMs.map { Date(timeIntervalSince1970: $0 / 1000.0) },
                        createdAt: Date(timeIntervalSince1970: createdAtMs / 1000.0),
                        isSettled: obj["isClosed"] as? Bool ?? false,
                        note: obj["note"] as? String ?? "",
                        linkedAccountId: linkedAcc,
                        reminderEnabled: obj["reminderEnabled"] as? Bool ?? false
                    )
                )
            }
        }

        // 9. Custom Parser Rules
        var parserRules: [CustomParserRule] = []
        if let rawRules = root["custom_parser_rules"] as? [[String: Any]] {
            for obj in rawRules {
                let rawId = (obj["id"] as? NSNumber)?.int64Value ?? Int64(parserRules.count + 1)
                let uuid = deterministicUUID(namespace: "parser_rule", androidId: rawId)
                let pattern = obj["pattern"] as? String ?? ""
                let txTypeStr = (obj["transactionType"] as? String ?? "EXPENSE").uppercased()
                let txType: TransactionType
                switch txTypeStr {
                case "INCOME": txType = .income
                case "TRANSFER": txType = .transfer
                default: txType = .expense
                }
                let createdAtMs = (obj["createdAt"] as? NSNumber)?.doubleValue ?? (Date().timeIntervalSince1970 * 1000.0)
                let targetAcc = (obj["targetAccountId"] as? NSNumber).flatMap { accountMap[$0.int64Value] }
                let defaultCat = (obj["defaultCategoryId"] as? NSNumber).flatMap { categoryMap[$0.int64Value] }

                parserRules.append(
                    CustomParserRule(
                        id: uuid,
                        name: obj["name"] as? String ?? "Rule",
                        sourceFilter: obj["sourceFilter"] as? String ?? "",
                        pattern: pattern,
                        transactionType: txType,
                        action: pattern.hasPrefix("[BLOCK]") ? .block : .parseTransaction,
                        targetAccountId: targetAcc,
                        defaultCategoryId: defaultCat,
                        isEnabled: obj["isEnabled"] as? Bool ?? true,
                        priority: (obj["priority"] as? NSNumber)?.intValue ?? 0,
                        matchCount: (obj["matchCount"] as? NSNumber)?.intValue ?? 0,
                        createdAt: Date(timeIntervalSince1970: createdAtMs / 1000.0)
                    )
                )
            }
        }

        let createdAtMs = (root["createdAt"] as? NSNumber)?.doubleValue
        let exportDate = createdAtMs.map { Date(timeIntervalSince1970: $0 / 1000.0) } ?? Date()

        let envelope = DapterBackupEnvelope(
            version: 2,
            exportDate: exportDate,
            appVersion: "1.2.0 (Android Import)",
            accounts: accounts,
            transactions: transactions,
            categories: categories,
            goals: goals,
            budgets: budgets,
            leaks: [],
            userProfile: profile,
            subcategories: subcategories,
            debts: debts,
            recurringRules: [],
            impulseCooldowns: [],
            p2pRules: [],
            customParserRules: parserRules,
            deletedTransactionHashes: []
        )
        return (envelope, photoRestored)
    }

    private func mapAndroidIconToSFSymbol(_ name: String) -> String {
        switch name.lowercased() {
        case "shopping_cart", "local_grocery_store": return "cart.fill"
        case "restaurant": return "fork.knife"
        case "local_cafe": return "cup.and.saucer.fill"
        case "fastfood": return "takeoutbag.and.cup.and.straw.fill"
        case "directions_car": return "car.fill"
        case "directions_bus": return "bus.fill"
        case "local_gas_station": return "fuelpump.fill"
        case "flight": return "airplane"
        case "checkroom": return "tshirt.fill"
        case "devices": return "laptopcomputer"
        case "shopping_bag": return "bag.fill"
        case "home": return "house.fill"
        case "bolt": return "bolt.fill"
        case "local_hospital": return "heart.fill"
        case "movie": return "film.fill"
        case "subscriptions": return "play.tv.fill"
        case "sports_esports": return "gamecontroller.fill"
        case "swap_horiz": return "arrow.left.arrow.right"
        case "account_balance": return "building.columns.fill"
        case "payments", "attach_money": return "banknote.fill"
        case "trending_up": return "chart.line.uptrend.xyaxis"
        case "school": return "graduationcap.fill"
        case "fitness_center": return "dumbbell.fill"
        case "spa": return "sparkles"
        case "savings": return "target"
        default: return name.contains(".") ? name : "tag.fill"
        }
    }

    // MARK: - CSV Export

    /// Exports transactions to CSV with RFC 4180 escaping and UTF-8 BOM for Microsoft Excel
    public func exportCsv(
        transactions: [Transaction],
        accounts: [Account],
        categories: [FinancialCategory],
        language: AppLanguage = .ru
    ) -> String {
        let accountsMap = Dictionary(uniqueKeysWithValues: accounts.map { ($0.id, $0.name) })
        let categoriesMap = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, $0.name) })
        let loc = AppLocalization.strings(for: language)

        let dateFormatter = DateFormatter()
        dateFormatter.locale = Locale(identifier: "en_US_POSIX")
        dateFormatter.dateFormat = "yyyy-MM-dd HH:mm"

        var csvLines: [String] = []
        csvLines.append("Date,Type,Category,Amount,Currency,Account,Merchant,Note")

        for tx in transactions {
            let dateStr = dateFormatter.string(from: tx.date)
            let typeStr = tx.type.localizedName(for: language)
            let catName = categoriesMap[tx.categoryId].map { loc.localizeCategory($0) } ?? loc.localizeCategory("Прочее")
            let amountStr = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), tx.amount)
            let accName = accountsMap[tx.accountId] ?? loc.account
            let merchant = escapeCsv(tx.merchant)
            let note = escapeCsv(tx.note)

            let row = [
                dateStr,
                typeStr,
                escapeCsv(catName),
                amountStr,
                tx.currency,
                escapeCsv(accName),
                merchant,
                note
            ].joined(separator: ",")

            csvLines.append(row)
        }

        return csvLines.joined(separator: "\n")
    }

    /// Prepends UTF-8 BOM so spreadsheet viewers render Cyrillic without garbled text
    public func exportCsvDataWithBOM(csvString: String) -> Data {
        let bom = Data([0xEF, 0xBB, 0xBF])
        var data = bom
        if let strData = csvString.data(using: .utf8) {
            data.append(strData)
        }
        return data
    }

    private func escapeCsv(_ field: String) -> String {
        if field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains(";") {
            let escaped = field.replacingOccurrences(of: "\"", with: "\"\"")
            return "\"\(escaped)\""
        }
        return field
    }

    // MARK: - Temporary File Sharing Helper

    public func writeTemporaryFile(data: Data, fileName: String) -> URL? {
        let tempDir = FileManager.default.temporaryDirectory
        let fileURL = tempDir.appendingPathComponent(fileName)
        do {
            try data.write(to: fileURL, options: .atomic)
            return fileURL
        } catch {
            return nil
        }
    }
}
