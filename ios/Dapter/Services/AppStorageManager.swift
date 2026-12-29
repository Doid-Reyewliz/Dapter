//
//  AppStorageManager.swift
//  Dapter (iOS - Liquid Glass)
//
//  Measures on-device storage footprint across FinanceStore DB + chat history,
//  excluded-from-backup AI models, caches, and backups, with safe cleanup tools.
//

import Foundation

// MARK: - Storage Breakdown & Report Models
public struct AppStorageBreakdown: Equatable, Hashable, Sendable {
    public var databaseBytes: Int64
    public var aiModelsBytes: Int64
    public var cacheBytes: Int64
    public var backupsBytes: Int64
    public var transactionCount: Int
    public var rawTextBytes: Int64
    public var rawTextCount: Int

    public var totalBytes: Int64 {
        databaseBytes + aiModelsBytes + cacheBytes + backupsBytes
    }

    public init(
        databaseBytes: Int64 = 0,
        aiModelsBytes: Int64 = 0,
        cacheBytes: Int64 = 0,
        backupsBytes: Int64 = 0,
        transactionCount: Int = 0,
        rawTextBytes: Int64 = 0,
        rawTextCount: Int = 0
    ) {
        self.databaseBytes = databaseBytes
        self.aiModelsBytes = aiModelsBytes
        self.cacheBytes = cacheBytes
        self.backupsBytes = backupsBytes
        self.transactionCount = transactionCount
        self.rawTextBytes = rawTextBytes
        self.rawTextCount = rawTextCount
    }
}

public struct StorageOptimizationReport: Equatable, Hashable, Sendable {
    public var clearedCacheBytes: Int64
    public var prunedRawTextCount: Int
    public var reclaimedDatabaseBytes: Int64

    public init(
        clearedCacheBytes: Int64 = 0,
        prunedRawTextCount: Int = 0,
        reclaimedDatabaseBytes: Int64 = 0
    ) {
        self.clearedCacheBytes = clearedCacheBytes
        self.prunedRawTextCount = prunedRawTextCount
        self.reclaimedDatabaseBytes = reclaimedDatabaseBytes
    }
}

// MARK: - App Storage Manager
public final class AppStorageManager: Sendable {
    public static let shared = AppStorageManager()
    public static let aiModelsFolderName = "ai_models"

    public init() {}

    /// Canonical directory for optional local GGUF/MLX model files, excluded from iCloud Backup.
    @discardableResult
    public func localModelsDirectory(baseDirectory: URL? = nil) -> URL {
        let root: URL
        if let baseDirectory {
            root = baseDirectory
        } else {
            root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        }

        var modelsDir = root.appendingPathComponent(Self.aiModelsFolderName, isDirectory: true)
        try? FileManager.default.createDirectory(at: modelsDir, withIntermediateDirectories: true)

        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? modelsDir.setResourceValues(values)

        return modelsDir
    }

    public func measureBreakdown(
        store: FinanceStore,
        baseDirectory: URL? = nil,
        cacheDirectory: URL? = nil,
        modelsDirectory: URL? = nil
    ) -> AppStorageBreakdown {
        let docsDir = baseDirectory ?? store.getDocumentsDirectory()
        let dbFileURL = docsDir.appendingPathComponent(FinanceStore.persistenceFileName)
        let dbBytes = fileSize(at: dbFileURL)

        let resolvedModelsDir = modelsDirectory ?? localModelsDirectory(baseDirectory: baseDirectory)
        let aiModelsBytes = Self.measureDirectoryBytes(at: resolvedModelsDir)

        let cacheBytes: Int64
        if let cacheDirectory {
            cacheBytes = Self.measureDirectoryBytes(at: cacheDirectory)
        } else {
            let sysCache = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
            let appTempCache = FileManager.default.temporaryDirectory.appendingPathComponent("dapter_cache", isDirectory: true)
            cacheBytes = (sysCache.map { Self.measureDirectoryBytes(at: $0) } ?? 0)
                + Self.measureDirectoryBytes(at: appTempCache)
        }

        let autoBackupsDir = docsDir.appendingPathComponent("auto_backups", isDirectory: true)
        var backupsBytes = Self.measureDirectoryBytes(at: autoBackupsDir)
        let topLevelItems = (try? FileManager.default.contentsOfDirectory(
            at: docsDir,
            includingPropertiesForKeys: [.fileSizeKey],
            options: [.skipsHiddenFiles]
        )) ?? []
        for item in topLevelItems {
            let name = item.lastPathComponent
            if (name.hasPrefix("Dapter_Backup_") || name.hasPrefix("Dapter_AutoBackup_")) && name.hasSuffix(".json") {
                backupsBytes += fileSize(at: item)
            }
        }

        var rawTextCount = 0
        var rawTextBytes: Int64 = 0
        for tx in store.transactions {
            if let raw = tx.rawNotificationText, !raw.isEmpty {
                rawTextCount += 1
                rawTextBytes += Int64(raw.utf8.count)
            }
        }

        return AppStorageBreakdown(
            databaseBytes: dbBytes,
            aiModelsBytes: aiModelsBytes,
            cacheBytes: cacheBytes,
            backupsBytes: backupsBytes,
            transactionCount: store.transactions.count,
            rawTextBytes: rawTextBytes,
            rawTextCount: rawTextCount
        )
    }

