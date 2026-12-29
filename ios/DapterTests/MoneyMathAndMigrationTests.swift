//
//  MoneyMathAndMigrationTests.swift
//  DapterTests
//
//  Comprehensive XCTest suite for MoneyMath Decimal arithmetic, v1->v2 JSON migration,
//  AES-256-GCM encrypted backups, 5-copy auto-backup rotation, Android BackupManager.kt
//  import parity, and SecurityService PBKDF2 PIN / auto-lock / ShakeDetector.
//

import XCTest
@testable import Dapter

final class MoneyMathAndMigrationTests: XCTestCase {

    private var tempDir: URL!
    private var fixedNow: Date!

    override func setUp() {
        super.setUp()
        tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("DapterMoneyMathTests_\(UUID().uuidString)", isDirectory: true)
        try? FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        fixedNow = Date(timeIntervalSince1970: 1_789_000_000) // Deterministic UTC timestamp
    }

    override func tearDown() {
        SecurityService.shared.clearPin()
        if let tempDir {
            try? FileManager.default.removeItem(at: tempDir)
        }
        super.tearDown()
    }

    // MARK: - MoneyMath

    func testMoneyMathHalfUpRounding() {
        XCTAssertEqual(MoneyMath.round(2.345), 2.35, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(2.355), 2.36, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(2.344), 2.34, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(-2.345), -2.35, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(19.995), 20.00, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(14500.4, scale: 0), 14500.0, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.round(14500.5, scale: 0), 14501.0, accuracy: 0.0001)

        let d1 = Decimal(string: "2.345", locale: Locale(identifier: "en_US_POSIX"))!
        let d2 = Decimal(string: "2.355", locale: Locale(identifier: "en_US_POSIX"))!
        XCTAssertEqual(MoneyMath.roundDecimal(d1, scale: 2), Decimal(string: "2.35", locale: Locale(identifier: "en_US_POSIX"))!)
        XCTAssertEqual(MoneyMath.roundDecimal(d2, scale: 2), Decimal(string: "2.36", locale: Locale(identifier: "en_US_POSIX"))!)

        // Non-finite safety
        XCTAssertEqual(MoneyMath.round(.nan), 0.0)
        XCTAssertEqual(MoneyMath.round(.infinity), 0.0)
        XCTAssertEqual(MoneyMath.round(-.infinity), 0.0)
    }

    func testMoneyMathArithmeticAndEdgeCases() {
        XCTAssertEqual(MoneyMath.add(0.1, 0.2), 0.3, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.subtract(19.99, 0.01), 19.98, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.multiply(33.33, 3.0), 99.99, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.divide(100.0, 3.0), 33.33, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.divide(100.0, 6.0), 16.67, accuracy: 0.0001)

        // Divide-by-zero & non-finite safety
        XCTAssertEqual(MoneyMath.divide(100.0, 0.0), 0.0)
        XCTAssertEqual(MoneyMath.divide(100.0, .nan), 0.0)
        XCTAssertEqual(MoneyMath.divide(.nan, 5.0), 0.0)
        XCTAssertEqual(MoneyMath.divide(100.0, .infinity), 0.0)
        XCTAssertEqual(MoneyMath.divide(Decimal(100), Decimal.zero), Decimal.zero)

        // Decimal overloads
        XCTAssertEqual(MoneyMath.add(Decimal(10), Decimal(20)), Decimal(30))
        XCTAssertEqual(MoneyMath.subtract(Decimal(20), Decimal(5)), Decimal(15))
        XCTAssertEqual(MoneyMath.multiply(Decimal(string: "12.5")!, Decimal(3)), Decimal(string: "37.5")!)
    }

    func testMoneyMathSplitEvenlyPreservesExactSum() {
        let parts3 = MoneyMath.splitEvenly(total: 100.00, parts: 3)
        XCTAssertEqual(parts3, [33.34, 33.33, 33.33])
        let sum3 = parts3.reduce(0.0) { MoneyMath.add($0, $1) }
        XCTAssertEqual(sum3, 100.00, accuracy: 0.0001)

        let partsNeg = MoneyMath.splitEvenly(total: -100.00, parts: 3)
        XCTAssertEqual(partsNeg, [-33.34, -33.33, -33.33])

        let parts7 = MoneyMath.splitEvenly(total: 1000.00, parts: 7)
        XCTAssertEqual(parts7.count, 7)
        XCTAssertEqual(parts7.reduce(0.0) { MoneyMath.add($0, $1) }, 1000.00, accuracy: 0.0001)

        XCTAssertEqual(MoneyMath.splitEvenly(total: 50.0, parts: 0), [])
        XCTAssertEqual(MoneyMath.splitEvenly(total: 50.0, parts: 1), [50.0])
        XCTAssertEqual(MoneyMath.splitEvenly(total: .nan, parts: 2), [0.0, 0.0])
    }

