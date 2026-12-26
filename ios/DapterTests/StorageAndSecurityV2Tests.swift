//
//  StorageAndSecurityV2Tests.swift
//  DapterTests
//
//  XCTest suite for v2.0.1 storage, security, encrypted gzip backup interop,
//  RAM advisor, and FinanceStore chat persistence:
//  - AppStorageManager (measureBreakdown, clearCaches, optimizeUserData, backup exclusion)
//  - SecurityService (AI Keychain secrets, UserProfile non-leakage, exponential PIN lockout)
//  - BackupExportService (v2 chatMessages round-trip, backwards compat, Android gzip AES-GCM)
//  - DeviceRamAdvisor (4 profiles across 4GB/6GB/8GB/12GB/16GB)
//  - FinanceStore chat persistence (100-message cap, 30-day pruning, clearChatHistory)
//

import XCTest
import Compression
@testable import Dapter

final class StorageAndSecurityV2Tests: XCTestCase {

    private var tempDir: URL!

    override func setUp() {
        super.setUp()
        tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("DapterV2StorageSecTests_\(UUID().uuidString)", isDirectory: true)
        try? FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        SecurityService.shared.clearPin()
        SecurityService.shared.deleteAiSecret(account: SecurityService.aiGoogleApiKeyAccount)
        SecurityService.shared.deleteAiSecret(account: SecurityService.aiLocalEndpointTokenAccount)
    }

    override func tearDown() {
        SecurityService.shared.clearPin()
        SecurityService.shared.deleteAiSecret(account: SecurityService.aiGoogleApiKeyAccount)
        SecurityService.shared.deleteAiSecret(account: SecurityService.aiLocalEndpointTokenAccount)
        if let tempDir {
            try? FileManager.default.removeItem(at: tempDir)
        }
        super.tearDown()
    }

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

    // MARK: - RFC 1952 Gzip Helper (for Android Backup Interop Tests)

    private static func ieeeCrc32(_ data: Data) -> UInt32 {
        var crc: UInt32 = 0xFFFF_FFFF
        for byte in data {
            crc ^= UInt32(byte)
            for _ in 0..<8 {
                let mask = UInt32(bitPattern: -Int32(crc & 1))
                crc = (crc >> 1) ^ (0xEDB8_8320 & mask)
            }
        }
        return ~crc
    }

    private static func gzipCompress(
        _ input: Data,
        fileName: String? = nil,
        extraField: Data? = nil,
        comment: String? = nil,
        includeHeaderCrc: Bool = false
    ) throws -> Data {
        let compressedPayload = try input.withUnsafeBytes { rawBuffer -> Data in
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
            let initStatus = compression_stream_init(&stream, COMPRESSION_STREAM_ENCODE, COMPRESSION_ZLIB)
            guard initStatus != COMPRESSION_STATUS_ERROR else {
                throw BackupExportError.encryptionFailed
            }
            defer { compression_stream_destroy(&stream) }

            stream.src_ptr = srcBase
            stream.src_size = input.count

            let chunkSize = 16_384
            var chunkBuffer = [UInt8](repeating: 0, count: chunkSize)
            var output = Data()

            while true {
                let status: compression_status = chunkBuffer.withUnsafeMutableBufferPointer { dstBuf in
                    stream.dst_ptr = dstBuf.baseAddress!
                    stream.dst_size = chunkSize
                    return compression_stream_process(&stream, Int32(COMPRESSION_STREAM_FINALIZE.rawValue))
                }
                let produced = chunkSize - stream.dst_size
                if produced > 0 {
                    output.append(chunkBuffer, count: produced)
                }
                if status == COMPRESSION_STATUS_END {
                    break
                }
                guard status == COMPRESSION_STATUS_OK else {
                    throw BackupExportError.encryptionFailed
                }
            }
            return output
        }

        var flags: UInt8 = 0x00
        if includeHeaderCrc { flags |= 0x02 }
        if extraField != nil { flags |= 0x04 }
        if fileName != nil { flags |= 0x08 }
        if comment != nil { flags |= 0x10 }

        var gzip = Data([0x1F, 0x8B, 0x08, flags, 0, 0, 0, 0, 0x00, 0xFF])
        if let extraField {
            let xlen = UInt16(extraField.count).littleEndian
            withUnsafeBytes(of: xlen) { gzip.append(contentsOf: $0) }
            gzip.append(extraField)
        }
        if let fileName {
            gzip.append(contentsOf: fileName.utf8)
            gzip.append(0x00)
        }
        if let comment {
            gzip.append(contentsOf: comment.utf8)
            gzip.append(0x00)
        }
        if includeHeaderCrc {
            let crc16 = UInt16(truncatingIfNeeded: ieeeCrc32(gzip)).littleEndian
            withUnsafeBytes(of: crc16) { gzip.append(contentsOf: $0) }
        }
        gzip.append(compressedPayload)

        withUnsafeBytes(of: ieeeCrc32(input).littleEndian) { gzip.append(contentsOf: $0) }
        withUnsafeBytes(of: UInt32(truncatingIfNeeded: input.count).littleEndian) { gzip.append(contentsOf: $0) }
        return gzip
    }

