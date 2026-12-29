//
//  DapterAppIntents.swift
//  Dapter (iOS - Liquid Glass)
//
//  Apple Shortcuts & Siri AppIntents integration (iOS 17+ / macOS 14+):
//  - QuickAddExpenseIntent: opens RapidTransactionSheet via AppState.shared.pendingIntentAction
//  - CaptureBankMessageIntent: ingests SMS/Push message locally into FinanceStore.shared
//  - DapterShortcutsProvider: registers App Shortcuts phrases with Siri & Shortcuts app
//

import Foundation

#if canImport(AppIntents)
import AppIntents

public struct QuickAddExpenseIntent: AppIntent {
    public static var title: LocalizedStringResource = "Quick Add Expense"
    public static var description = IntentDescription("Open Dapter to quickly record a new expense.")
    public static var openAppWhenRun: Bool = true

    @Parameter(title: "Amount")
    public var amount: Double?

    @Parameter(title: "Merchant or Title")
    public var titleText: String?

    public init() {}

    public init(amount: Double? = nil, titleText: String? = nil) {
        self.amount = amount
        self.titleText = titleText
    }

    @MainActor
    public func perform() async throws -> some IntentResult {
        AppState.shared.pendingIntentAction = .quickAdd(amount: amount, title: titleText)
        AppState.shared.isShowingRapidAddSheet = true
        return .result()
    }
}

public struct CaptureBankMessageIntent: AppIntent {
    public static var title: LocalizedStringResource = "Capture Bank Message"
    public static var description = IntentDescription("Parse a bank SMS or notification message locally on device and save it to Dapter.")
    public static var openAppWhenRun: Bool = false

    @Parameter(title: "Bank Message Text")
    public var messageText: String

    @Parameter(title: "Bank Hint")
    public var bankHint: String?

    public init() {
        self.messageText = ""
    }

    public init(messageText: String, bankHint: String? = nil) {
        self.messageText = messageText
        self.bankHint = bankHint
    }

    @MainActor
    public func perform() async throws -> some IntentResult & ProvidesDialog {
        let trimmed = messageText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return .result(dialog: "No bank message text provided.")
        }

        if let captured = FinanceStore.shared.ingestNotificationMessage(
            trimmed,
            source: .sms,
            bankHint: bankHint
        ) {
            let formatted = CurrencyService.shared.format(amount: captured.amount, currency: captured.currency)
            return .result(dialog: "Recorded \(captured.title): \(formatted)")
        }

        AppState.shared.pendingIntentAction = .captureMessage(text: trimmed, bankHint: bankHint)
        return .result(dialog: "Message queued in Dapter for review.")
    }
}

public struct DapterShortcutsProvider: AppShortcutsProvider {
    public static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: QuickAddExpenseIntent(),
            phrases: [
                "Add expense in \(.applicationName)",
                "Quick expense in \(.applicationName)"
            ],
            shortTitle: "Quick Expense",
            systemImageName: "plus.circle.fill"
        )
        AppShortcut(
            intent: CaptureBankMessageIntent(),
            phrases: [
                "Capture bank message in \(.applicationName)",
                "Log bank SMS in \(.applicationName)"
            ],
            shortTitle: "Capture Bank SMS",
            systemImageName: "message.badge.filled.fill"
        )
    }
}
#endif