    func testMoneyMathSplitByRatiosPreservesTiynSum() {
        let equalRatios = MoneyMath.splitByRatios(total: 100.00, ratios: [1.0, 1.0, 1.0])
        XCTAssertEqual(equalRatios, [33.34, 33.33, 33.33])
        XCTAssertEqual(equalRatios.reduce(0.0) { MoneyMath.add($0, $1) }, 100.00, accuracy: 0.0001)

        let oddTotal: Double = 1000.01
        let split8020 = MoneyMath.splitByRatios(total: oddTotal, ratios: [0.80, 0.20])
        XCTAssertEqual(split8020.count, 2)
        XCTAssertEqual(split8020.reduce(0.0) { MoneyMath.add($0, $1) }, oddTotal, accuracy: 0.0001)

        let split3 = MoneyMath.splitByRatios(total: 14500.03, ratios: [50.0, 30.0, 20.0])
        XCTAssertEqual(split3.reduce(0.0) { MoneyMath.add($0, $1) }, 14500.03, accuracy: 0.0001)

        // Zero ratios fall back to even split
        XCTAssertEqual(MoneyMath.splitByRatios(total: 10.0, ratios: [0.0, 0.0]), [5.0, 5.0])
        XCTAssertEqual(MoneyMath.splitByRatios(total: 10.0, ratios: []), [])
    }

