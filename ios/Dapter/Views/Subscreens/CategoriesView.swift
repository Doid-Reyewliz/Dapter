//
//  CategoriesView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Category & Subcategory manager: Expense/Income/Transfer tabs, color & SF Symbol customizer,
//  expandable subcategories CRUD, and "Auto-recategorize unassigned" engine action.
//

import SwiftUI

public struct CategoriesView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var selectedType: TransactionType = .expense
    @State private var expandedCategoryIds: Set<UUID> = []
    @State private var isShowingAddCategory: Bool = false
    @State private var editingCategory: FinancialCategory? = nil
    @State private var addingSubcategoryFor: FinancialCategory? = nil
    @State private var editingSubcategory: Subcategory? = nil
    @State private var recategorizeToast: String? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var filteredCategories: [FinancialCategory] {
        store.categories.filter { $0.type == selectedType }
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 16) {
                    headerBar
                        .padding(.horizontal, 20)
                        .padding(.top, 12)

                    typePicker
                        .padding(.horizontal, 20)

                    recategorizeBanner
                        .padding(.horizontal, 20)

                    if let toast = recategorizeToast {
                        HStack(spacing: 8) {
                            Image(systemName: "sparkles")
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            Text(toast)
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(LiquidGlassTheme.Colors.emerald.opacity(0.15))
                        .clipShape(Capsule())
                        .padding(.horizontal, 20)
                    }

                    LazyVStack(spacing: 12) {
                        ForEach(filteredCategories) { category in
                            categoryRowCard(category)
                        }
                    }
                    .padding(.horizontal, 20)

                    Spacer().frame(height: 40)
                }
            }
        }
        .sheet(isPresented: $isShowingAddCategory) {
            CategoryEditorSheet(existing: nil, defaultType: selectedType)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $editingCategory) { category in
            CategoryEditorSheet(existing: category, defaultType: category.type)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $addingSubcategoryFor) { parent in
            SubcategoryEditorSheet(categoryId: parent.id, existing: nil)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $editingSubcategory) { sub in
            SubcategoryEditorSheet(categoryId: sub.categoryId, existing: sub)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.navCategories)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(loc.subcategoriesTitle)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            Button {
                HapticFeedback.light()
                isShowingAddCategory = true
            } label: {
                Image(systemName: "plus")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.white)
                    .frame(width: 36, height: 36)
                    .background(LiquidGlassTheme.Gradients.brandPrimary)
                    .clipShape(Circle())
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))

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

    // MARK: - Type Picker

    private var typePicker: some View {
        HStack(spacing: 8) {
            ForEach(TransactionType.allCases) { type in
                let isSelected = selectedType == type
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedType = type
                    }
                } label: {
                    Text(type.localizedName(for: appState.selectedLanguage))
                        .font(.system(size: 13, weight: isSelected ? .semibold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 9)
                        .background {
                            if isSelected {
                                Capsule().fill(LiquidGlassTheme.Gradients.brandPrimary)
                            } else {
                                Capsule().fill(LiquidGlassTheme.Colors.glassFillSubtle)
                            }
                        }
                        .overlay(
                            Capsule().strokeBorder(
                                isSelected ? Color.white.opacity(0.35) : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                lineWidth: 0.8
                            )
                        )
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
    }

    // MARK: - Auto-recategorize Action

    private var recategorizeBanner: some View {
        Button {
            HapticFeedback.medium()
            let updated = store.recategorizeUnassignedTransactions()
            switch appState.selectedLanguage {
            case .ru:
                recategorizeToast = updated > 0 ? "Обновлено операций: \(updated)" : "Все операции уже распределены"
            case .kk:
                recategorizeToast = updated > 0 ? "Жаңартылған операциялар: \(updated)" : "Барлық операциялар сұрыпталған"
            case .en:
                recategorizeToast = updated > 0 ? "Updated \(updated) transactions" : "All transactions are already categorized"
            }
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.indigo.opacity(0.18))
                        .frame(width: 36, height: 36)
                    Image(systemName: "wand.and.stars")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.indigo)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(loc.recategorizeAll)
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Text(autoRecategorizeHint)
                        .font(.system(size: 12))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
            .padding(14)
            .liquidGlass(cornerRadius: 18, isInteractive: true)
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }

    private var autoRecategorizeHint: String {
        switch appState.selectedLanguage {
        case .ru: return "Автоматически распределить неразобранные операции"
        case .kk: return "Сұрыпталмаған операцияларды автоматты бөлу"
        case .en: return "Auto-classify unassigned transactions"
        }
    }

    // MARK: - Category Card

    private func categoryRowCard(_ category: FinancialCategory) -> some View {
        let catColor = Color(hex: category.colorHex)
        let subs = store.subcategories.filter { $0.categoryId == category.id }
        let isExpanded = expandedCategoryIds.contains(category.id)

        return LiquidGlassCard(accentColor: catColor) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(catColor.opacity(0.20))
                            .frame(width: 42, height: 42)
                        Image(systemName: category.icon)
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundStyle(catColor)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.localizeCategory(category.name))
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text("\(subs.count) \(loc.subcategoriesTitle.lowercased())")
                            .font(.system(size: 12))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()

                    Button {
                        HapticFeedback.light()
                        editingCategory = category
                    } label: {
                        Image(systemName: "pencil")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .padding(8)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(Circle())
                    }
                    .buttonStyle(PlainButtonStyle())

                    if category.id != FinancialCategory.idOther {
                        Button {
                            HapticFeedback.warning()
                            store.deleteCategory(id: category.id)
                        } label: {
                            Image(systemName: "trash")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                .padding(8)
                                .background(LiquidGlassTheme.Colors.crimson.opacity(0.12))
                                .clipShape(Circle())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }

                    Button {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                            if isExpanded {
                                expandedCategoryIds.remove(category.id)
                            } else {
                                expandedCategoryIds.insert(category.id)
                            }
                        }
                    } label: {
                        Image(systemName: isExpanded ? "chevron.up" : "chevron.down")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .padding(8)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(Circle())
                    }
                    .buttonStyle(PlainButtonStyle())
                }

                if isExpanded {
                    Divider().opacity(0.25)

                    VStack(spacing: 8) {
                        ForEach(subs) { sub in
                            HStack(spacing: 10) {
                                ZStack {
                                    Circle()
                                        .fill(catColor.opacity(0.14))
                                        .frame(width: 30, height: 30)
                                    Image(systemName: sub.icon)
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundStyle(catColor)
                                }

                                VStack(alignment: .leading, spacing: 1) {
                                    Text(loc.localizeSubcategory(sub.name))
                                        .font(.system(size: 14, weight: .medium))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                                    if !sub.keywords.isEmpty {
                                        Text(sub.keywords.prefix(4).joined(separator: ", "))
                                            .font(.system(size: 11))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                            .lineLimit(1)
                                    }
                                }

                                Spacer()

                                Button {
                                    editingSubcategory = sub
                                } label: {
                                    Image(systemName: "pencil")
                                        .font(.system(size: 12))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                        .padding(6)
                                }
                                .buttonStyle(PlainButtonStyle())

                                Button {
                                    HapticFeedback.light()
                                    store.deleteSubcategory(id: sub.id)
                                } label: {
                                    Image(systemName: "trash")
                                        .font(.system(size: 12))
                                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                        .padding(6)
                                }
                                .buttonStyle(PlainButtonStyle())
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }

                        Button {
                            HapticFeedback.light()
                            addingSubcategoryFor = category
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "plus.circle.fill")
                                Text(loc.addSubcategory)
                            }
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(catColor)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 9)
                            .background(catColor.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                }
            }
        }
    }
}

