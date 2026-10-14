//
//  BackupExportView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Backup and Data Export hub featuring full JSON snapshot creation,
//  CSV export for Excel analysis, database restoration, and data safety verification.
//

import SwiftUI

public struct BackupExportView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var showingExportSuccessToast: Bool = false
    @State private var toastMessage: String = ""
    @State private var isShowingClearConfirmation: Bool = false
    @State private var isShowingRestoreAlert: Bool = false
    @State private var restoreJsonInput: String = ""
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        VStack(spacing: 20) {
            // 1. Database Overview Stats Card
            LiquidGlassCard(
                title: appState.selectedLanguage == .ru ? "Локальная база данных" : "Local Database",
                subtitle: appState.selectedLanguage == .ru ? "Все записи хранятся на вашем iPhone" : "Stored locally on your device",
                icon: "internaldrive.fill",
                iconColor: LiquidGlassTheme.Colors.cyan
            ) {
                HStack(spacing: 12) {
                    DataStatMiniBadge(count: store.transactions.count, title: loc.navTransactions)
                    DataStatMiniBadge(count: store.accounts.count, title: "Счета")
                    DataStatMiniBadge(count: store.goals.count, title: "Цели")
                    DataStatMiniBadge(count: store.budgets.count, title: "Бюджеты")
                }
            }
            
            // 2. Export Actions Bento Card
            LiquidGlassCard(
                title: loc.dataSection,
                subtitle: appState.selectedLanguage == .ru ? "Экспорт и резервное копирование" : "Export & Backup",
                icon: "square.and.arrow.up.fill",
                iconColor: LiquidGlassTheme.Colors.indigo
            ) {
                VStack(spacing: 10) {
                    // Export CSV
                    Button(action: handleExportCsv) {
                        HStack(spacing: 12) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(LiquidGlassTheme.Colors.emerald.opacity(0.15))
                                    .frame(width: 36, height: 36)
                                Image(systemName: "tablecells")
                                    .font(.system(size: 16))
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            }
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(loc.exportCsvTransactions)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                Text("Excel, Google Таблицы, Numbers")
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            Image(systemName: "arrow.down.doc.fill")
                                .font(.system(size: 14))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        }
                        .padding(12)
                        .background(Color.white.opacity(0.04))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                    
                    // Backup JSON
                    Button(action: handleBackupJson) {
                        HStack(spacing: 12) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(LiquidGlassTheme.Colors.cyan.opacity(0.15))
                                    .frame(width: 36, height: 36)
                                Image(systemName: "doc.badge.gearshape.fill")
                                    .font(.system(size: 16))
                                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            }
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(loc.exportJsonBackup)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                Text(appState.selectedLanguage == .ru ? "Полный снимок базы Dapter" : "Full Dapter snapshot")
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            Image(systemName: "arrow.down.doc.fill")
                                .font(.system(size: 14))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        }
                        .padding(12)
                        .background(Color.white.opacity(0.04))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                    
                    // Restore JSON
                    Button(action: {
                        isShowingRestoreAlert = true
                    }) {
                        HStack(spacing: 12) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(LiquidGlassTheme.Colors.purple.opacity(0.15))
                                    .frame(width: 36, height: 36)
                                Image(systemName: "arrow.clockwise.icloud.fill")
                                    .font(.system(size: 16))
                                    .foregroundStyle(LiquidGlassTheme.Colors.purple)
                            }
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(loc.importJsonBackup)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                Text(appState.selectedLanguage == .ru ? "Восстановить базу из бэкапа" : "Restore from snapshot")
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            Image(systemName: "chevron.right")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        }
                        .padding(12)
                        .background(Color.white.opacity(0.04))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                }
            }
            
            // 3. Danger Zone / Reset
            LiquidGlassCard(
                title: appState.selectedLanguage == .ru ? "Опасная зона" : "Danger Zone",
                subtitle: appState.selectedLanguage == .ru ? "Управление хранилищем" : "Storage management",
                icon: "exclamationmark.triangle.fill",
                iconColor: LiquidGlassTheme.Colors.crimson,
                strokeColor: LiquidGlassTheme.Colors.crimson.opacity(0.3)
            ) {
                Button(action: {
                    HapticFeedback.warning()
                    isShowingClearConfirmation = true
                }) {
                    HStack {
                        Image(systemName: "trash.fill")
                            .font(.system(size: 14))
                        Text(loc.clearAllData)
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(LiquidGlassTheme.Colors.crimson.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(LiquidGlassTheme.Colors.crimson.opacity(0.35), lineWidth: 0.8)
                    )
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.97))
            }
        }
        .confirmationDialog(
            loc.clearAllData,
            isPresented: $isShowingClearConfirmation,
            titleVisibility: .visible
        ) {
            Button(appState.selectedLanguage == .ru ? "Сбросить и восстановить демо-данные" : "Reset to Demo Data", role: .destructive) {
                HapticFeedback.heavy()
                store.loadKazakhstanDemoData()
                showToast(appState.selectedLanguage == .ru ? "Данные успешно сброшены" : "Data reset complete")
            }
            Button(loc.cancel, role: .cancel) {}
        } message: {
            Text(appState.selectedLanguage == .ru ? "Это действие перезапишет все текущие операции демонстрационным набором данных для Казахстана." : "This will replace current entries with standard demo data.")
        }
    }
    
    // MARK: - Actions
    
    private func handleExportCsv() {
        let csv = store.exportCsv()
        #if os(iOS)
        UIPasteboard.general.string = csv
        #endif
        HapticFeedback.success()
        showToast(appState.selectedLanguage == .ru ? "CSV скопирован в буфер обмена!" : "CSV copied to clipboard!")
    }
    
    private func handleBackupJson() {
        if let json = try? store.exportJson() {
            #if os(iOS)
            UIPasteboard.general.string = json
            #endif
            HapticFeedback.success()
            showToast(appState.selectedLanguage == .ru ? "JSON бэкап скопирован в буфер!" : "JSON backup copied to clipboard!")
        }
    }
    
    private func showToast(_ msg: String) {
        toastMessage = msg
        showingExportSuccessToast = true
    }
}

// MARK: - Mini Badge Subview
private struct DataStatMiniBadge: View {
    let count: Int
    let title: String
    
    var body: some View {
        VStack(spacing: 3) {
            Text("\(count)")
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(Color.white)
            
            Text(title)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(Color.white.opacity(0.04))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