    func testMoneyMathConvertCurrencyAndFormat() {
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 100.0, fromRate: 495.50, toRate: 1.0), 49550.0, accuracy: 0.01)
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 49550.0, fromRate: 1.0, toRate: 495.50), 100.0, accuracy: 0.01)
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 25.55, fromRate: 495.50, toRate: 495.50), 25.55, accuracy: 0.01)
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 100.0, fromRate: 0.0, toRate: 1.0), 0.0)
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 100.0, fromRate: 1.0, toRate: .nan), 0.0)
        XCTAssertEqual(MoneyMath.convertCurrency(amount: 1_000_000.0, fromRate: 0.0000004, toRate: 1.0), 0.40, accuracy: 0.0001)
        XCTAssertEqual(MoneyMath.multiply(100_000.0, 0.0000014, scale: 2), 0.14, accuracy: 0.0001)

        XCTAssertEqual(MoneyMath.formatMoney(14500.0), "14 500")
        XCTAssertEqual(MoneyMath.formatMoney(.nan), "0")
    }

    // MARK: - v1 -> v2 JSON Migration

    func testV1JsonDecodingAndMigrationToV2() throws {
        let accId = UUID()
        let catId = FinancialCategory.idFood
        let txId = UUID()
        let goalId = UUID()
        let budgetId = UUID()
        let leakId = UUID()

        let v1Json = """
        {
          "version": 1,
          "exportDate": "2026-08-01T12:00:00Z",
          "appVersion": "1.0.0",
          "accounts": [
            {
              "id": "\(accId.uuidString)",
              "name": "Kaspi Gold",
              "bankName": "Kaspi Bank",
              "accountNumber": "*4821",
              "balance": 125000.0,
              "currency": "KZT",
              "colorHex": "#F14635",
              "isDefault": true
            }
          ],
          "transactions": [
            {
              "id": "\(txId.uuidString)",
              "title": "Magnum",
              "amount": 12500.0,
              "currency": "KZT",
              "type": "expense",
              "categoryId": "\(catId.uuidString)",
              "date": "2026-08-01T10:30:00Z",
              "accountId": "\(accId.uuidString)",
              "bankSource": "Kaspi Bank",
              "note": "Groceries",
              "isSubscription": false,
              "tags": [],
              "isExcludedFromAnalytics": false,
              "isVerifiedFromStatement": true
            }
          ],
          "categories": [
            {
              "id": "\(catId.uuidString)",
              "name": "Продукты и Еда",
              "icon": "cart.fill",
              "colorHex": "#10B981",
              "type": "expense",
              "keywords": ["magnum"]
            }
          ],
          "goals": [
            {
              "id": "\(goalId.uuidString)",
              "title": "Reserve",
              "targetAmount": 500000.0,
              "currentAmount": 100000.0
            }
          ],
          "budgets": [
            {
              "id": "\(budgetId.uuidString)",
              "categoryId": "\(catId.uuidString)",
              "monthlyLimit": 150000.0,
              "spentAmount": 12500.0,
              "alertThreshold": 0.85,
              "monthKey": "2026-08"
            }
          ],
          "leaks": [
            {
              "id": "\(leakId.uuidString)",
              "title": "Spotify",
              "monthlyAmount": 2500.0,
              "frequency": "monthly",
              "serviceCategory": "Music",
              "isActive": true
            }
          ],
          "userProfile": {
            "name": "Айдос",
            "email": "aidos@dapter.kz",
            "primaryCurrency": "KZT",
            "monthlyIncomeTarget": 700000.0,
            "monthlySavingsGoal": 200000.0,
            "emergencyFundMonthsTarget": 6.0
          }
        }
        """

        let data = try XCTUnwrap(v1Json.data(using: .utf8))
        let (envelope, photoRestored) = try BackupExportService.shared.parseBackupWithMetadata(data: data)

        XCTAssertFalse(photoRestored)
        XCTAssertEqual(envelope.version, 2)
        XCTAssertEqual(envelope.subcategories.count, FinancialCategory.defaultSubcategories.count)
        XCTAssertTrue(envelope.debts.isEmpty)
        XCTAssertTrue(envelope.recurringRules.isEmpty)
        XCTAssertTrue(envelope.impulseCooldowns.isEmpty)
        XCTAssertTrue(envelope.p2pRules.isEmpty)
        XCTAssertTrue(envelope.customParserRules.isEmpty)
        XCTAssertTrue(envelope.deletedTransactionHashes.isEmpty)

        // Verify v1 model defaults populated safely
        XCTAssertEqual(envelope.accounts.first?.type, .debitCard)
        XCTAssertEqual(envelope.accounts.first?.isArchived, false)

        let tx = try XCTUnwrap(envelope.transactions.first)
        XCTAssertNil(tx.subcategoryId)
        XCTAssertNil(tx.splitParentId)
        XCTAssertFalse(tx.isAutoCaptured)
        XCTAssertNil(tx.mccCode)

        let budget = try XCTUnwrap(envelope.budgets.first)
        XCTAssertEqual(budget.rolloverAmount, 0.0)
        XCTAssertEqual(budget.effectiveLimit, 150000.0)

        XCTAssertEqual(envelope.userProfile.name, "Айдос")
        XCTAssertEqual(envelope.userProfile.avatarPreset, "kz_monogram")
        XCTAssertEqual(envelope.userProfile.themeMode, .system)
        XCTAssertEqual(envelope.userProfile.workingHoursPerWeek, 40)
        XCTAssertTrue(envelope.userProfile.enableTimeCostLens)
        XCTAssertEqual(envelope.userProfile.roundUpStep, 500)
        XCTAssertEqual(envelope.userProfile.autoLockTimeoutSeconds, 60)
        XCTAssertFalse(envelope.userProfile.isPrivacyModeEnabled)
        XCTAssertTrue(envelope.userProfile.showNavLabels)
    }

    func testBackupParseResultV1VsV2FractionalDatesBase64WhitespaceAndPartialAndroid() throws {
        // 1. v1 JSON -> wasMigratedFromV1 == true
        let v1MinimalJson = """
        {
          "version": 1,
          "exportDate": "2026-04-01T12:00:00Z",
          "accounts": [],
          "transactions": [],
          "categories": [],
          "goals": [],
          "budgets": [],
          "leaks": [],
          "userProfile": { "name": "V1 User" }
        }
        """
        let v1Result = try BackupExportService.shared.parseBackupResult(data: try XCTUnwrap(v1MinimalJson.data(using: .utf8)))
        XCTAssertTrue(v1Result.wasMigratedFromV1)
        XCTAssertEqual(v1Result.envelope.version, 2)
        XCTAssertEqual(v1Result.envelope.subcategories.count, FinancialCategory.defaultSubcategories.count)

        // 2. v2 JSON with empty subcategories & fractional-second ISO-8601 date -> wasMigratedFromV1 == false
        let v2Json = """
        {
          "version": 2,
          "exportDate": "2026-04-01T12:00:00.123Z",
          "accounts": [],
          "transactions": [],
          "categories": [],
          "subcategories": [],
          "goals": [],
          "budgets": [],
          "leaks": [],
          "userProfile": { "name": "V2 User" }
        }
        """
        let v2Result = try BackupExportService.shared.parseBackupResult(data: try XCTUnwrap(v2Json.data(using: .utf8)))
        XCTAssertFalse(v2Result.wasMigratedFromV1)
        XCTAssertEqual(v2Result.envelope.version, 2)
        XCTAssertTrue(v2Result.envelope.subcategories.isEmpty)

        var utcCal = Calendar(identifier: .gregorian)
        utcCal.timeZone = TimeZone(secondsFromGMT: 0)!
        var expectedComps = DateComponents()
        expectedComps.year = 2026
        expectedComps.month = 4
        expectedComps.day = 1
        expectedComps.hour = 12
        expectedComps.minute = 0
        expectedComps.second = 0
        let expectedEpoch = utcCal.date(from: expectedComps)!.timeIntervalSince1970 + 0.123
        XCTAssertEqual(v2Result.envelope.exportDate.timeIntervalSince1970, expectedEpoch, accuracy: 0.005)

        // 3. Base64 whitespace/newlines tolerance in AES-256-GCM decryption
        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: [Account(name: "Kaspi Gold", balance: 100_000)],
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            goals: [],
            budgets: [],
            leaks: [],
            userProfile: UserProfile(name: "Whitespace Base64 User")
        )
        let password = "WhitespaceTolerance!2026"
        let encryptedData = try BackupExportService.shared.exportEncryptedBackupData(envelope: envelope, password: password)
        var rawDict = try XCTUnwrap(try JSONSerialization.jsonObject(with: encryptedData) as? [String: Any])
        for field in ["salt", "iv", "ciphertext"] {
            let b64 = try XCTUnwrap(rawDict[field] as? String)
            let mid = b64.index(b64.startIndex, offsetBy: b64.count / 2)
            rawDict[field] = "  " + String(b64[..<mid]) + "\n  " + String(b64[mid...]) + "\r\n"
        }
        let whitespaceEncryptedData = try JSONSerialization.data(withJSONObject: rawDict)
        let decryptedResult = try BackupExportService.shared.parseBackupResult(data: whitespaceEncryptedData, password: password)
        XCTAssertFalse(decryptedResult.wasMigratedFromV1)
        XCTAssertEqual(decryptedResult.envelope.userProfile.name, "Whitespace Base64 User")

        // 4. Partial Android backup format detection (integer IDs, no "user" key)
        let partialGoalsPayload: [String: Any] = [
            "goals": [
                [
                    "id": 30,
                    "title": "Astana Trip",
                    "targetAmount": 300_000.0,
                    "currentAmount": 120_000.0,
                    "currency": "KZT",
                    "isCompleted": false
                ]
            ]
        ]
        let partialGoalsData = try JSONSerialization.data(withJSONObject: partialGoalsPayload)
        let partialGoalsResult = try BackupExportService.shared.parseBackupResult(data: partialGoalsData)
        XCTAssertFalse(partialGoalsResult.wasMigratedFromV1)
        XCTAssertEqual(partialGoalsResult.envelope.goals.count, 1)
        XCTAssertEqual(partialGoalsResult.envelope.goals.first?.title, "Astana Trip")

        let partialRulesPayload: [String: Any] = [
            "custom_parser_rules": [
                [
                    "id": 90,
                    "name": "Block OTP",
                    "sourceFilter": "kaspi",
                    "pattern": "[BLOCK] Код подтверждения",
                    "transactionType": "EXPENSE",
                    "isEnabled": true,
                    "priority": 100,
                    "matchCount": 4
                ]
            ]
        ]
        let partialRulesData = try JSONSerialization.data(withJSONObject: partialRulesPayload)
        let partialRulesResult = try BackupExportService.shared.parseBackupResult(data: partialRulesData)
        XCTAssertFalse(partialRulesResult.wasMigratedFromV1)
        XCTAssertEqual(partialRulesResult.envelope.customParserRules.count, 1)
        XCTAssertEqual(partialRulesResult.envelope.customParserRules.first?.action, .block)
    }

    // MARK: - AES-256-GCM Encrypted Backups & Wire Format

    func testEncryptedBackupRoundTripAndWireFormat() throws {
        let acc = Account(name: "Kaspi Gold", bankName: "Kaspi Bank", accountNumber: "*4821", balance: 450_000.0)
        let debt = Debt(personName: "Тимур", initialAmount: 30_000.0, currentAmount: 15_000.0, type: .lent, createdAt: fixedNow)
        let rule = CustomParserRule(name: "Test Rule", pattern: "Покупка {amount} {currency} в {merchant}", createdAt: fixedNow)
        let cooldown = ImpulseCooldown(title: "Headphones", targetAmount: 85_000.0, createdAt: fixedNow)
        let p2p = P2PRule(contactPattern: "Арман Б.", categoryId: FinancialCategory.idFood, lastUsedDate: fixedNow)
        let recurring = RecurringRule(accountId: acc.id, title: "Netflix", amount: 4990.0, nextDueDate: fixedNow, categoryId: FinancialCategory.idEntertainment)

        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: [acc],
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            goals: [],
            budgets: [],
            leaks: [],
            userProfile: UserProfile(name: "Тест", themeMode: .dark, appLanguage: .kk),
            subcategories: FinancialCategory.defaultSubcategories,
            debts: [debt],
            recurringRules: [recurring],
            impulseCooldowns: [cooldown],
            p2pRules: [p2p],
            customParserRules: [rule],
            deletedTransactionHashes: ["abc123"]
        )

        let password = "DapterStrongPassword!2026"
        let encryptedData = try BackupExportService.shared.exportEncryptedBackupData(envelope: envelope, password: password)

        // Verify exact Android BackupManager.kt wire format
        let rawObj = try JSONSerialization.jsonObject(with: encryptedData) as? [String: Any]
        let dict = try XCTUnwrap(rawObj)
        XCTAssertEqual(dict["version"] as? Int, 2)
        XCTAssertEqual(dict["encrypted"] as? Bool, true)

        let saltB64 = try XCTUnwrap(dict["salt"] as? String)
        let ivB64 = try XCTUnwrap(dict["iv"] as? String)
        let cipherB64 = try XCTUnwrap(dict["ciphertext"] as? String)

        let saltData = try XCTUnwrap(Data(base64Encoded: saltB64))
        let ivData = try XCTUnwrap(Data(base64Encoded: ivB64))
        let cipherAndTag = try XCTUnwrap(Data(base64Encoded: cipherB64))

        XCTAssertEqual(saltData.count, BackupExportService.saltLengthBytes)
        XCTAssertEqual(ivData.count, BackupExportService.ivLengthBytes)
        let rawPlainJson = try BackupExportService.shared.exportJsonData(envelope: envelope)
        XCTAssertEqual(cipherAndTag.count, rawPlainJson.count + BackupExportService.gcmTagLengthBytes)

        // Decrypt with wrong password -> error
        XCTAssertThrowsError(try BackupExportService.shared.parseBackupWithMetadata(data: encryptedData, password: "WrongPassword")) { error in
            guard case BackupExportError.invalidPasswordOrCorruptedData = error else {
                XCTFail("Expected invalidPasswordOrCorruptedData, got \(error)")
                return
            }
        }

        // Decrypt with empty password -> passwordRequired
        XCTAssertThrowsError(try BackupExportService.shared.parseBackupWithMetadata(data: encryptedData, password: nil)) { error in
            guard case BackupExportError.passwordRequired = error else {
                XCTFail("Expected passwordRequired, got \(error)")
                return
            }
        }

        // Round-trip restore
        let (restored, _) = try BackupExportService.shared.parseBackupWithMetadata(data: encryptedData, password: password)
        XCTAssertEqual(restored.version, 2)
        XCTAssertEqual(restored.userProfile.name, "Тест")
        XCTAssertEqual(restored.userProfile.themeMode, .dark)
        XCTAssertEqual(restored.userProfile.appLanguage, .kk)
        XCTAssertEqual(restored.debts.count, 1)
        XCTAssertEqual(restored.debts.first?.personName, "Тимур")
        XCTAssertEqual(restored.recurringRules.count, 1)
        XCTAssertEqual(restored.impulseCooldowns.count, 1)
        XCTAssertEqual(restored.p2pRules.count, 1)
        XCTAssertEqual(restored.customParserRules.count, 1)
        XCTAssertEqual(restored.deletedTransactionHashes, ["abc123"])
    }

    func testAutoBackup5CopyRotationInTempDirectory() throws {
        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: [Account(name: "Kaspi Gold", balance: 100_000)],
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            goals: [],
            budgets: [],
            leaks: [],
            userProfile: UserProfile(name: "Rotation User")
        )

        // Pre-seed 6 older timestamped backup files so rotation does not rely on wall-clock sleeps
        let olderNames = [
            "Dapter_AutoBackup_20250101_000001.json",
            "Dapter_AutoBackup_20250101_000002.json",
            "Dapter_AutoBackup_20250101_000003.json",
            "Dapter_AutoBackup_20250101_000004.json",
            "Dapter_AutoBackup_20250101_000005.json",
            "Dapter_AutoBackup_20250101_000006.json"
        ]
        for name in olderNames {
            let url = tempDir.appendingPathComponent(name)
            try Data("{}".utf8).write(to: url)
        }

        let createdUrl = try BackupExportService.shared.performAutoBackup(
            envelope: envelope,
            in: tempDir,
            password: "auto-backup-secret",
            maxCopies: 5
        )

        let remainingFiles = try FileManager.default.contentsOfDirectory(
            at: tempDir,
            includingPropertiesForKeys: nil,
            options: [.skipsHiddenFiles]
        ).map { $0.lastPathComponent }

        XCTAssertEqual(remainingFiles.count, 5)
        XCTAssertTrue(remainingFiles.contains(createdUrl.lastPathComponent))
        XCTAssertFalse(remainingFiles.contains("Dapter_AutoBackup_20250101_000001.json"))
        XCTAssertFalse(remainingFiles.contains("Dapter_AutoBackup_20250101_000002.json"))
        XCTAssertTrue(remainingFiles.contains("Dapter_AutoBackup_20250101_000006.json"))

        // Verify newly written auto-backup is valid AES-256-GCM payload
        let writtenData = try Data(contentsOf: createdUrl)
        let (decoded, _) = try BackupExportService.shared.parseBackupWithMetadata(data: writtenData, password: "auto-backup-secret")
        XCTAssertEqual(decoded.userProfile.name, "Rotation User")
    }

    // MARK: - Android BackupManager.kt JSON Import

    func testAndroidBackupImportMappingAndForeignKeys() throws {
        // 1x1 PNG base64 for photo restoration verification
        let samplePhotoBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        let txTimestampMs: Int64 = 1_789_000_000_000
        let deadlineMs: Int64 = 1_795_000_000_000
        let dueMs: Int64 = 1_791_000_000_000

        let androidPayload: [String: Any] = [
            "createdAt": txTimestampMs,
            "user": [
                "name": "Данияр",
                "avatarPreset": "kz_ornament",
                "themeMode": "DARK",
                "photoBase64": samplePhotoBase64
            ],
            "accounts": [
                [
                    "id": 1,
                    "name": "Kaspi Gold",
                    "type": "DEBIT_CARD",
                    "bankBrand": "kaspi",
                    "lastFourDigits": "4821",
                    "balance": 320_000.0,
                    "currency": "KZT",
                    "colorHex": "#F14635",
                    "isArchived": false
                ]
            ],
            "categories": [
                [
                    "id": 10,
                    "name": "Кафе и рестораны",
                    "type": "EXPENSE",
                    "keywords": "coffee, starbucks, кофе",
                    "iconName": "local_cafe",
                    "colorHex": "#10B981"
                ]
            ],
            "subcategories": [
                [
                    "id": 100,
                    "categoryId": 10,
                    "name": "Кофейни",
                    "keywords": "starbucks, espresso",
                    "iconName": "local_cafe"
                ]
            ],
            "transactions": [
                [
                    "id": 500,
                    "accountId": 1,
                    "categoryId": 10,
                    "subcategoryId": 100,
                    "merchant": "Starbucks Almaty",
                    "amount": 2_450.0,
                    "currency": "KZT",
                    "type": "EXPENSE",
                    "timestamp": txTimestampMs,
                    "note": "Morning latte",
                    "tagsString": "coffee, morning",
                    "isAutoCaptured": true
                ]
            ],
            "budgets": [
                [
                    "id": 20,
                    "categoryId": 10,
                    "amountLimit": 45_000.0,
                    "rolloverAmount": 5_000.0,
                    "monthKey": "2026-09"
                ]
            ],
            "goals": [
                [
                    "id": 30,
                    "title": "Astana Trip",
                    "targetAmount": 300_000.0,
                    "currentAmount": 120_000.0,
                    "currency": "KZT",
                    "deadlineMillis": deadlineMs,
                    "iconName": "savings",
                    "isCompleted": false
                ]
            ],
            "debts": [
                [
                    "id": 40,
                    "counterpartyName": "Мади",
                    "counterpartyPhone": "+77015550011",
                    "direction": "BORROWED",
                    "principalAmount": 50_000.0,
                    "paidAmount": 15_000.0,
                    "currency": "KZT",
                    "dueDateMillis": dueMs,
                    "createdAt": txTimestampMs,
                    "isClosed": false,
                    "note": "Shared ticket",
                    "linkedAccountId": 1,
                    "reminderEnabled": true
                ]
            ],
            "custom_parser_rules": [
                [
                    "id": 90,
                    "name": "Block OTP",
                    "sourceFilter": "kaspi",
                    "pattern": "[BLOCK] Код подтверждения",
                    "transactionType": "EXPENSE",
                    "targetAccountId": 1,
                    "defaultCategoryId": 10,
                    "isEnabled": true,
                    "priority": 100,
                    "matchCount": 4,
                    "createdAt": txTimestampMs
                ]
            ]
        ]

        let androidData = try JSONSerialization.data(withJSONObject: androidPayload)
        let (envelope, photoRestored) = try BackupExportService.shared.parseBackupWithMetadata(
            data: androidData,
            password: nil,
            documentsDirectory: tempDir
        )

        XCTAssertTrue(photoRestored)
        XCTAssertEqual(envelope.userProfile.name, "Данияр")
        XCTAssertEqual(envelope.userProfile.avatarPreset, "kz_ornament")
        XCTAssertEqual(envelope.userProfile.themeMode, .dark)
        XCTAssertEqual(envelope.userProfile.avatarPhotoFileName, "user_avatar.jpg")
        XCTAssertTrue(FileManager.default.fileExists(atPath: tempDir.appendingPathComponent("user_avatar.jpg").path))

        let acc = try XCTUnwrap(envelope.accounts.first)
        XCTAssertEqual(acc.type, .debitCard)
        XCTAssertEqual(acc.bankName, "Kaspi Bank")
        XCTAssertEqual(acc.accountNumber, "*4821")

        let cat = try XCTUnwrap(envelope.categories.first)
        XCTAssertEqual(cat.keywords, ["coffee", "starbucks", "кофе"])
        XCTAssertEqual(cat.icon, "cup.and.saucer.fill")

        let sub = try XCTUnwrap(envelope.subcategories.first)
        XCTAssertEqual(sub.categoryId, cat.id)

        let tx = try XCTUnwrap(envelope.transactions.first)
        XCTAssertEqual(tx.title, "Starbucks Almaty")
        XCTAssertEqual(tx.accountId, acc.id)
        XCTAssertEqual(tx.categoryId, cat.id)
        XCTAssertEqual(tx.subcategoryId, sub.id)
        XCTAssertEqual(tx.tags, ["coffee", "morning"])
        XCTAssertTrue(tx.isAutoCaptured)
        XCTAssertEqual(tx.date.timeIntervalSince1970, Double(txTimestampMs) / 1000.0, accuracy: 0.01)

        let budget = try XCTUnwrap(envelope.budgets.first)
        XCTAssertEqual(budget.categoryId, cat.id)
        XCTAssertEqual(budget.monthlyLimit, 45_000.0)
        XCTAssertEqual(budget.rolloverAmount, 5_000.0)
        XCTAssertEqual(budget.effectiveLimit, 50_000.0)

        let goal = try XCTUnwrap(envelope.goals.first)
        XCTAssertEqual(goal.targetDate?.timeIntervalSince1970 ?? 0, Double(deadlineMs) / 1000.0, accuracy: 0.01)

        let debt = try XCTUnwrap(envelope.debts.first)
        XCTAssertEqual(debt.personName, "Мади")
        XCTAssertEqual(debt.type, .borrowed)
        XCTAssertEqual(debt.initialAmount, 50_000.0)
        XCTAssertEqual(debt.currentAmount, 35_000.0)
        XCTAssertEqual(debt.paidAmount, 15_000.0)
        XCTAssertEqual(debt.linkedAccountId, acc.id)
        XCTAssertFalse(debt.isSettled)

        let parserRule = try XCTUnwrap(envelope.customParserRules.first)
        XCTAssertEqual(parserRule.action, .block)
        XCTAssertEqual(parserRule.targetAccountId, acc.id)
        XCTAssertEqual(parserRule.defaultCategoryId, cat.id)
        XCTAssertEqual(parserRule.matchCount, 4)
    }

    // MARK: - SecurityService & ShakeDetector

    func testSecurityServicePinLifecycleAndAutoLock() {
        let security = SecurityService()
        security.clearPin()
        XCTAssertFalse(security.isPinSet())
        XCTAssertFalse(security.isSecurityEnabled)
        XCTAssertFalse(security.isLocked)

        security.setPin("2580")
        XCTAssertTrue(security.isPinSet())
        XCTAssertTrue(security.isSecurityEnabled)
        XCTAssertFalse(security.isLocked)

        security.lock()
        XCTAssertTrue(security.isLocked)
        XCTAssertFalse(security.verifyPin("0000"))
        XCTAssertTrue(security.isLocked)
        XCTAssertTrue(security.verifyPin("2580"))
        XCTAssertFalse(security.isLocked)

        // Change PIN
        security.setPin("7391")
        XCTAssertFalse(security.verifyPin("2580"))
        XCTAssertTrue(security.verifyPin("7391"))

        // Whitespace/newline trimming consistency between setPin and verifyPin
        security.setPin("  4821\n")
        security.lock()
        XCTAssertTrue(security.isLocked)
        XCTAssertFalse(security.verifyPin("   "))
        XCTAssertTrue(security.verifyPin(" 4821 \t\n"))
        XCTAssertFalse(security.isLocked)
        security.setPin("7391")

        // Deterministic auto-lock timeout
        security.autoLockTimeoutSeconds = 30
        let t0 = fixedNow!
        security.recordUserActivity(at: t0)
        XCTAssertFalse(security.onAppForegrounded(now: t0.addingTimeInterval(25)))
        XCTAssertFalse(security.isLocked)
        XCTAssertTrue(security.onAppForegrounded(now: t0.addingTimeInterval(31)))
        XCTAssertTrue(security.isLocked)

        // Background + immediate foreground does not lock before timeout
        XCTAssertTrue(security.verifyPin("7391"))
        security.onAppBackgrounded()
        XCTAssertFalse(security.onAppForegrounded(now: Date().addingTimeInterval(5)))

        // Remove PIN
        security.clearPin()
        XCTAssertFalse(security.isPinSet())
        XCTAssertFalse(security.isSecurityEnabled)
        XCTAssertFalse(security.isLocked)
    }

    func testShakeDetectorAccelerationThresholds() {
        // Gravity at rest (~1.0g) must not trigger
        XCTAssertFalse(ShakeDetector.isShakeAcceleration(x: 0.0, y: 0.0, z: -1.0))
        // Moderate motion (~1.73g < 2.4g) must not trigger
        XCTAssertFalse(ShakeDetector.isShakeAcceleration(x: 1.0, y: 1.0, z: 1.0))
        // Strong shake (~2.55g >= 2.4g) must trigger
        XCTAssertTrue(ShakeDetector.isShakeAcceleration(x: 2.0, y: 1.5, z: 0.5))
        // Exact boundary 2.4g triggers
        XCTAssertTrue(ShakeDetector.isShakeAcceleration(x: 2.4, y: 0.0, z: 0.0, thresholdG: 2.4))
        // Non-finite or invalid thresholds safely return false
        XCTAssertFalse(ShakeDetector.isShakeAcceleration(x: .nan, y: 3.0, z: 0.0))
        XCTAssertFalse(ShakeDetector.isShakeAcceleration(x: 3.0, y: 0.0, z: 0.0, thresholdG: 0.0))
        XCTAssertFalse(ShakeDetector.isShakeAcceleration(x: 3.0, y: 0.0, z: 0.0, thresholdG: -1.0))
    }
}
