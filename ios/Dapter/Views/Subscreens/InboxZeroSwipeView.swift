//
//  InboxZeroSwipeView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Inbox Zero Swipe Triage for uncategorized / auto-captured transactions:
//  - Swipe right to Confirm, swipe left to Exclude, tap Change Category for LearnCategoryEngine
//  - 2-tier undo banner ("Only this one" vs "Undo all")
//  - Honest "All Caught Up!" empty state
//

import SwiftUI

public struct InboxZeroSwipeView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var dragOffset: CGSize = .zero
    @State private var isShowingCategoryPicker: Bool = false

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var queue: [Transaction] {
        store.transactions
            .filter { tx in
                !tx.isVerifiedFromStatement &&
                tx.splitParentId == nil &&
                (tx.isAutoCaptured || tx.categoryId == FinancialCategory.idOther || tx.subcategoryId == nil)
            }
            .sorted { $0.date > $1.date }
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            VStack(spacing: 16) {
                headerBar
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                if let move = store.lastLearnedMove {
                    twoTierUndoBanner(move)
                        .padding(.horizontal, 20)
                }

                Spacer(minLength: 4)

                if let current = queue.first {
                    triageCardStack(current)
                        .padding(.horizontal, 20)

                    actionBar(current)
                        .padding(.horizontal, 20)
                        .padding(.bottom, 16)
                } else {
                    emptyCaughtUpCard
                        .padding(.horizontal, 20)
                    Spacer()
                }
            }
        }
        .sheet(isPresented: $isShowingCategoryPicker) {
            if let current = queue.first {
                InboxCategoryPickerSheet(transaction: current)
                    .presentationDetents([.large])
                    .presentationDragIndicator(.visible)
                    .presentationBackground(.clear)
            }
        }
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.inboxZeroTitle)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(queueCountSubtitle)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            Button {
                HapticFeedback.light()
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.system(size: 26))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }

    private var queueCountSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Осталось проверить: \(queue.count)"
        case .kk: return "Тексеру қалды: \(queue.count)"
        case .en: return "Remaining to review: \(queue.count)"
        }
    }

    // MARK: - 2-Tier Undo Banner

    private func twoTierUndoBanner(_ move: LearnedCategoryMove) -> some View {
        LiquidGlassCard(strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.45)) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 8) {
                    Image(systemName: "sparkles")
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    Text(learnedSummaryText(move))
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                }

                HStack(spacing: 8) {
                    if !move.movedPastTransactions.isEmpty {
                        Button {
                            HapticFeedback.light()
                            store.revertLastLearnedMoveToSingle()
                        } label: {
                            Text(loc.onlyThisOne)
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }

                    Button {
                        HapticFeedback.medium()
                        store.undoLastLearnedMove()
                    } label: {
                        Text(loc.undoAction)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(PlainButtonStyle())

                    Spacer()
                }
            }
        }
    }

    private func learnedSummaryText(_ move: LearnedCategoryMove) -> String {
        let extra = move.movedPastTransactions.count
        let cat = loc.localizeCategory(move.targetCategoryName)
        switch appState.selectedLanguage {
        case .ru:
            return extra > 0
                ? "\(move.merchant) -> \(cat) (+ ещё \(extra) прошлых)"
                : "\(move.merchant) -> \(cat)"
        case .kk:
            return extra > 0
                ? "\(move.merchant) -> \(cat) (+ тағы \(extra) бұрынғы)"
                : "\(move.merchant) -> \(cat)"
        case .en:
            return extra > 0
                ? "\(move.merchant) -> \(cat) (+\(extra) past matched)"
                : "\(move.merchant) -> \(cat)"
        }
    }

    // MARK: - Swipe Card

    private func triageCardStack(_ tx: Transaction) -> some View {
        let cat = store.categories.first(where: { $0.id == tx.categoryId })
        let sub = store.subcategories.first(where: { $0.id == tx.subcategoryId })
        let catColor = Color(hex: cat?.colorHex ?? "#94A3B8")
        let rotation = Double(dragOffset.width / 22.0)

        return ZStack {
            if queue.count > 1 {
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                    .frame(height: 360)
                    .scaleEffect(0.95)
                    .offset(y: 12)
            }

            VStack(spacing: 18) {
                HStack {
                    Text(formattedDate(tx.date))
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Text(tx.bankSource)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }

                Spacer()

                ZStack {
                    Circle()
                        .fill(catColor.opacity(0.20))
                        .frame(width: 72, height: 72)
                    Image(systemName: cat?.icon ?? "tag.fill")
                        .font(.system(size: 28, weight: .semibold))
                        .foregroundStyle(catColor)
                }

                VStack(spacing: 6) {
                    Text(tx.title)
                        .font(.system(size: 22, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .multilineTextAlignment(.center)

                    Text(CurrencyService.shared.format(amount: tx.amount, currency: tx.currency))
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(tx.type == .income ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textPrimary)
                }

                HStack(spacing: 8) {
                    Text(loc.localizeCategory(cat?.name ?? "Прочее"))
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(catColor)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(catColor.opacity(0.15))
                        .clipShape(Capsule())

                    if let sub {
                        Text(loc.localizeSubcategory(sub.name))
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(Capsule())
                    }
                }

                if let raw = tx.rawNotificationText, !raw.isEmpty {
                    Text(raw)
                        .font(.system(size: 11))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        .lineLimit(2)
                        .multilineTextAlignment(.center)
                }

                Spacer()
            }
            .padding(24)
            .frame(maxWidth: .infinity)
            .frame(height: 360)
            .liquidGlass(cornerRadius: 28)
            .overlay {
                if dragOffset.width > 30 {
                    swipeBadgeOverlay(label: loc.inboxConfirm, icon: "checkmark.circle.fill", color: LiquidGlassTheme.Colors.emerald)
                } else if dragOffset.width < -30 {
                    swipeBadgeOverlay(label: loc.inboxExclude, icon: "eye.slash.fill", color: LiquidGlassTheme.Colors.crimson)
                }
            }
            .offset(x: dragOffset.width, y: dragOffset.height * 0.15)
            .rotationEffect(.degrees(rotation))
            .gesture(
                DragGesture()
                    .onChanged { value in
                        dragOffset = value.translation
                    }
                    .onEnded { value in
                        if value.translation.width > 110 {
                            confirmTransaction(tx)
                        } else if value.translation.width < -110 {
                            excludeTransaction(tx)
                        }
                        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                            dragOffset = .zero
                        }
                    }
            )
        }
    }

    private func swipeBadgeOverlay(label: String, icon: String, color: Color) -> some View {
        RoundedRectangle(cornerRadius: 28, style: .continuous)
            .strokeBorder(color, lineWidth: 2.5)
            .background(color.opacity(0.10).clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous)))
            .overlay(alignment: .top) {
                Label(label, systemImage: icon)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(color)
                    .clipShape(Capsule())
                    .padding(.top, 16)
            }
    }

    // MARK: - Action Bar

    private func actionBar(_ tx: Transaction) -> some View {
        HStack(spacing: 10) {
            Button {
                excludeTransaction(tx)
            } label: {
                VStack(spacing: 4) {
                    Image(systemName: "eye.slash.fill")
                        .font(.system(size: 18))
                    Text(loc.inboxExclude)
                        .font(.system(size: 11, weight: .semibold))
                }
                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))

            Button {
                HapticFeedback.light()
                isShowingCategoryPicker = true
            } label: {
                VStack(spacing: 4) {
                    Image(systemName: "square.grid.2x2.fill")
                        .font(.system(size: 18))
                    Text(loc.inboxChangeCategory)
                        .font(.system(size: 11, weight: .semibold))
                        .lineLimit(1)
                }
                .foregroundStyle(LiquidGlassTheme.Colors.indigo)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(LiquidGlassTheme.Colors.indigo.opacity(0.15))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))

            Button {
                confirmTransaction(tx)
            } label: {
                VStack(spacing: 4) {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 18))
                    Text(loc.inboxConfirm)
                        .font(.system(size: 11, weight: .semibold))
                }
                .foregroundStyle(Color.white)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(LiquidGlassTheme.Gradients.positiveMesh)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
        }
    }

    // MARK: - Honest Empty State

    private var emptyCaughtUpCard: some View {
        LiquidGlassCard {
            VStack(spacing: 16) {
                ZStack {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.emerald.opacity(0.18))
                        .frame(width: 72, height: 72)
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 34))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                }

                Text(loc.inboxZeroEmpty)
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(loc.inboxZeroEmptyDesc)
                    .font(.system(size: 14))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .multilineTextAlignment(.center)

                LiquidGlassButton(title: loc.done, icon: "checkmark") {
                    dismiss()
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 20)
        }
    }

    // MARK: - Actions

    private func confirmTransaction(_ tx: Transaction) {
        HapticFeedback.success()
        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
            store.confirmTransactionCategory(id: tx.id)
        }
    }

    private func excludeTransaction(_ tx: Transaction) {
        HapticFeedback.medium()
        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
            store.excludeTransaction(id: tx.id)
        }
    }

    private func formattedDate(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: appState.selectedLanguage.code)
        f.dateStyle = .medium
        f.timeStyle = .short
        return f.string(from: date)
    }
}

