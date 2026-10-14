//
//  DapterRootView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//

import SwiftUI

public struct DapterRootView: View {
    @Environment(AppState.self) private var appState
    @Environment(FinanceStore.self) private var store
    
    public init() {}
    
    public var body: some View {
        ZStack(alignment: .bottom) {
            // Ambient Liquid Mesh Background (glows & refracts through frosted glass)
            LiquidMeshBackground()
                .ignoresSafeArea()
            
            // Main Content Area
            Group {
                switch appState.selectedTab {
                case .dashboard:
                    DashboardView()
                case .transactions:
                    TransactionsView()
                case .analytics:
                    AnalyticsView()
                case .budgets:
                    BudgetsAndGoalsView()
                case .settings:
                    SettingsView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            // Leave bottom space for the floating liquid tab dock
            .safeAreaInset(edge: .bottom) {
                Color.clear.frame(height: 72)
            }
            
            // Floating Liquid Glass Tab Bar Dock
            LiquidGlassTabBar(selectedTab: Bindable(appState).selectedTab)
                .padding(.horizontal, 20)
                .padding(.bottom, 12)
        }
        .sheet(isPresented: Bindable(appState).isShowingRapidAddSheet) {
            RapidTransactionSheet()
                .presentationDetents([.fraction(0.85), .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: Bindable(appState).isShowingStatementImportSheet) {
            StatementImportSheet()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .preferredColorScheme(.dark) // Liquid Glass thrives on dark ambient backgrounds
    }
}

// MARK: - Statement Import Sheet (Placeholder/Connector)
public struct StatementImportSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    @State private var isImporting = false
    @State private var importResult: String? = nil
    
    public init() {}
    
    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()
            
            VStack(spacing: 24) {
                // Header
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(appState.selectedLanguage == .ru ? "Импорт выписки" : (appState.selectedLanguage == .kk ? "Үзінді көшірмені импорттау" : "Import Bank Statement"))
                            .font(.system(size: 22, weight: .bold, design: .rounded))
                            .foregroundColor(.white)
                        
                        Text(appState.selectedLanguage == .ru ? "100% офлайн парсинг PDF и CSV файлов" : "100% offline parsing of PDF & CSV statements")
                            .font(.system(size: 13))
                            .foregroundColor(LiquidGlassColors.textSecondary)
                    }
                    Spacer()
                    Button {
                        HapticFeedback.light()
                        dismiss()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundColor(LiquidGlassColors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 24)
                
                // Supported Banks Grid
                VStack(alignment: .leading, spacing: 12) {
                    Text(appState.selectedLanguage == .ru ? "Поддерживаемые банки Казахстана" : "Supported Kazakhstan Banks")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(LiquidGlassColors.textSecondary)
                        .padding(.horizontal, 20)
                    
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            BankBadge(name: "Kaspi Bank", color: Color(hex: "#F14635"), icon: "creditcard.fill")
                            BankBadge(name: "Freedom Bank", color: Color(hex: "#059669"), icon: "shield.fill")
                            BankBadge(name: "Halyk Bank", color: Color(hex: "#008853"), icon: "building.columns.fill")
                            BankBadge(name: "ForteBank", color: Color(hex: "#8B1E41"), icon: "sparkles")
                            BankBadge(name: "BCC.KZ", color: Color(hex: "#00965E"), icon: "star.fill")
                            BankBadge(name: "Bereke Bank", color: Color(hex: "#0A84FF"), icon: "checkmark.seal.fill")
                        }
                        .padding(.horizontal, 20)
                    }
                }
                
                // File Drop / Selection Area
                VStack(spacing: 16) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .stroke(style: StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
                            .foregroundColor(Color.white.opacity(0.2))
                            .background(Color.white.opacity(0.04))
                            .frame(height: 140)
                        
                        VStack(spacing: 10) {
                            Image(systemName: "doc.viewfinder.fill")
                                .font(.system(size: 40))
                                .foregroundStyle(
                                    LinearGradient(
                                        colors: [LiquidGlassColors.accentCyan, LiquidGlassColors.accentIndigo],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                            
                            Text(appState.selectedLanguage == .ru ? "Выберите PDF или CSV файл выписки" : "Select PDF or CSV bank statement")
                                .font(.system(size: 15, weight: .medium))
                                .foregroundColor(.white)
                            
                            Text("Kaspi, Freedom, Halyk, BCC, Forte")
                                .font(.system(size: 12))
                                .foregroundColor(LiquidGlassColors.textMuted)
                        }
                    }
                    .padding(.horizontal, 20)
                    .onTapGesture {
                        HapticFeedback.medium()
                        simulateStatementImport()
                    }
                    
                    if let result = importResult {
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundColor(LiquidGlassColors.accentEmerald)
                            Text(result)
                                .font(.system(size: 14, weight: .medium))
                                .foregroundColor(.white)
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(LiquidGlassColors.accentEmerald.opacity(0.15))
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(LiquidGlassColors.accentEmerald.opacity(0.3), lineWidth: 1))
                    }
                }
                
                // iOS Push / Shortcuts Automation Tip
                HStack(alignment: .top, spacing: 14) {
                    Image(systemName: "lightbulb.max.fill")
                        .font(.system(size: 20))
                        .foregroundColor(LiquidGlassColors.accentAmber)
                    
                    VStack(alignment: .leading, spacing: 4) {
                        Text(appState.selectedLanguage == .ru ? "Автоматический учет на iOS" : "Automated capture on iOS")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                        
                        Text(appState.selectedLanguage == .ru ? "Настройте Apple Команду (Shortcuts) по триггеру получения SMS/Push для мгновенной передачи в Dapter." : "Set up Apple Shortcuts triggered by bank SMS/push notifications for instant entry into Dapter.")
                            .font(.system(size: 12))
                            .foregroundColor(LiquidGlassColors.textSecondary)
                    }
                }
                .padding(16)
                .background(Color.white.opacity(0.05))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .stroke(Color.white.opacity(0.1), lineWidth: 1)
                )
                .padding(.horizontal, 20)
                
                Spacer()
            }
        }
    }
    
    private func simulateStatementImport() {
        isImporting = true
        HapticFeedback.success()
        
        let sampleKaspiStatement = """
        Выписка по Kaspi Gold за период 01.09.2026 - 30.09.2026
        Номер счета: KZ24458A000012345678
        02.09.2026 14:20; Покупка; Magnum Supermarket; -14500.00 KZT; Баланс: 485500.00 KZT; *4821
        05.09.2026 09:15; Покупка; Yandex Go; -2400.00 KZT; Баланс: 483100.00 KZT; *4821
        10.09.2026 19:40; Покупка; Coffee Boom; -3200.00 KZT; Баланс: 479900.00 KZT; *4821
        15.09.2026 11:00; Зачисление зарплаты; ТОО "Tech Innovations"; +750000.00 KZT; Баланс: 1229900.00 KZT; *4821
        """
        
        let parsedCount = store.importStatement(text: sampleKaspiStatement)
        importResult = appState.selectedLanguage == .ru ? "Успешно распознано и добавлено операций: \(parsedCount)" : "Successfully parsed & added \(parsedCount) transactions"
        isImporting = false
    }
}

public struct BankBadge: View {
    let name: String
    let color: Color
    let icon: String
    
    public var body: some View {
        HStack(spacing: 8) {
            Circle()
                .fill(color)
                .frame(width: 10, height: 10)
            
            Text(name)
                .font(.system(size: 13, weight: .medium))
                .foregroundColor(.white)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(Color.white.opacity(0.07))
        .clipShape(Capsule())
        .overlay(
            Capsule()
                .stroke(Color.white.opacity(0.12), lineWidth: 1)
        )
    }
}
