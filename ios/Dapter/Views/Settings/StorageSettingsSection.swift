//
//  StorageSettingsSection.swift
//  Dapter (iOS - Liquid Glass)
//
//  Live on-device storage footprint breakdown (Database & Chat, Local AI Models,
//  Caches, Backups) + one-tap Clear Cache, Optimize (90-day raw SMS prune),
//  and Manage Local Models controls.
//

import SwiftUI

public struct StorageSettingsSection: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public let onOpenModelCatalog: (() -> Void)?

    @State private var breakdown = AppStorageBreakdown()
    @State private var isBusy: Bool = false
    @State private var statusMessage: String? = nil

    public init(onOpenModelCatalog: (() -> Void)? = nil) {
        self.onOpenModelCatalog = onOpenModelCatalog
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        LiquidGlassCard(
            title: loc.storageSectionTitle,
            subtitle: "\(loc.storageFootprintTitle): \(AppStorageManager.formatBytes(breakdown.totalBytes))",
            icon: "internaldrive.fill",
            iconColor: LiquidGlassTheme.Colors.indigo
        ) {
            VStack(spacing: 12) {
                storageMetricRow(
                    label: loc.storageDatabaseLabel,
                    value: AppStorageManager.formatBytes(breakdown.databaseBytes)
                )

                storageMetricRow(
                    label: loc.storageAiModelsLabel,
                    value: breakdown.aiModelsBytes > 0
                        ? AppStorageManager.formatBytes(breakdown.aiModelsBytes)
                        : loc.storageNotInstalled
                )

                storageMetricRow(
                    label: loc.storageCacheLabel,
                    value: AppStorageManager.formatBytes(breakdown.cacheBytes)
                )

                storageMetricRow(
                    label: loc.storageBackupsLabel,
                    value: AppStorageManager.formatBytes(breakdown.backupsBytes)
                )

                Divider().opacity(0.25)

                HStack(spacing: 10) {
                    LiquidGlassButton(
                        title: loc.storageOptimizeDb,
                        icon: "sparkles",
                        isLoading: isBusy
                    ) {
                        runOptimize()
                    }
                    .disabled(isBusy)

                    LiquidGlassButton(
                        title: loc.storageClearCache,
                        icon: "trash.slash.fill",
                        style: .secondary
                    ) {
                        runClearCache()
                    }
                    .disabled(isBusy)
                }

                if let onOpenModelCatalog {
                    Button {
                        HapticFeedback.light()
                        onOpenModelCatalog()
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "cpu")
                                .font(.system(size: 13, weight: .semibold))
                            Text(loc.storageManageModels)
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.system(size: 11, weight: .semibold))
                        }
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(LiquidGlassTheme.Colors.cyan.opacity(0.12))
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .buttonStyle(PlainButtonStyle())
                }

                if let statusMessage {
                    Text(statusMessage)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
        }
        .onAppear {
            refreshBreakdown()
        }
        .onChange(of: store.transactions.count) { _, _ in
            refreshBreakdown()
        }
        .onChange(of: store.chatMessages.count) { _, _ in
            refreshBreakdown()
        }
    }

    private func storageMetricRow(label: String, value: String) -> some View {
        HStack {
            Text(label)
                .font(.system(size: 13))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .lineLimit(1)
            Spacer(minLength: 8)
            Text(value)
                .font(.system(size: 13, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
        }
    }

    private func refreshBreakdown() {
        breakdown = AppStorageManager.shared.measureBreakdown(store: store)
    }

    private func runClearCache() {
        isBusy = true
        let freed = AppStorageManager.shared.clearCaches()
        refreshBreakdown()
        isBusy = false
        statusMessage = "\(loc.storageClearCache): \(AppStorageManager.formatBytes(freed))"
        HapticFeedback.success()
    }

    private func runOptimize() {
        isBusy = true
        let report = AppStorageManager.shared.optimizeUserData(store: store, rawSmsMaxAgeDays: 90)
        refreshBreakdown()
        isBusy = false
        let totalFreed = report.clearedCacheBytes + report.reclaimedDatabaseBytes
        statusMessage = "\(loc.storageOptimizeDb): \(AppStorageManager.formatBytes(totalFreed))"
        HapticFeedback.success()
    }
}