    // MARK: - AppStorageManager

    func testAppStorageManagerMeasureClearOptimizeBackupExclusionAndModels() throws {
        let manager = AppStorageManager()
        let baseDir = tempDir.appendingPathComponent("base", isDirectory: true)
        let cacheDir = tempDir.appendingPathComponent("cache", isDirectory: true)
        let modelsRoot = tempDir.appendingPathComponent("support", isDirectory: true)
        let autoBackupsDir = baseDir.appendingPathComponent("auto_backups", isDirectory: true)

        try FileManager.default.createDirectory(at: baseDir, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: cacheDir, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: modelsRoot, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: autoBackupsDir, withIntermediateDirectories: true)

        let modelsDir = manager.localModelsDirectory(baseDirectory: modelsRoot)
        let resourceValues = try modelsDir.resourceValues(forKeys: [.isExcludedFromBackupKey])
        if let excluded = resourceValues.isExcludedFromBackup {
            XCTAssertTrue(excluded, "Local AI models directory must be excluded from iCloud Backup")
        }

        let dbBytes = Data(repeating: 0x41, count: 1_200)
        let modelBytes = Data(repeating: 0x42, count: 4_500)
        let cacheBytes = Data(repeating: 0x43, count: 2_300)
        let backupBytesA = Data(repeating: 0x44, count: 700)
        let backupBytesB = Data(repeating: 0x45, count: 500)

        let dbFile = baseDir.appendingPathComponent(FinanceStore.persistenceFileName)
        let modelFile = modelsDir.appendingPathComponent("gemma-4-E2B-it.gguf")
        let cacheFile = cacheDir.appendingPathComponent("preview_cache.tmp")
        let autoBackupFile = autoBackupsDir.appendingPathComponent("Dapter_AutoBackup_20260901_120000_000.json")
        let rootBackupFile = baseDir.appendingPathComponent("Dapter_Backup_manual.json")

        try dbBytes.write(to: dbFile)
        try modelBytes.write(to: modelFile)
        try cacheBytes.write(to: cacheFile)
        try backupBytesA.write(to: autoBackupFile)
        try backupBytesB.write(to: rootBackupFile)

        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        let now = Date(timeIntervalSince1970: 1_790_000_000)
        let acc = Account(name: "Kaspi Gold", balance: 100_000)
        let oldRaw = String(repeating: "Kaspi SMS raw text 12345 ", count: 20)
        let recentRaw = "Recent Kaspi SMS 5000 KZT"
        let oldTx = Transaction(
            title: "Old Magnum",
            amount: 10_000,
            categoryId: FinancialCategory.idFood,
            date: now.addingTimeInterval(-95 * 86_400),
            accountId: acc.id,
            rawNotificationText: oldRaw
        )
        let recentTx = Transaction(
            title: "Recent Coffee",
            amount: 1_500,
            categoryId: FinancialCategory.idFood,
            date: now.addingTimeInterval(-10 * 86_400),
            accountId: acc.id,
            rawNotificationText: recentRaw
        )
        store.accounts = [acc]
        store.transactions = [recentTx, oldTx]
        store.saveChanges()

        let breakdown = manager.measureBreakdown(
            store: store,
            baseDirectory: baseDir,
            cacheDirectory: cacheDir,
            modelsDirectory: modelsDir
        )
        XCTAssertEqual(breakdown.databaseBytes, 1_200)
        XCTAssertEqual(breakdown.aiModelsBytes, 4_500)
        XCTAssertEqual(breakdown.cacheBytes, 2_300)
        XCTAssertEqual(breakdown.backupsBytes, 1_200)
        XCTAssertEqual(breakdown.totalBytes, 1_200 + 4_500 + 2_300 + 1_200)
        XCTAssertEqual(breakdown.transactionCount, 2)
        XCTAssertEqual(breakdown.rawTextCount, 2)
        XCTAssertEqual(breakdown.rawTextBytes, Int64(oldRaw.utf8.count + recentRaw.utf8.count))

        // clearCaches leaves DB and backups intact
        let freedCache = manager.clearCaches(cacheDirectory: cacheDir)
        XCTAssertEqual(freedCache, 2_300)
        XCTAssertTrue(FileManager.default.fileExists(atPath: dbFile.path))
        XCTAssertTrue(FileManager.default.fileExists(atPath: autoBackupFile.path))
        XCTAssertTrue(FileManager.default.fileExists(atPath: rootBackupFile.path))

        let afterClear = manager.measureBreakdown(
            store: store,
            baseDirectory: baseDir,
            cacheDirectory: cacheDir,
            modelsDirectory: modelsDir
        )
        XCTAssertEqual(afterClear.cacheBytes, 0)
        XCTAssertEqual(afterClear.databaseBytes, 1_200)
        XCTAssertEqual(afterClear.backupsBytes, 1_200)

        // Re-populate cache and run optimizeUserData against store's real Documents DB
        try cacheBytes.write(to: cacheFile)
        let report = manager.optimizeUserData(
            store: store,
            rawSmsMaxAgeDays: 90,
            baseDirectory: nil,
            cacheDirectory: cacheDir,
            now: now
        )
        XCTAssertEqual(report.clearedCacheBytes, 2_300)
        XCTAssertEqual(report.prunedRawTextCount, 1)
        XCTAssertGreaterThan(report.reclaimedDatabaseBytes, 0)

        let updatedOld = try XCTUnwrap(store.transactions.first(where: { $0.id == oldTx.id }))
        let updatedRecent = try XCTUnwrap(store.transactions.first(where: { $0.id == recentTx.id }))
        XCTAssertNil(updatedOld.rawNotificationText)
        XCTAssertEqual(updatedRecent.rawNotificationText, recentRaw)

        // Model deletion & byte formatting
        XCTAssertTrue(manager.deleteLocalAiModel(fileName: "gemma-4-E2B-it.gguf", modelsDirectory: modelsDir))
        XCTAssertFalse(manager.deleteLocalAiModel(fileName: "missing.gguf", modelsDirectory: modelsDir))
        XCTAssertEqual(AppStorageManager.measureDirectoryBytes(at: modelsDir), 0)

        XCTAssertEqual(manager.formatBytes(512), "512 B")
        XCTAssertEqual(manager.formatBytes(2_048), "2 KB")
        XCTAssertEqual(manager.formatBytes(5 * 1_048_576), "5.0 MB")
        XCTAssertEqual(manager.formatBytes(2 * 1_073_741_824), "2.00 GB")
    }

