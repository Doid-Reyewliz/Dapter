//
//  DapterRootView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Root application shell hosting the 4-tab Liquid Glass dock, dynamic ThemeMode,
//  scenePhase auto-lock & 5-copy auto-backup, Shake-to-Privacy, URL & AppIntents routing,
//  Lock Screen overlay, Spotlight tutorial, and all M3/M4 hierarchical routes.
//

import SwiftUI

public struct DapterRootView: View {
    @Environment(AppState.self) private var appState
    @Environment(FinanceStore.self) private var store
    @Environment(\.scenePhase) private var scenePhase

    @State private var securityService = SecurityService.shared
    @State private var capturedMessageBanner: String? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var shouldShowLockScreen: Bool {
        securityService.isLocked || !appState.isAppUnlocked
    }

    public var body: some View {
        ZStack(alignment: .bottom) {
            // 1. Adaptive Ambient Liquid Mesh Background
            LiquidMeshBackground()
                .ignoresSafeArea()

            // 2. Active Primary Tab Content (4 Primary Tabs)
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
                    // Fallback if legacy state selects .settings; primary dock uses AppRoute.settings
                    SettingsView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .safeAreaInset(edge: .bottom) {
                Color.clear.frame(height: 76)
            }

            // 3. Floating 4-Tab Liquid Glass Dock
            if !shouldShowLockScreen {
                LiquidGlassTabBar(selectedTab: Bindable(appState).selectedTab)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }

            // 4. AppIntents / Shortcut Capture Toast Banner
            if let banner = capturedMessageBanner {
                VStack {
                    HStack(spacing: 10) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        Text(banner)
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .lineLimit(2)
                        Spacer()
                        Button {
                            withAnimation { capturedMessageBanner = nil }
                        } label: {
                            Image(systemName: "xmark")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .liquidGlass(cornerRadius: 18, strokeColor: LiquidGlassTheme.Colors.emerald.opacity(0.4))
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                    Spacer()
                }
                .transition(.move(edge: .top).combined(with: .opacity))
            }

            // 5. Spotlight Tutorial Overlay
            if appState.isShowingSpotlightTutorial && !shouldShowLockScreen {
                SpotlightTutorialOverlay(isPresented: Bindable(appState).isShowingSpotlightTutorial)
                    .zIndex(90)
                    .transition(.opacity)
            }

            // 6. PIN & Biometric Lock Screen Overlay
            if shouldShowLockScreen {
                LockScreenOverlayView {
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        appState.isAppUnlocked = true
                    }
                }
                .zIndex(100)
                .transition(.opacity)
            }
        }
        .sheet(isPresented: Bindable(appState).isShowingRapidAddSheet) {
            RapidTransactionSheet()
                .presentationDetents([.fraction(0.88), .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: Bindable(appState).isShowingStatementImportSheet) {
            RouteSheetContainer {
                BankIntegrationView()
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .sheet(item: Bindable(appState).activeRoute) { route in
            routeDestinationView(for: route)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
        }
        .preferredColorScheme(appState.themeMode.colorScheme)
        .onAppear {
            syncStateFromStore()
            processPendingIntentAction()
            startShakeObserverIfActive()
        }
        .onChange(of: store.userProfile.themeMode) { _, newTheme in
            if appState.themeMode != newTheme {
                appState.themeMode = newTheme
            }
        }
        .onChange(of: appState.themeMode) { _, newTheme in
            if store.userProfile.themeMode != newTheme {
                store.userProfile.themeMode = newTheme
                store.saveChanges()
            }
        }
        .onChange(of: appState.selectedLanguage) { _, newLang in
            if store.userProfile.appLanguage != newLang {
                store.userProfile.appLanguage = newLang
                store.saveChanges()
                store.syncWidgetSnapshot(language: newLang)
            }
        }
        .onChange(of: appState.isPrivacyModeEnabled) { _, newPrivacy in
            if store.userProfile.isPrivacyModeEnabled != newPrivacy {
                store.userProfile.isPrivacyModeEnabled = newPrivacy
                store.saveChanges()
            }
        }
        .onChange(of: appState.pendingIntentAction) { _, _ in
            processPendingIntentAction()
        }
        .onChange(of: scenePhase) { _, newPhase in
            handleScenePhaseChange(newPhase)
        }
        .onOpenURL { url in
            handleIncomingURL(url)
        }
    }

    // MARK: - Route Resolution
    @ViewBuilder
    private func routeDestinationView(for route: AppRoute) -> some View {
        switch route {
        case .aiChat:
            ChatView()
        case .settings:
            RouteSheetContainer { SettingsView() }
        case .debts:
            RouteSheetContainer { DebtsView() }
        case .categories:
            RouteSheetContainer { CategoriesView() }
        case .banks:
            RouteSheetContainer { BankIntegrationView() }
        case .parserRules:
            RouteSheetContainer { ParserRulesView() }
        case .receiptScanner:
            RouteSheetContainer { ReceiptScannerView() }
        case .monthlyRecap:
            RouteSheetContainer { MonthlyRecapView() }
        case .inboxZero:
            RouteSheetContainer { InboxZeroSwipeView() }
        case .addTransaction:
            RapidTransactionSheet()
                .presentationBackground(.clear)
        case .transactionDetail(let tx):
            RouteSheetContainer(showsCloseButton: true) { TransactionDetailView(transaction: tx) }
        case .editProfile:
            RouteSheetContainer { EditProfileSheet() }
        }
    }

    // MARK: - Lifecycle, Auto-Lock, Auto-Backup & Shake-to-Privacy
    private func syncStateFromStore() {
        appState.themeMode = store.userProfile.themeMode
        appState.selectedLanguage = store.userProfile.appLanguage
        appState.isPrivacyModeEnabled = store.userProfile.isPrivacyModeEnabled
        securityService.autoLockTimeoutSeconds = store.userProfile.autoLockTimeoutSeconds
        appState.isAppUnlocked = !securityService.isLocked
    }

    private func handleScenePhaseChange(_ phase: ScenePhase) {
        switch phase {
        case .background:
            securityService.onAppBackgrounded()
            securityService.stopShakeDetection()
            store.syncWidgetSnapshot(language: appState.selectedLanguage)
            let storeRef = store
            Task.detached(priority: .utility) {
                await MainActor.run {
                    _ = storeRef.performAutoBackup()
                }
            }
        case .inactive:
            securityService.stopShakeDetection()
        case .active:
            let didLock = securityService.onAppForegrounded()
            if didLock || securityService.isLocked {
                appState.isAppUnlocked = false
            }
            startShakeObserverIfActive()
            store.syncWidgetSnapshot(language: appState.selectedLanguage)
            processPendingIntentAction()
        @unknown default:
            break
        }
    }

    private func startShakeObserverIfActive() {
        securityService.startShakeDetection(
            thresholdG: ShakeDetector.defaultThresholdG,
            debounceMs: 700
        ) {
            Task { @MainActor in
                HapticFeedback.medium()
                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                    AppState.shared.isPrivacyModeEnabled.toggle()
                }
            }
        }
    }

    // MARK: - AppIntents & URL Deep Links
    private func processPendingIntentAction() {
        guard let action = appState.pendingIntentAction else { return }
        switch action {
        case .openAiChat:
            appState.pendingIntentAction = nil
            appState.openRoute(.aiChat)
        case .quickAdd:
            // RapidTransactionSheet consumes pendingIntentAction for prefilling amount/title
            appState.isShowingRapidAddSheet = true
        case .captureMessage(let text, let bankHint):
            appState.pendingIntentAction = nil
            if let tx = store.ingestNotificationMessage(text, source: .sms, bankHint: bankHint, language: appState.selectedLanguage) {
                HapticFeedback.success()
                let formatted = CurrencyService.shared.format(amount: tx.amount, currency: tx.currency)
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    capturedMessageBanner = "\(tx.title) • \(formatted)"
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 3.5) {
                    withAnimation {
                        capturedMessageBanner = nil
                    }
                }
            } else {
                appState.openRoute(.parserRules)
            }
        }
    }

    private func handleIncomingURL(_ url: URL) {
        guard url.scheme?.lowercased() == "dapter" else { return }
        let host = (url.host ?? "").lowercased()
        let path = url.path.lowercased()
        let target = host.isEmpty ? path.trimmingCharacters(in: CharacterSet(charactersIn: "/")) : host

        switch target {
        case "ai-chat", "chat", "ai":
            appState.openRoute(.aiChat)
        case "quick-add", "add", "add-transaction":
            if let comps = URLComponents(url: url, resolvingAgainstBaseURL: false),
               let items = comps.queryItems {
                let amountVal = items.first(where: { $0.name == "amount" })?.value.flatMap { Double($0) }
                let titleVal = items.first(where: { $0.name == "title" })?.value
                if amountVal != nil || titleVal != nil {
                    appState.pendingIntentAction = .quickAdd(amount: amountVal, title: titleVal)
                }
            }
            appState.isShowingRapidAddSheet = true
        case "transactions":
            appState.selectedTab = .transactions
        case "analytics":
            appState.selectedTab = .analytics
        case "budgets", "goals":
            appState.selectedTab = .budgets
        case "debts":
            appState.openRoute(.debts)
        case "categories":
            appState.openRoute(.categories)
        case "banks", "import":
            appState.openRoute(.banks)
        case "rules", "parser-rules":
            appState.openRoute(.parserRules)
        case "scanner", "receipt-scanner":
            appState.openRoute(.receiptScanner)
        case "recap", "monthly-recap":
            appState.openRoute(.monthlyRecap)
        case "inbox", "inbox-zero":
            appState.openRoute(.inboxZero)
        case "settings":
            appState.openRoute(.settings)
        default:
            appState.selectedTab = .dashboard
        }
    }
}

// MARK: - Sheet Route Navigation Container
private struct RouteSheetContainer<Content: View>: View {
    @Environment(\.dismiss) private var dismiss
    let showsCloseButton: Bool
    @ViewBuilder let content: () -> Content

    init(showsCloseButton: Bool = false, @ViewBuilder content: @escaping () -> Content) {
        self.showsCloseButton = showsCloseButton
        self.content = content
    }

    var body: some View {
        NavigationStack {
            ZStack {
                LiquidMeshBackground()
                    .ignoresSafeArea()
                content()
            }
            .toolbar {
                if showsCloseButton {
                    ToolbarItem(placement: .cancellationAction) {
                        Button {
                            HapticFeedback.light()
                            dismiss()
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 22))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