    @discardableResult
    public func clearCaches(cacheDirectory: URL? = nil) -> Int64 {
        var targets: [URL] = []
        if let cacheDirectory {
            targets.append(cacheDirectory)
        } else {
            if let sysCache = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first {
                targets.append(sysCache)
            }
            let appTempCache = FileManager.default.temporaryDirectory.appendingPathComponent("dapter_cache", isDirectory: true)
            if FileManager.default.fileExists(atPath: appTempCache.path) {
                targets.append(appTempCache)
            }
        }

        var freed: Int64 = 0
        for root in targets {
            guard let children = try? FileManager.default.contentsOfDirectory(
                at: root,
                includingPropertiesForKeys: nil,
                options: []
            ) else {
                continue
            }
            for child in children {
                let size = Self.measureDirectoryBytes(at: child)
                if (try? FileManager.default.removeItem(at: child)) != nil {
                    freed += size
                }
            }
        }
        return freed
    }

    @discardableResult
    public func optimizeUserData(
        store: FinanceStore,
        rawSmsMaxAgeDays: Int = 90,
        baseDirectory: URL? = nil,
        cacheDirectory: URL? = nil,
        now: Date = Date()
    ) -> StorageOptimizationReport {
        let storeDocsDir = store.getDocumentsDirectory()
        let storeDbURL = storeDocsDir.appendingPathComponent(FinanceStore.persistenceFileName)
        let dbBefore = fileSize(at: storeDbURL)

        let clearedCache = clearCaches(cacheDirectory: cacheDirectory)
        let prunedCount = store.pruneOldRawTexts(olderThanDays: rawSmsMaxAgeDays, now: now)
        if prunedCount == 0 {
            store.saveChanges()
        }

        let dbAfter = fileSize(at: storeDbURL)
        let reclaimedDb = max(0, dbBefore - dbAfter)

        if let baseDirectory,
           baseDirectory.standardizedFileURL != storeDocsDir.standardizedFileURL,
           FileManager.default.fileExists(atPath: storeDbURL.path) {
            let mirrorDbURL = baseDirectory.appendingPathComponent(FinanceStore.persistenceFileName)
            if FileManager.default.fileExists(atPath: mirrorDbURL.path) {
                try? FileManager.default.removeItem(at: mirrorDbURL)
                try? FileManager.default.copyItem(at: storeDbURL, to: mirrorDbURL)
            }
        }

        return StorageOptimizationReport(
            clearedCacheBytes: clearedCache,
            prunedRawTextCount: prunedCount,
            reclaimedDatabaseBytes: reclaimedDb
        )
    }

    @discardableResult
    public func deleteLocalAiModel(fileName: String, modelsDirectory: URL? = nil) -> Bool {
        let cleanName = (fileName as NSString).lastPathComponent.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanName.isEmpty else { return false }
        let dir = modelsDirectory ?? localModelsDirectory()
        let fileURL = dir.appendingPathComponent(cleanName)
        guard FileManager.default.fileExists(atPath: fileURL.path) else { return false }
        do {
            try FileManager.default.removeItem(at: fileURL)
            return true
        } catch {
            return false
        }
    }

    @discardableResult
    public func deleteAllLocalAiModels(modelsDirectory: URL? = nil) -> Int64 {
        let dir = modelsDirectory ?? localModelsDirectory()
        guard let children = try? FileManager.default.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: nil,
            options: [.skipsHiddenFiles]
        ) else {
            return 0
        }
        var freed: Int64 = 0
        for child in children {
            let size = Self.measureDirectoryBytes(at: child)
            if (try? FileManager.default.removeItem(at: child)) != nil {
                freed += size
            }
        }
        return freed
    }

    public static func formatBytes(_ bytes: Int64) -> String {
        let safe = max(0, bytes)
        let posix = Locale(identifier: "en_US_POSIX")
        if safe >= 1_073_741_824 {
            return String(format: "%.2f GB", locale: posix, Double(safe) / 1_073_741_824.0)
        } else if safe >= 1_048_576 {
            return String(format: "%.1f MB", locale: posix, Double(safe) / 1_048_576.0)
        } else if safe >= 1_024 {
            return String(format: "%.0f KB", locale: posix, Double(safe) / 1_024.0)
        } else {
            return "\(safe) B"
        }
    }

    public func formatBytes(_ bytes: Int64) -> String {
        Self.formatBytes(bytes)
    }

    public static func measureDirectoryBytes(at url: URL) -> Int64 {
        let fm = FileManager.default
        var isDir: ObjCBool = false
        guard fm.fileExists(atPath: url.path, isDirectory: &isDir) else {
            return 0
        }
        if !isDir.boolValue {
            let attrs = try? fm.attributesOfItem(atPath: url.path)
            return (attrs?[.size] as? NSNumber)?.int64Value ?? 0
        }
        guard let enumerator = fm.enumerator(
            at: url,
            includingPropertiesForKeys: [.isRegularFileKey, .fileSizeKey],
            options: [],
            errorHandler: nil
        ) else {
            return 0
        }
        var total: Int64 = 0
        for case let itemURL as URL in enumerator {
            if let values = try? itemURL.resourceValues(forKeys: [.isRegularFileKey, .fileSizeKey]),
               values.isRegularFile == true,
               let size = values.fileSize {
                total += Int64(size)
            }
        }
        return total
    }

    private func fileSize(at url: URL) -> Int64 {
        guard FileManager.default.fileExists(atPath: url.path) else { return 0 }
        let attrs = try? FileManager.default.attributesOfItem(atPath: url.path)
        return (attrs?[.size] as? NSNumber)?.int64Value ?? 0
    }
}