// MARK: - Category Editor Sheet

private struct CategoryEditorSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let existing: FinancialCategory?
    let defaultType: TransactionType

    @State private var name: String = ""
    @State private var type: TransactionType = .expense
    @State private var selectedHex: String = "#06B6D4"
    @State private var selectedIcon: String = "cart.fill"
    @State private var keywordsText: String = ""

    private let colorPalette = [
        "#10B981", "#06B6D4", "#4F46E5", "#8B5CF6", "#EC4899",
        "#F59E0B", "#EF4444", "#3B82F6", "#84CC16", "#D946EF", "#64748B"
    ]

    private let iconOptions = [
        "cart.fill", "fork.knife", "car.fill", "house.fill", "bag.fill",
        "heart.fill", "tv.fill", "graduationcap.fill", "figure.run", "sparkles",
        "banknote.fill", "chart.line.uptrend.xyaxis", "arrow.left.arrow.right",
        "cup.and.saucer.fill", "airplane", "pills.fill", "gift.fill", "tag.fill"
    ]

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 18) {
                    HStack {
                        Text(existing == nil ? loc.addCategory : loc.editCategory)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    // Preview Circle
                    ZStack {
                        Circle()
                            .fill(Color(hex: selectedHex).opacity(0.22))
                            .frame(width: 64, height: 64)
                        Image(systemName: selectedIcon)
                            .font(.system(size: 26, weight: .semibold))
                            .foregroundStyle(Color(hex: selectedHex))
                    }

                    TextField(loc.categoryName, text: $name)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    HStack(spacing: 8) {
                        ForEach(TransactionType.allCases) { t in
                            let selected = type == t
                            Button {
                                type = t
                            } label: {
                                Text(t.localizedName(for: appState.selectedLanguage))
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(selected ? Color(hex: selectedHex) : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    // Color Palette
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 6), spacing: 10) {
                        ForEach(colorPalette, id: \.self) { hex in
                            Button {
                                HapticFeedback.selection()
                                selectedHex = hex
                            } label: {
                                Circle()
                                    .fill(Color(hex: hex))
                                    .frame(width: 34, height: 34)
                                    .overlay(
                                        Circle()
                                            .strokeBorder(Color.white, lineWidth: selectedHex == hex ? 2.5 : 0)
                                    )
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    // Icon Grid
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 6), spacing: 10) {
                        ForEach(iconOptions, id: \.self) { sym in
                            let isSelected = selectedIcon == sym
                            Button {
                                HapticFeedback.selection()
                                selectedIcon = sym
                            } label: {
                                ZStack {
                                    Circle()
                                        .fill(isSelected ? Color(hex: selectedHex).opacity(0.24) : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .frame(width: 42, height: 42)
                                    Image(systemName: sym)
                                        .font(.system(size: 16, weight: .semibold))
                                        .foregroundStyle(isSelected ? Color(hex: selectedHex) : LiquidGlassTheme.Colors.textSecondary)
                                }
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    // Keywords
                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.keywordsLabel)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        TextField("magnum, small, galmart", text: $keywordsText)
                            .padding(12)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !trimmed.isEmpty else { return }
                        let keywords = keywordsText
                            .split(separator: ",")
                            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                            .filter { !$0.isEmpty }

                        if var updated = existing {
                            updated.name = trimmed
                            updated.type = type
                            updated.colorHex = selectedHex
                            updated.icon = selectedIcon
                            updated.keywords = keywords
                            store.updateCategory(updated)
                        } else {
                            let created = FinancialCategory(
                                name: trimmed,
                                icon: selectedIcon,
                                colorHex: selectedHex,
                                type: type,
                                keywords: keywords
                            )
                            store.addCategory(created)
                        }
                        HapticFeedback.success()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(20)
            }
        }
        .onAppear {
            if let existing {
                name = existing.name
                type = existing.type
                selectedHex = existing.colorHex
                selectedIcon = existing.icon
                keywordsText = existing.keywords.joined(separator: ", ")
            } else {
                type = defaultType
            }
        }
    }
}

// MARK: - Subcategory Editor Sheet

private struct SubcategoryEditorSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    let categoryId: UUID
    let existing: Subcategory?

    @State private var name: String = ""
    @State private var selectedIcon: String = "tag.fill"
    @State private var keywordsText: String = ""

    private let iconOptions = [
        "tag.fill", "cart.fill", "cup.and.saucer.fill", "fork.knife", "car.fill",
        "fuelpump.fill", "bus.fill", "airplane", "pills.fill", "play.tv.fill",
        "gamecontroller.fill", "wifi", "bolt.fill", "dumbbell.fill", "scissors"
    ]

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 16) {
                    HStack {
                        Text(loc.addSubcategory)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    TextField(loc.subcategoriesTitle, text: $name)
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 5), spacing: 10) {
                        ForEach(iconOptions, id: \.self) { sym in
                            let selected = selectedIcon == sym
                            Button {
                                selectedIcon = sym
                            } label: {
                                ZStack {
                                    Circle()
                                        .fill(selected ? LiquidGlassTheme.Colors.cyan.opacity(0.22) : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .frame(width: 42, height: 42)
                                    Image(systemName: sym)
                                        .font(.system(size: 16, weight: .semibold))
                                        .foregroundStyle(selected ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                                }
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.keywordsLabel)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        TextField("keyword1, keyword2", text: $keywordsText)
                            .padding(12)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !trimmed.isEmpty else { return }
                        let keywords = keywordsText
                            .split(separator: ",")
                            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                            .filter { !$0.isEmpty }

                        if var updated = existing {
                            updated.name = trimmed
                            updated.icon = selectedIcon
                            updated.keywords = keywords
                            store.updateSubcategory(updated)
                        } else {
                            let sub = Subcategory(
                                categoryId: categoryId,
                                name: trimmed,
                                icon: selectedIcon,
                                keywords: keywords
                            )
                            store.addSubcategory(sub)
                        }
                        HapticFeedback.success()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(20)
            }
        }
        .onAppear {
            if let existing {
                name = existing.name
                selectedIcon = existing.icon
                keywordsText = existing.keywords.joined(separator: ", ")
            }
        }
    }
}
