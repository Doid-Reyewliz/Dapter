//
//  DeviceRamAdvisor.swift
//  Dapter (iOS - Liquid Glass)
//
//  Computes device RAM recommendations for local AI model profiles and manages
//  imported GGUF/MLX model files in AppStorageManager.localModelsDirectory.
//

import Foundation

public enum ModelCompatibilityStatus: String, Codable, Hashable, Sendable {
    case recommended = "recommended"
    case compatible = "compatible"
    case heavyWarning = "heavyWarning"
}

public struct InstalledLocalModel: Identifiable, Hashable, Sendable {
    public var id: String { fileName }
    public var fileName: String
    public var fileURL: URL
    public var sizeBytes: Int64
    public var profile: LocalAiModelProfile?

    public init(
        fileName: String,
        fileURL: URL,
        sizeBytes: Int64,
        profile: LocalAiModelProfile?
    ) {
        self.fileName = fileName
        self.fileURL = fileURL
        self.sizeBytes = sizeBytes
        self.profile = profile
    }
}

public enum DeviceRamAdvisorError: Error, LocalizedError, Sendable {
    case invalidModelFile(String)
    case copyFailed(String)

    public var errorDescription: String? {
        switch self {
        case .invalidModelFile(let msg): return msg
        case .copyFailed(let msg): return msg
        }
    }
}

public final class DeviceRamAdvisor: Sendable {
    public static let shared = DeviceRamAdvisor()
    public static let supportedModelExtensions: Set<String> = [
        "gguf", "bin", "safetensors", "mlx"
    ]
    private static let bytesPerGb: Double = 1024.0 * 1024.0 * 1024.0

    public init() {}

    // MARK: - RAM Calculations

    public static func totalDeviceRamGb(
        physicalMemoryBytes: UInt64 = ProcessInfo.processInfo.physicalMemory
    ) -> Int {
        guard physicalMemoryBytes > 0 else { return 8 }
        let gb = Int((Double(physicalMemoryBytes) / bytesPerGb).rounded())
        return max(2, gb)
    }

    public func totalDeviceRamGb(
        physicalMemoryBytes: UInt64 = ProcessInfo.processInfo.physicalMemory
    ) -> Int {
        Self.totalDeviceRamGb(physicalMemoryBytes: physicalMemoryBytes)
    }

    public static func recommendedProfile(forRamGb totalRamGb: Int) -> LocalAiModelProfile {
        if totalRamGb >= 12 {
            return .gemma4_e4b
        } else if totalRamGb >= 8 {
            return .gemma4_e2b
        } else if totalRamGb >= 6 {
            return .qwen3_1_7b_int4
        } else {
            return .qwen3_0_6b_int4
        }
    }

    public func recommendedProfile(
        physicalMemoryBytes: UInt64 = ProcessInfo.processInfo.physicalMemory
    ) -> LocalAiModelProfile {
        Self.recommendedProfile(forRamGb: Self.totalDeviceRamGb(physicalMemoryBytes: physicalMemoryBytes))
    }

    public static func isHeavyForDevice(_ profile: LocalAiModelProfile, totalRamGb: Int) -> Bool {
        totalRamGb < profile.minRecommendedRamGb
    }

    public static func compatibilityStatus(
        for profile: LocalAiModelProfile,
        totalRamGb: Int
    ) -> ModelCompatibilityStatus {
        if isHeavyForDevice(profile, totalRamGb: totalRamGb) {
            return .heavyWarning
        }
        if recommendedProfile(forRamGb: totalRamGb) == profile {
            return .recommended
        }
        return .compatible
    }

    public func compatibilityStatus(
        for profile: LocalAiModelProfile,
        physicalMemoryBytes: UInt64 = ProcessInfo.processInfo.physicalMemory
    ) -> ModelCompatibilityStatus {
        let ramGb = Self.totalDeviceRamGb(physicalMemoryBytes: physicalMemoryBytes)
        return Self.compatibilityStatus(for: profile, totalRamGb: ramGb)
    }

