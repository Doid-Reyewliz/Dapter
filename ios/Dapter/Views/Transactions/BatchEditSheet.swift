//
//  BatchEditSheet.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Multi-select Batch Edit sheet for updating category/subcategory, analytics exclusion,
//  tags, and batch loan conversion across selected transactions.
//

import SwiftUI

public struct BatchEditSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    public let transactionIds: [UUID]
    public let onComplete: () -> Void

    @State private var selectedCategoryId: UUID? = nil
    @State private var selectedSubcategoryId: UUID? = nil
    @State private var excludeState: ExcludeChoice = .unchanged
    @State private var tagsInput: String = ""
    @State private var markAsLoan: Bool = false
    @State private var loanType: DebtType = .lent
    @State private var counterparty: String = ""

    public enum ExcludeChoice: Int, CaseIterable, Identifiable {
        case unchanged = 0
        case exclude = 1
        case include = 2
        public var id: Int { rawValue }
    }

    public init(transactionIds: [UUID], onComplete: @escaping () -> Void = {}) {
        self.transactionIds = transactionIds
        self.onComplete = onComplete
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var matchingSubcategories: [Subcategory] {
        guard let catId = selectedCategoryId else { return [] }
        return store.subcategories.filter { $0.categoryId == catId }
    }

    public var body: some View {
        NavigationStack {
            ZStack {
                LiquidMeshBackground().ignoresSafeArea()

                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 18) {
                        // Category & Subcategory
                        LiquidGlassCard(title: loc.category, icon: "tag.fill", iconColor: LiquidGlassTheme.Colors.cyan) {
                            VStack(alignment: .leading, spacing: 12) {
                                ScrollView(.horizontal, showsIndicators: false) {
                                    HStack(spacing: 8) {
                                        ForEach(store.categories) { cat in
                                            LiquidGlassPill(
                                                title: loc.localizeCategory(cat.name),
                                                icon: cat.icon,
                                                isSelected: selectedCategoryId == cat.id,
                                                accentColor: Color(hex: cat.colorHex)
                                            ) {
                                                if selectedCategoryId == cat.id {
                                                    selectedCategoryId = nil
                                                    selectedSubcategoryId = nil
                                                } else {
                                                    selectedCategoryId = cat.id
                                                    selectedSubcategoryId = nil
                                                }
                                            }
                                        }
                                    }
                                }

                                if !matchingSubcategories.isEmpty {
                                    ScrollView(.horizontal, showsIndicators: false) {
                                        HStack(spacing: 8) {
                                            ForEach(matchingSubcategories) { sub in
                                                LiquidGlassPill(
                                                    title: loc.localizeSubcategory(sub.name),
                                                    icon: sub.icon,
                                                    isSelected: selectedSubcategoryId == sub.id,
                                                    accentColor: LiquidGlassTheme.Colors.indigo
                                                ) {
                                                    selectedSubcategoryId = selectedSubcategoryId == sub.id ? nil : sub.id
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Exclude / Include Analytics
                        LiquidGlassCard(title: loc.excludeFromBudget, icon: "eye.slash", iconColor: LiquidGlassTheme.Colors.amber) {
                            Picker(loc.excludeFromBudget, selection: $excludeState) {
                                Text(unchangedLabel).tag(ExcludeChoice.unchanged)
                                Text(loc.excludeFromBudget).tag(ExcludeChoice.exclude)
                                Text(loc.includeInBudget).tag(ExcludeChoice.include)
                            }
                            .pickerStyle(.segmented)
                        }

                        // Tags
                        LiquidGlassCard(title: loc.tagsLabel, icon: "number", iconColor: LiquidGlassTheme.Colors.purple) {
                            TextField("tag1, tag2", text: $tagsInput)
                                .font(.system(size: 14))
                                .padding(12)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }

                        // Mark as Loan
                        LiquidGlassCard(title: loc.markAsLoan, icon: "person.2.fill", iconColor: LiquidGlassTheme.Colors.emerald) {
                            VStack(spacing: 12) {
                                Toggle(loc.markAsLoan, isOn: $markAsLoan)
                                    .tint(LiquidGlassTheme.Colors.emerald)

                                if markAsLoan {
                                    Picker(loc.debtsTitle, selection: $loanType) {
                                        ForEach(DebtType.allCases) { dt in
                                            Text(dt.localizedName(for: appState.selectedLanguage)).tag(dt)
                                        }
                                    }
                                    .pickerStyle(.segmented)

                                    TextField(loc.debtCounterparty, text: $counterparty)
                                        .font(.system(size: 14))
                                        .padding(12)
                                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                }
                            }
                        }

                        LiquidGlassButton(
                            title: "\(loc.apply) (\(transactionIds.count))",
                            icon: "checkmark",
                            style: .primary()
                        ) {
                            applyChanges()
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle("\(loc.batchEdit) (\(transactionIds.count))")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(loc.cancel) {
                        dismiss()
                    }
                }
            }
        }
    }

    private func applyChanges() {
        let excludeFlag: Bool?
        switch excludeState {
        case .unchanged: excludeFlag = nil
        case .exclude: excludeFlag = true
        case .include: excludeFlag = false
        }

        let tags = tagsInput
            .split(separator: ",")
            .map { String($0).trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        store.applyBatchEdit(
            transactionIds: transactionIds,
            categoryId: selectedCategoryId,
            subcategoryId: selectedSubcategoryId,
            excludeFromBudget: excludeFlag,
            tagsToAdd: tags,
            markAsLoan: markAsLoan,
            loanType: loanType,
            counterparty: counterparty.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : counterparty
        )

        HapticFeedback.success()
        onComplete()
        dismiss()
    }

    private var unchangedLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Без изменений"
        case .kk: return "Өзгеріссіз"
        case .en: return "Unchanged"
        }
    }
}
