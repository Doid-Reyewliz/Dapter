//
//  BackupExportService.swift
//  Dapter (iOS - Liquid Glass)
//
//  Full JSON database backup & restore and CSV transaction exporter with Excel UTF-8 BOM support.
//

import Foundation

// MARK: - Backup Envelope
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
    
    public init(
        version: Int = 1,
        exportDate: Date = Date(),
        appVersion: String = "1.0.0 (Liquid Glass)",
        accounts: [Account],
        transactions: [Transaction],
        categories: [FinancialCategory],
        goals: [FinancialGoal],
        budgets: [CategoryBudget],
        leaks: [SubscriptionLeak],
        userProfile: UserProfile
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
}

// MARK: - Backup and Export Service
public final class BackupExportService: Sendable {
    public static let shared = BackupExportService()
    
    public init() {}
    
    // MARK: - JSON Export
    public func createBackupEnvelope(
        accounts: [Account],
        transactions: [Transaction],
        categories: [FinancialCategory],
        goals: [FinancialGoal],
        budgets: [CategoryBudget],
        leaks: [SubscriptionLeak],
        userProfile: UserProfile
    ) -> DapterBackupEnvelope {
        DapterBackupEnvelope(
            accounts: accounts,
            transactions: transactions,
            categories: categories,
            goals: goals,
            budgets: budgets,
            leaks: leaks,
            userProfile: userProfile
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
    
    // MARK: - JSON Restore
    public func parseBackup(data: Data) throws -> DapterBackupEnvelope {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        return try decoder.decode(DapterBackupEnvelope.self, data: data)
    }
    
    // MARK: - CSV Export
    /// Exports transactions to CSV with RFC 4180 escaping and UTF-8 BOM for Microsoft Excel
    public func exportCsv(
        transactions: [Transaction],
        accounts: [Account],
        categories: [FinancialCategory]
    ) -> String {
        let accountsMap = Dictionary(uniqueKeysWithValues: accounts.map { ($0.id, $0.name) })
        let categoriesMap = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, $0.name) })
        
        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd HH:mm"
        
        var csvLines: [String] = []
        // Header
        csvLines.append("Date,Type,Category,Amount,Currency,Account,Merchant,Note")
        
        for tx in transactions {
            let dateStr = dateFormatter.string(from: tx.date)
            let typeStr = tx.type.displayNameRu
            let catName = categoriesMap[tx.categoryId] ?? "Прочее"
            let amountStr = String(format: "%.2f", tx.amount)
            let accName = accountsMap[tx.accountId] ?? "Основной счет"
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
            print("Failed to write temporary export file: \(error)")
            return nil
        }
    }
}