    // MARK: - Local Model File Management

    public func listInstalledModels(modelsDirectory: URL? = nil) -> [InstalledLocalModel] {
        let dir = modelsDirectory ?? AppStorageManager.shared.localModelsDirectory()
        let fm = FileManager.default
        guard let contents = try? fm.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: [.isRegularFileKey, .fileSizeKey],
            options: [.skipsHiddenFiles]
        ) else {
            return []
        }

        return contents.compactMap { url -> InstalledLocalModel? in
            let values = try? url.resourceValues(forKeys: [.isRegularFileKey, .fileSizeKey])
            guard values?.isRegularFile == true else { return nil }
            let ext = url.pathExtension.lowercased()
            guard Self.supportedModelExtensions.contains(ext) else { return nil }
            let size = Int64(values?.fileSize ?? 0)
            let name = url.lastPathComponent
            return InstalledLocalModel(
                fileName: name,
                fileURL: url,
                sizeBytes: size,
                profile: LocalAiModelProfile.fromFileName(name)
            )
        }
        .sorted { $0.fileName.localizedCaseInsensitiveCompare($1.fileName) == .orderedAscending }
    }

    @discardableResult
    public func importLocalModel(
        from sourceURL: URL,
        modelsDirectory: URL? = nil
    ) throws -> InstalledLocalModel {
        let ext = sourceURL.pathExtension.lowercased()
        guard Self.supportedModelExtensions.contains(ext) else {
            throw DeviceRamAdvisorError.invalidModelFile("Unsupported model extension: .\(ext)")
        }

        let fm = FileManager.default
        let accessed = sourceURL.startAccessingSecurityScopedResource()
        defer {
            if accessed {
                sourceURL.stopAccessingSecurityScopedResource()
            }
        }

        guard fm.fileExists(atPath: sourceURL.path) else {
            throw DeviceRamAdvisorError.invalidModelFile("Model file does not exist.")
        }

        let targetDir = modelsDirectory ?? AppStorageManager.shared.localModelsDirectory()
        var dirValues = URLResourceValues()
        dirValues.isExcludedFromBackup = true
        var mutableDir = targetDir
        try? mutableDir.setResourceValues(dirValues)

        let rawName = sourceURL.lastPathComponent
        let sanitizedName = rawName.replacingOccurrences(
            of: "[^A-Za-z0-9._-]",
            with: "_",
            options: .regularExpression
        )
        let targetName = sanitizedName.isEmpty ? "imported-model.\(ext)" : sanitizedName
        var destURL = targetDir.appendingPathComponent(targetName)

        if fm.fileExists(atPath: destURL.path) {
            try fm.removeItem(at: destURL)
        }

        do {
            try fm.copyItem(at: sourceURL, to: destURL)
        } catch {
            throw DeviceRamAdvisorError.copyFailed(error.localizedDescription)
        }

        var fileValues = URLResourceValues()
        fileValues.isExcludedFromBackup = true
        try? destURL.setResourceValues(fileValues)

        let attrs = try? fm.attributesOfItem(atPath: destURL.path)
        let size = (attrs?[.size] as? NSNumber)?.int64Value ?? 0

        return InstalledLocalModel(
            fileName: targetName,
            fileURL: destURL,
            sizeBytes: size,
            profile: LocalAiModelProfile.fromFileName(targetName)
        )
    }

    @discardableResult
    public func deleteLocalModel(fileName: String, modelsDirectory: URL? = nil) -> Bool {
        AppStorageManager.shared.deleteLocalAiModel(fileName: fileName, modelsDirectory: modelsDirectory)
    }

    @discardableResult
    public func deleteAllLocalModels(modelsDirectory: URL? = nil) -> Int64 {
        AppStorageManager.shared.deleteAllLocalAiModels(modelsDirectory: modelsDirectory)
    }
}