// MARK: - Category Picker Sheet

private struct InboxCategoryPickerSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let transaction: Transaction

    @State private var selectedCategoryId: UUID? = nil

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 14) {
                    HStack {
                        Text(loc.inboxChangeCategory)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    ForEach(store.categories.filter { $0.type == transaction.type || $0.type == .expense }) { cat in
                        let catColor = Color(hex: cat.colorHex)
                        let subs = store.subcategories.filter { $0.categoryId == cat.id }

                        VStack(alignment: .leading, spacing: 8) {
                            Button {
                                HapticFeedback.success()
                                store.changeTransactionCategoryWithLearning(
                                    txId: transaction.id,
                                    categoryId: cat.id,
                                    subcategoryId: nil
                                )
                                dismiss()
                            } label: {
                                HStack(spacing: 12) {
                                    ZStack {
                                        Circle()
                                            .fill(catColor.opacity(0.20))
                                            .frame(width: 38, height: 38)
                                        Image(systemName: cat.icon)
                                            .font(.system(size: 16, weight: .semibold))
                                            .foregroundStyle(catColor)
                                    }

                                    Text(loc.localizeCategory(cat.name))
                                        .font(.system(size: 15, weight: .bold, design: .rounded))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                                    Spacer()

                                    Image(systemName: "chevron.right")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                }
                                .padding(12)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            }
                            .buttonStyle(PlainButtonStyle())

                            if !subs.isEmpty {
                                ScrollView(.horizontal, showsIndicators: false) {
                                    HStack(spacing: 6) {
                                        ForEach(subs) { sub in
                                            Button {
                                                HapticFeedback.success()
                                                store.changeTransactionCategoryWithLearning(
                                                    txId: transaction.id,
                                                    categoryId: cat.id,
                                                    subcategoryId: sub.id
                                                )
                                                dismiss()
                                            } label: {
                                                Text(loc.localizeSubcategory(sub.name))
                                                    .font(.system(size: 12, weight: .medium))
                                                    .foregroundStyle(catColor)
                                                    .padding(.horizontal, 10)
                                                    .padding(.vertical, 6)
                                                    .background(catColor.opacity(0.12))
                                                    .clipShape(Capsule())
                                            }
                                            .buttonStyle(PlainButtonStyle())
                                        }
                                    }
                                    .padding(.leading, 8)
                                }
                            }
                        }
                    }
                }
                .padding(20)
            }
        }
    }
}