    // MARK: - SecurityService AI Secrets & Exponential PIN Lockout

    func testSecurityServiceAiSecretsAndUserProfileNeverLeaksKeys() throws {
        let security = SecurityService()
        let googleKey = "AIzaSy-Dapter-Test-Secret-Key-98765"
        let localToken = "local-bearer-secret-4321"

        XCTAssertFalse(security.hasAiSecret(account: SecurityService.aiGoogleApiKeyAccount))
        XCTAssertNil(security.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount))

        security.saveAiSecret("  \(googleKey)\n", account: SecurityService.aiGoogleApiKeyAccount)
        security.saveAiSecret(localToken, account: SecurityService.aiLocalEndpointTokenAccount)

        XCTAssertTrue(security.hasAiSecret(account: SecurityService.aiGoogleApiKeyAccount))
        XCTAssertTrue(security.hasAiSecret(account: SecurityService.aiLocalEndpointTokenAccount))
        XCTAssertEqual(security.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount), googleKey)
        XCTAssertEqual(security.readAiSecret(account: SecurityService.aiLocalEndpointTokenAccount), localToken)

        // UserProfile JSON encoding must NEVER contain API keys or tokens
        let profile = UserProfile(
            name: "Айбек",
            aiMascotRaw: "octo",
            aiEngineModeRaw: "CLOUD_HYDROGEN",
            cloudAiModelRaw: "gemini-4-neon",
            aiThinkingLevelRaw: "high",
            aiEnableThinking: true,
            localEndpointUrl: "http://127.0.0.1:11434",
            localEndpointModel: "qwen3-1.7b",
            selectedLocalModelId: "qwen3_1_7b_int4"
        )
        let profileData = try JSONEncoder().encode(profile)
        let profileJson = String(data: profileData, encoding: .utf8) ?? ""
        XCTAssertFalse(profileJson.contains(googleKey))
        XCTAssertFalse(profileJson.contains(localToken))

        // Backwards-compatible UserProfile decoding when AI fields are absent
        let legacyProfileJson = #"{"name":"Legacy","primaryCurrency":"KZT"}"#
        let decodedLegacy = try JSONDecoder().decode(UserProfile.self, from: Data(legacyProfileJson.utf8))
        XCTAssertEqual(decodedLegacy.aiMascotRaw, "dapy")
        XCTAssertEqual(decodedLegacy.aiEngineModeRaw, "LOCAL")
        XCTAssertEqual(decodedLegacy.cloudAiModelRaw, "gemini-4-hydrogen")
        XCTAssertEqual(decodedLegacy.aiThinkingLevelRaw, "medium")
        XCTAssertFalse(decodedLegacy.aiEnableThinking)
        XCTAssertEqual(decodedLegacy.selectedLocalModelId, "gemma4_e2b")

        // Blank save deletes secret
        security.saveAiSecret("   ", account: SecurityService.aiGoogleApiKeyAccount)
        XCTAssertFalse(security.hasAiSecret(account: SecurityService.aiGoogleApiKeyAccount))
        security.deleteAiSecret(account: SecurityService.aiLocalEndpointTokenAccount)
        XCTAssertFalse(security.hasAiSecret(account: SecurityService.aiLocalEndpointTokenAccount))
    }

    func testSecurityServiceExponentialPinLockout() {
        let security = SecurityService()
        security.setPin("2580")
        security.lock()
        XCTAssertTrue(security.isLocked)

        var now = Date(timeIntervalSince1970: 1_800_000_000)

        // Attempts 1..4: fail without triggering lockout
        for attempt in 1...4 {
            XCTAssertFalse(security.verifyPin("0000", at: now))
            XCTAssertEqual(security.failedPinAttempts, attempt)
            XCTAssertFalse(security.isLockedOut(at: now))
            XCTAssertEqual(security.remainingLockoutSeconds(at: now), 0)
        }

        // 5th consecutive failure -> 30s lockout
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.failedPinAttempts, 5)
        XCTAssertTrue(security.isLockedOut(at: now))
        XCTAssertGreaterThanOrEqual(security.remainingLockoutSeconds(at: now), 30)

        // Even valid PIN MUST fail during active lockout
        XCTAssertFalse(security.verifyPin("2580", at: now.addingTimeInterval(10)))
        XCTAssertTrue(security.isLocked)
        XCTAssertTrue(security.isLockedOut(at: now.addingTimeInterval(10)))

        // After 30s expires, 6th failure doubles lockout to 60s
        now = now.addingTimeInterval(31)
        XCTAssertFalse(security.isLockedOut(at: now))
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.failedPinAttempts, 6)
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 60)

        // 7th -> 120s
        now = now.addingTimeInterval(61)
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 120)

        // 8th -> 240s
        now = now.addingTimeInterval(121)
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 240)

        // 9th -> capped at 300s (not 480s)
        now = now.addingTimeInterval(241)
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 300)

        // 10th -> still capped at 300s
        now = now.addingTimeInterval(301)
        XCTAssertFalse(security.verifyPin("0000", at: now))
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 300)

        // Valid PIN after lockout expires unlocks and resets attempts/lockout
        now = now.addingTimeInterval(301)
        XCTAssertTrue(security.verifyPin("2580", at: now))
        XCTAssertFalse(security.isLocked)
        XCTAssertEqual(security.failedPinAttempts, 0)
        XCTAssertFalse(security.isLockedOut(at: now))
        XCTAssertEqual(security.remainingLockoutSeconds(at: now), 0)
    }

    // MARK: - BackupExportService v2.0.1 & Android Gzip AES-256-GCM Interop

    func testBackupV2ChatMessagesRoundTripAndMissingChatBackwardsCompatibility() throws {
        let fixedDate = Date(timeIntervalSince1970: 1_789_000_000)
        let msg1 = PersistedChatMessage(
            role: .user,
            text: "Сколько потратил на кофе?",
            timestamp: fixedDate,
            engineMode: .local,
            mascotMood: .calm
        )
        let msg2 = PersistedChatMessage(
            role: .assistant,
            text: "За неделю на кофе ушло 4 500 ₸.",
            timestamp: fixedDate.addingTimeInterval(5),
            engineMode: .cloudHydrogen,
            modelDisplayName: "Google Hydrogen",
            mascotMood: .happy,
            sourceChips: [GroundedSourceChip(label: "Кофейня", amountText: "4 500 ₸", filterQuery: "кофе")],
            reviewDrafts: [AddReviewDraft(title: "Coffee Boom", amount: 4500)],
            factCheck: FactCheckResult(passed: true)
        )

        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: [Account(name: "Kaspi Gold", balance: 250_000)],
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            goals: [],
            budgets: [],
            leaks: [],
            userProfile: UserProfile(name: "Дамир", aiMascotRaw: "capy"),
            chatMessages: [msg1, msg2]
        )

        XCTAssertEqual(envelope.version, 2)
        XCTAssertEqual(envelope.appVersion, "2.0.1 (Liquid Glass)")

        let jsonData = try BackupExportService.shared.exportJsonData(envelope: envelope)
        let decoded = try BackupExportService.shared.parseBackup(data: jsonData)
        XCTAssertEqual(decoded.version, 2)
        XCTAssertEqual(decoded.appVersion, "2.0.1 (Liquid Glass)")
        XCTAssertEqual(decoded.userProfile.aiMascotRaw, "capy")
        XCTAssertEqual(decoded.chatMessages.count, 2)
        XCTAssertEqual(decoded.chatMessages[0].text, "Сколько потратил на кофе?")
        XCTAssertEqual(decoded.chatMessages[1].sourceChips.first?.filterQuery, "кофе")
        XCTAssertEqual(decoded.chatMessages[1].reviewDrafts.first?.title, "Coffee Boom")

        // Existing encrypted export remains uncompressed (cipherAndTag.count == rawPlainJson.count + 16)
        let encryptedData = try BackupExportService.shared.exportEncryptedBackupData(envelope: envelope, password: "Secret!201")
        let encryptedObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: encryptedData) as? [String: Any])
        XCTAssertNil(encryptedObj["compression"])
        let cipherB64 = try XCTUnwrap(encryptedObj["ciphertext"] as? String)
        let cipherData = try XCTUnwrap(Data(base64Encoded: cipherB64))
        XCTAssertEqual(cipherData.count, jsonData.count + BackupExportService.gcmTagLengthBytes)

        // Backwards-compatible v2 JSON without chatMessages key
        let v2WithoutChatJson = """
        {
          "version": 2,
          "exportDate": "2026-09-01T12:00:00Z",
          "appVersion": "1.2.0",
          "accounts": [],
          "transactions": [],
          "categories": [],
          "subcategories": [],
          "goals": [],
          "budgets": [],
          "leaks": [],
          "userProfile": { "name": "Old V2" }
        }
        """
        let legacyDecoded = try BackupExportService.shared.parseBackup(data: Data(v2WithoutChatJson.utf8))
        XCTAssertEqual(legacyDecoded.version, 2)
        XCTAssertTrue(legacyDecoded.chatMessages.isEmpty)
        XCTAssertEqual(legacyDecoded.userProfile.name, "Old V2")
    }

    func testAndroidEncryptedV2GzipAesGcmBackupDecryption() throws {
        let tsMs: Int64 = 1_789_500_000_000
        let androidBackup: [String: Any] = [
            "createdAt": tsMs,
            "user": [
                "name": "Айгерим",
                "avatarPreset": "kz_ornament",
                "themeMode": "LIGHT"
            ],
            "accounts": [
                [
                    "id": 1,
                    "name": "Kaspi Gold",
                    "type": "DEBIT_CARD",
                    "bankBrand": "kaspi",
                    "lastFourDigits": "4821",
                    "balance": 612_000.0,
                    "currency": "KZT",
                    "colorHex": "#F14635",
                    "isArchived": false
                ]
            ],
            "categories": [
                [
                    "id": 10,
                    "name": "Продукты",
                    "type": "EXPENSE",
                    "keywords": "magnum, small",
                    "iconName": "shopping_cart",
                    "colorHex": "#10B981"
                ]
            ],
            "transactions": [
                [
                    "id": 100,
                    "accountId": 1,
                    "categoryId": 10,
                    "merchant": "Magnum Cash & Carry",
                    "amount": 18_450.0,
                    "currency": "KZT",
                    "type": "EXPENSE",
                    "timestamp": tsMs,
                    "note": "Weekly groceries",
                    "tagsString": "groceries",
                    "isAutoCaptured": false
                ]
            ]
        ]

        let rawJson = try JSONSerialization.data(withJSONObject: androidBackup)
        let password = "AndroidGzipPassword!2026"

        for optionalFileName in [nil, "backup.json"] as [String?] {
            let gzipped = try Self.gzipCompress(rawJson, fileName: optionalFileName)
            XCTAssertTrue(BackupExportService.isGzipBytes(gzipped))

            let salt = SecurityService.generateRandomBytes(count: BackupExportService.saltLengthBytes)
            let iv = SecurityService.generateRandomBytes(count: BackupExportService.ivLengthBytes)
            let cipherAndTag = try BackupExportService.shared.encryptAesGcm(
                plaintext: gzipped,
                password: password,
                salt: salt,
                iv: iv
            )

            let wireEnvelope: [String: Any] = [
                "version": 2,
                "encrypted": true,
                "compression": "gzip",
                "salt": salt.base64EncodedString(),
                "iv": iv.base64EncodedString(),
                "ciphertext": cipherAndTag.base64EncodedString()
            ]
            let wireData = try JSONSerialization.data(withJSONObject: wireEnvelope)

            let result = try BackupExportService.shared.parseBackupResult(
                data: wireData,
                password: password,
                documentsDirectory: tempDir
            )
            XCTAssertEqual(result.envelope.version, 2)
            XCTAssertEqual(result.envelope.userProfile.name, "Айгерим")
            XCTAssertEqual(result.envelope.accounts.first?.name, "Kaspi Gold")
            XCTAssertEqual(result.envelope.accounts.first?.balance ?? 0, 612_000.0, accuracy: 0.01)
            XCTAssertEqual(result.envelope.transactions.count, 1)
            XCTAssertEqual(result.envelope.transactions.first?.title, "Magnum Cash & Carry")
            XCTAssertEqual(result.envelope.transactions.first?.amount ?? 0, 18_450.0, accuracy: 0.01)
        }
    }

    func testGzipHeaderFlagsFextraFcommentFhcrcAndLargeMultiChunkAesGcmDecryption() throws {
        // 1. Verify individual and combined RFC 1952 header flags: FEXTRA (0x04), FCOMMENT (0x10), FHCRC (0x02)
        let smallPayload = Data(#"{"hello":"dapter-gzip-flags"}"#.utf8)
        let flagCases: [(Data?, String?, String?, Bool)] = [
            (Data([0x41, 0x42, 0x02, 0x00, 0xDE, 0xAD]), nil, nil, false),           // FEXTRA (0x04)
            (nil, nil, "Android Dapter Backup Comment", false),                        // FCOMMENT (0x10)
            (nil, nil, nil, true),                                                     // FHCRC (0x02)
            (Data([0x01, 0x02, 0x03]), "backup.json", "Full flags check", true)        // FEXTRA + FNAME + FCOMMENT + FHCRC
        ]

        for (extra, fileName, comment, fhcrc) in flagCases {
            let gz = try Self.gzipCompress(
                smallPayload,
                fileName: fileName,
                extraField: extra,
                comment: comment,
                includeHeaderCrc: fhcrc
            )
            let decompressed = try BackupExportService.shared.decompressGzip(gz)
            XCTAssertEqual(decompressed, smallPayload)
        }

        // 2. Large > 64 KB multi-chunk Android v2 gzip AES-256-GCM backup round-trip
        let tsMs: Int64 = 1_789_600_000_000
        let txCount = 450
        let notePadding = String(repeating: "x", count: 40)
        let noteText = "Large multi-chunk gzip verification note payload \(notePadding)"
        var largeTxs: [[String: Any]] = []
        largeTxs.reserveCapacity(txCount)
        for idx in 1...txCount {
            var row: [String: Any] = [:]
            row["id"] = idx
            row["accountId"] = 1
            row["categoryId"] = 10
            row["merchant"] = "Merchant #\(idx) — Magnum Cash & Carry Almaty Store Branch \(idx)"
            row["amount"] = Double(1_000 + idx)
            row["currency"] = "KZT"
            row["type"] = "EXPENSE"
            row["timestamp"] = tsMs + Int64(idx * 60_000)
            row["note"] = noteText
            row["tagsString"] = "bulk,gzip"
            row["isAutoCaptured"] = false
            largeTxs.append(row)
        }

        var userDict: [String: Any] = [:]
        userDict["name"] = "Мурат"
        userDict["themeMode"] = "DARK"

        var accountDict: [String: Any] = [:]
        accountDict["id"] = 1
        accountDict["name"] = "Kaspi Gold"
        accountDict["type"] = "DEBIT_CARD"
        accountDict["bankBrand"] = "kaspi"
        accountDict["lastFourDigits"] = "4821"
        accountDict["balance"] = 990_000.0
        accountDict["currency"] = "KZT"
        accountDict["colorHex"] = "#F14635"
        accountDict["isArchived"] = false

        var categoryDict: [String: Any] = [:]
        categoryDict["id"] = 10
        categoryDict["name"] = "Продукты"
        categoryDict["type"] = "EXPENSE"
        categoryDict["keywords"] = "magnum"
        categoryDict["iconName"] = "shopping_cart"
        categoryDict["colorHex"] = "#10B981"

        var largeAndroidBackup: [String: Any] = [:]
        largeAndroidBackup["createdAt"] = tsMs
        largeAndroidBackup["user"] = userDict
        largeAndroidBackup["accounts"] = [accountDict]
        largeAndroidBackup["categories"] = [categoryDict]
        largeAndroidBackup["transactions"] = largeTxs

        let rawLargeJson = try JSONSerialization.data(withJSONObject: largeAndroidBackup)
        XCTAssertGreaterThan(rawLargeJson.count, 65_536, "Plain JSON must exceed 64 KB decompression chunk size")

        let gzippedLarge = try Self.gzipCompress(
            rawLargeJson,
            fileName: "large_backup.json",
            extraField: Data([0x44, 0x50, 0x01, 0x00]),
            comment: "64KB+ multi-chunk test",
            includeHeaderCrc: true
        )
        let password = "LargeMultiChunkPassword!2026"
        let salt = SecurityService.generateRandomBytes(count: BackupExportService.saltLengthBytes)
        let iv = SecurityService.generateRandomBytes(count: BackupExportService.ivLengthBytes)
        let cipherAndTag = try BackupExportService.shared.encryptAesGcm(
            plaintext: gzippedLarge,
            password: password,
            salt: salt,
            iv: iv
        )
        var wireDict: [String: Any] = [:]
        wireDict["version"] = 2
        wireDict["encrypted"] = true
        wireDict["compression"] = "gzip"
        wireDict["salt"] = salt.base64EncodedString()
        wireDict["iv"] = iv.base64EncodedString()
        wireDict["ciphertext"] = cipherAndTag.base64EncodedString()
        let wireData = try JSONSerialization.data(withJSONObject: wireDict)

        let decoded = try BackupExportService.shared.parseBackupResult(
            data: wireData,
            password: password,
            documentsDirectory: tempDir
        )
        XCTAssertEqual(decoded.envelope.userProfile.name, "Мурат")
        XCTAssertEqual(decoded.envelope.transactions.count, txCount)
        XCTAssertEqual(decoded.envelope.transactions.last?.amount ?? 0, Double(1_000 + txCount), accuracy: 0.01)
    }

    // MARK: - DeviceRamAdvisor

    func testDeviceRamAdvisorProfilesRecommendationsAndModelFiles() throws {
        XCTAssertEqual(LocalAiModelProfile.allCases.count, 4)
        XCTAssertEqual(LocalAiModelProfile.qwen3_0_6b_int4.approxSizeBytes, 343_490_560)
        XCTAssertEqual(LocalAiModelProfile.qwen3_1_7b_int4.approxSizeBytes, 977_184_032)
        XCTAssertEqual(LocalAiModelProfile.gemma4_e2b.approxSizeBytes, 2_481_831_936)
        XCTAssertEqual(LocalAiModelProfile.gemma4_e4b.approxSizeBytes, 3_486_040_064)

        XCTAssertFalse(LocalAiModelProfile.qwen3_0_6b_int4.supportsVision)
        XCTAssertFalse(LocalAiModelProfile.qwen3_0_6b_int4.supportsAudio)
        XCTAssertFalse(LocalAiModelProfile.qwen3_1_7b_int4.supportsVision)
        XCTAssertFalse(LocalAiModelProfile.qwen3_1_7b_int4.supportsAudio)
        XCTAssertTrue(LocalAiModelProfile.gemma4_e2b.supportsVision)
        XCTAssertTrue(LocalAiModelProfile.gemma4_e2b.supportsAudio)
        XCTAssertTrue(LocalAiModelProfile.gemma4_e4b.supportsVision)
        XCTAssertTrue(LocalAiModelProfile.gemma4_e4b.supportsAudio)

        XCTAssertEqual(LocalAiModelProfile.fromFileName("gemma-4-E2B-it.gguf"), .gemma4_e2b)
        XCTAssertEqual(LocalAiModelProfile.fromFileName("qwen3-1.7b-q4_k_m.gguf"), .qwen3_1_7b_int4)

        // RAM recommendations across 4GB, 6GB, 8GB, 12GB, 16GB
        XCTAssertEqual(DeviceRamAdvisor.recommendedProfile(forRamGb: 4), .qwen3_0_6b_int4)
        XCTAssertEqual(DeviceRamAdvisor.recommendedProfile(forRamGb: 6), .qwen3_1_7b_int4)
        XCTAssertEqual(DeviceRamAdvisor.recommendedProfile(forRamGb: 8), .gemma4_e2b)
        XCTAssertEqual(DeviceRamAdvisor.recommendedProfile(forRamGb: 12), .gemma4_e4b)
        XCTAssertEqual(DeviceRamAdvisor.recommendedProfile(forRamGb: 16), .gemma4_e4b)

        // Compatibility statuses
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .qwen3_0_6b_int4, totalRamGb: 4), .recommended)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .qwen3_1_7b_int4, totalRamGb: 4), .heavyWarning)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e2b, totalRamGb: 4), .heavyWarning)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e4b, totalRamGb: 4), .heavyWarning)

        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .qwen3_0_6b_int4, totalRamGb: 6), .compatible)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .qwen3_1_7b_int4, totalRamGb: 6), .recommended)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e2b, totalRamGb: 6), .heavyWarning)

        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e2b, totalRamGb: 8), .recommended)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e4b, totalRamGb: 8), .heavyWarning)

        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e2b, totalRamGb: 12), .compatible)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e4b, totalRamGb: 12), .recommended)
        XCTAssertEqual(DeviceRamAdvisor.compatibilityStatus(for: .gemma4_e4b, totalRamGb: 16), .recommended)

        // physicalMemoryBytes helper
        let advisor = DeviceRamAdvisor()
        let bytes8Gb: UInt64 = 8 * 1024 * 1024 * 1024
        XCTAssertEqual(advisor.totalDeviceRamGb(physicalMemoryBytes: bytes8Gb), 8)
        XCTAssertEqual(advisor.recommendedProfile(physicalMemoryBytes: bytes8Gb), .gemma4_e2b)

        // Import, list, delete model files in isolated temp directory
        let modelsDir = tempDir.appendingPathComponent("advisor_models", isDirectory: true)
        try FileManager.default.createDirectory(at: modelsDir, withIntermediateDirectories: true)

        let sourceModel = tempDir.appendingPathComponent("qwen3-0.6b-int4.gguf")
        try Data(repeating: 0x5A, count: 1024).write(to: sourceModel)

        let installed = try advisor.importLocalModel(from: sourceModel, modelsDirectory: modelsDir)
        XCTAssertEqual(installed.profile, .qwen3_0_6b_int4)
        XCTAssertEqual(installed.sizeBytes, 1024)
        XCTAssertEqual(advisor.listInstalledModels(modelsDirectory: modelsDir).count, 1)

        let badSource = tempDir.appendingPathComponent("notes.txt")
        try Data("bad".utf8).write(to: badSource)
        XCTAssertThrowsError(try advisor.importLocalModel(from: badSource, modelsDirectory: modelsDir))

        XCTAssertTrue(advisor.deleteLocalModel(fileName: installed.fileName, modelsDirectory: modelsDir))
        XCTAssertTrue(advisor.listInstalledModels(modelsDirectory: modelsDir).isEmpty)
    }

    // MARK: - FinanceStore Chat Persistence (100-Message Cap, 30-Day Pruning, Clear)

    func testFinanceStoreChatPersistenceCapPruningAndClear() {
        let now = Date(timeIntervalSince1970: 1_790_000_000)

        // 1. Direct pruneChatMessages unit verification (30-day cutoff + 100-message cap)
        let staleMsg = PersistedChatMessage(
            role: .user,
            text: "Stale 31d message",
            timestamp: now.addingTimeInterval(-31 * 86_400)
        )
        let boundaryMsg = PersistedChatMessage(
            role: .user,
            text: "Boundary 29d message",
            timestamp: now.addingTimeInterval(-29 * 86_400)
        )

        let ageOnlyPruned = FinanceStore.pruneChatMessages([staleMsg, boundaryMsg], now: now)
        XCTAssertEqual(ageOnlyPruned.map(\.id), [boundaryMsg.id])

        var mixedMessages: [PersistedChatMessage] = [staleMsg, boundaryMsg]

        for idx in 1...119 {
            mixedMessages.append(
                PersistedChatMessage(
                    role: idx % 2 == 0 ? .assistant : .user,
                    text: "Message #\(idx)",
                    timestamp: now.addingTimeInterval(TimeInterval(-120 + idx))
                )
            )
        }

        let pruned = FinanceStore.pruneChatMessages(mixedMessages, now: now)
        XCTAssertEqual(pruned.count, 100)
        XCTAssertFalse(pruned.contains(where: { $0.id == staleMsg.id }))
        XCTAssertFalse(pruned.contains(where: { $0.id == boundaryMsg.id }))
        XCTAssertEqual(pruned.first?.text, "Message #20")
        XCTAssertEqual(pruned.last?.text, "Message #119")

        // 2. FinanceStore append, update, backup round-trip, and clearChatHistory
        let store = FinanceStore.shared
        let snapshot = FullStoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        store.clearChatHistory()
        XCTAssertTrue(store.chatMessages.isEmpty)

        let recentNow = Date()
        for i in 1...105 {
            store.appendChatMessage(
                PersistedChatMessage(
                    role: .user,
                    text: "Live msg \(i)",
                    timestamp: recentNow.addingTimeInterval(TimeInterval(-200 + i))
                )
            )
        }
        XCTAssertEqual(store.chatMessages.count, 100)
        XCTAssertEqual(store.chatMessages.first?.text, "Live msg 6")
        XCTAssertEqual(store.chatMessages.last?.text, "Live msg 105")

        if var last = store.chatMessages.last {
            last.text = "Live msg 105 edited"
            store.updateChatMessage(last)
            XCTAssertEqual(store.chatMessages.last?.text, "Live msg 105 edited")
        }

        let envelope = store.exportBackupEnvelope()
        XCTAssertEqual(envelope.chatMessages.count, 100)

        store.clearChatHistory()
        XCTAssertTrue(store.chatMessages.isEmpty)
    }
}
