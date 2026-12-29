//
//  ReceiptScannerView.swift
//  Dapter (iOS - Liquid Glass)
//
//  On-device Receipt & Kazakhstan OFD Fiscal QR Scanner:
//  - PhotosPicker (#if canImport(PhotosUI)) + iOS Camera (#if os(iOS)) -> ReceiptImageAnalyzer (Vision OCR + QR)
//  - Manual OFD QR URL / Receipt Text fallback -> FiscalQrParser
//  - Extracted line-item breakdown
//  - ReceiptSplitter integration (presets + custom ratio slider)
//

import SwiftUI
#if canImport(PhotosUI)
import PhotosUI
#endif
#if canImport(UIKit)
import UIKit
#endif

public struct ReceiptScannerView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    #if canImport(PhotosUI)
    @State private var selectedPhotoItem: PhotosPickerItem? = nil
    #endif
    @State private var isShowingCamera: Bool = false
    @State private var isAnalyzing: Bool = false
    @State private var rawInputText: String = ""
    @State private var analysisResult: ReceiptAnalysisResult? = nil

    // Transaction draft fields
    @State private var merchantTitle: String = ""
    @State private var amountText: String = ""
    @State private var selectedCategoryId: UUID = FinancialCategory.idFood
    @State private var selectedAccountId: UUID? = nil

    // Receipt Splitter
    @State private var isSplitEnabled: Bool = false
    @State private var useCustomSplit: Bool = false
    @State private var selectedPresetId: String = ReceiptSplitter.presets[0].id
    @State private var primarySplitPercent: Double = 80.0
    @State private var secondaryCategoryId: UUID = FinancialCategory.idUtilities

    @State private var savedBannerMessage: String? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var parsedAmount: Double {
        MessageTemplate.parseSafeAmount(amountText) ?? 0.0
    }

    private var extractedLineItems: [(name: String, price: String)] {
        guard let raw = analysisResult?.rawText else { return [] }
        let lines = raw.components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        var items: [(String, String)] = []
        let pattern = try? NSRegularExpression(pattern: "^(.+?)\\s+([0-9][0-9\\s\\u00A0]*(?:[.,][0-9]{1,2})?)\\s*(?:₸|KZT|тг)?$", options: [])
        for line in lines {
            let lower = line.lowercased()
            if lower.contains("итого") || lower.contains("total") || lower.contains("барлығы") || lower.contains("всего") {
                continue
            }
            if let regex = pattern,
               let match = regex.firstMatch(in: line, range: NSRange(location: 0, length: (line as NSString).length)),
               match.numberOfRanges > 2 {
                let ns = line as NSString
                let name = ns.substring(with: match.range(at: 1)).trimmingCharacters(in: .whitespacesAndNewlines)
                let price = ns.substring(with: match.range(at: 2)).trimmingCharacters(in: .whitespacesAndNewlines)
                if !name.isEmpty && MessageTemplate.parseSafeAmount(price) != nil {
                    items.append((name, price))
                }
            }
        }
        return items
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 18) {
                    headerBar
                        .padding(.horizontal, 20)
                        .padding(.top, 12)

                    captureInputCard
                        .padding(.horizontal, 20)

                    if let result = analysisResult {
                        analysisCard(result)
                            .padding(.horizontal, 20)

                        transactionDraftCard
                            .padding(.horizontal, 20)
                    }

                    if let savedMsg = savedBannerMessage {
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            Text(savedMsg)
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            Spacer()
                        }
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.emerald.opacity(0.16))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .padding(.horizontal, 20)
                    }

                    Spacer().frame(height: 40)
                }
            }
        }
        .onAppear {
            selectedAccountId = store.accounts.first(where: { $0.isDefault })?.id ?? store.accounts.first?.id
            if let firstExp = store.categories.first(where: { $0.type == .expense }) {
                selectedCategoryId = firstExp.id
            }
            secondaryCategoryId = store.categories.first(where: { $0.id == FinancialCategory.idOther })?.id ?? selectedCategoryId
        }
        #if os(iOS)
        .sheet(isPresented: $isShowingCamera) {
            CameraImagePicker { image in
                Task {
                    await analyzeUIImage(image)
                }
            }
            .ignoresSafeArea()
        }
        #endif
    }

    // MARK: - Header

    private var headerBar: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.receiptScannerTitle)
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Text(loc.cameraUnavailableFallback)
                    .font(.system(size: 12))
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

    // MARK: - Capture & Fallback Input Card

    private var captureInputCard: some View {
        LiquidGlassCard(
            title: loc.scanPhoto,
            subtitle: loc.pasteQrOrText,
            icon: "qrcode.viewfinder",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 12) {
                HStack(spacing: 10) {
                    #if os(iOS)
                    if UIImagePickerController.isSourceTypeAvailable(.camera) {
                        Button {
                            HapticFeedback.light()
                            isShowingCamera = true
                        } label: {
                            Label(cameraButtonTitle, systemImage: "camera.fill")
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(Color.white)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(LiquidGlassTheme.Gradients.brandPrimary)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
                    }
                    #endif

                    #if canImport(PhotosUI)
                    PhotosPicker(selection: $selectedPhotoItem, matching: .images) {
                        Label(loc.scanPhoto, systemImage: "photo.on.rectangle")
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(LiquidGlassTheme.Colors.cyan.opacity(0.15))
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .onChange(of: selectedPhotoItem) { _, newItem in
                        guard let newItem else { return }
                        isAnalyzing = true
                        Task {
                            if let data = try? await newItem.loadTransferable(type: Data.self) {
                                let res = await ReceiptImageAnalyzer.shared.analyzeImageData(data, source: .gallery)
                                await MainActor.run {
                                    applyAnalysisResult(res)
                                    isAnalyzing = false
                                }
                            } else {
                                await MainActor.run { isAnalyzing = false }
                            }
                        }
                    }
                    #endif
                }

                Divider().opacity(0.25)

                TextEditor(text: $rawInputText)
                    .frame(minHeight: 74, maxHeight: 120)
                    .padding(8)
                    .scrollContentBackground(.hidden)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .overlay(alignment: .topLeading) {
                        if rawInputText.isEmpty {
                            Text("https://consumer.oofd.kz?t=...&s=4250.00&fn=...")
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                .padding(14)
                                .allowsHitTesting(false)
                        }
                    }

                LiquidGlassButton(
                    title: loc.parseMessageButton,
                    icon: "doc.text.magnifyingglass",
                    isLoading: isAnalyzing
                ) {
                    let res = ReceiptImageAnalyzer.shared.analyzeRawText(rawInputText)
                    applyAnalysisResult(res)
                    HapticFeedback.success()
                }
                .disabled(rawInputText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
    }

    // MARK: - Analysis Result & Items Breakdown

    private func analysisCard(_ result: ReceiptAnalysisResult) -> some View {
        LiquidGlassCard(
            title: result.fiscalQr != nil ? loc.fiscalQrDetected : loc.receiptItemsTotal,
            subtitle: result.fiscalQr?.fiscalNumber.map { "ФН: \($0)" },
            icon: result.fiscalQr != nil ? "qrcode" : "list.bullet.rectangle.fill",
            iconColor: result.fiscalQr != nil ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.indigo
        ) {
            VStack(alignment: .leading, spacing: 10) {
                if let qr = result.fiscalQr {
                    HStack {
                        Text(CurrencyService.shared.format(amount: qr.totalAmount, currency: "KZT"))
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)

                        Spacer()

                        if let fp = qr.fiscalSign {
                            Text("ФП: \(fp)")
                                .font(.system(size: 11, design: .monospaced))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }
                }

                if !extractedLineItems.isEmpty {
                    VStack(spacing: 6) {
                        ForEach(Array(extractedLineItems.enumerated()), id: \.offset) { _, item in
                            HStack {
                                Text(item.name)
                                    .font(.system(size: 13))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    .lineLimit(1)
                                Spacer()
                                Text("\(item.price) ₸")
                                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                    }
                } else if !result.rawText.isEmpty {
                    Text(result.rawText)
                        .font(.system(size: 12, design: .monospaced))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .lineLimit(4)
                }
            }
        }
    }

    // MARK: - Transaction Draft + ReceiptSplitter

    private var transactionDraftCard: some View {
        LiquidGlassCard(
            title: loc.addFromReceipt,
            icon: "plus.circle.fill",
            iconColor: LiquidGlassTheme.Colors.emerald
        ) {
            VStack(spacing: 12) {
                TextField(loc.title, text: $merchantTitle)
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                TextField(loc.amount, text: $amountText)
                    .dapterDecimalPad()
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                HStack(spacing: 10) {
                    Picker("", selection: $selectedCategoryId) {
                        ForEach(store.categories.filter { $0.type == .expense }) { cat in
                            Text(loc.localizeCategory(cat.name)).tag(cat.id)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(8)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                    if !store.accounts.isEmpty {
                        Picker("", selection: $selectedAccountId) {
                            ForEach(store.accounts.filter { !$0.isArchived }) { acc in
                                Text(acc.name).tag(Optional(acc.id))
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }

                // Split Receipt Section
                Toggle(loc.splitTransaction, isOn: $isSplitEnabled)
                    .tint(LiquidGlassTheme.Colors.indigo)
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                if isSplitEnabled {
                    VStack(spacing: 10) {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(ReceiptSplitter.presets) { preset in
                                    let selected = !useCustomSplit && selectedPresetId == preset.id
                                    Button {
                                        useCustomSplit = false
                                        selectedPresetId = preset.id
                                    } label: {
                                        Text(preset.localizedTitle(for: appState.selectedLanguage))
                                            .font(.system(size: 12, weight: .semibold))
                                            .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                            .padding(.horizontal, 12)
                                            .padding(.vertical, 7)
                                            .background(selected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                            .clipShape(Capsule())
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }

                                Button {
                                    useCustomSplit = true
                                } label: {
                                    Text(loc.splitCustom)
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundStyle(useCustomSplit ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                        .background(useCustomSplit ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(PlainButtonStyle())
                            }
                        }

                        if useCustomSplit {
                            VStack(spacing: 8) {
                                HStack {
                                    Text("\(Int(primarySplitPercent))% / \(Int(100 - primarySplitPercent))%")
                                        .font(.system(size: 13, weight: .bold, design: .rounded))
                                        .monospacedDigit()
                                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                    Spacer()
                                    Picker("", selection: $secondaryCategoryId) {
                                        ForEach(store.categories.filter { $0.type == .expense }) { cat in
                                            Text(loc.localizeCategory(cat.name)).tag(cat.id)
                                        }
                                    }
                                }
                                Slider(value: $primarySplitPercent, in: 10...90, step: 5)
                                    .tint(LiquidGlassTheme.Colors.cyan)
                            }
                            .padding(10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                    }
                }

                LiquidGlassButton(title: loc.addFromReceipt, icon: "checkmark.circle.fill") {
                    saveReceiptTransaction()
                }
                .disabled(parsedAmount <= 0)
                .opacity(parsedAmount > 0 ? 1.0 : 0.5)
            }
        }
    }

    // MARK: - Helpers

    #if os(iOS)
    private func analyzeUIImage(_ image: UIImage) async {
        await MainActor.run { isAnalyzing = true }
        let res = await ReceiptImageAnalyzer.shared.analyzeImage(image, source: .camera)
        await MainActor.run {
            applyAnalysisResult(res)
            isAnalyzing = false
        }
    }
    #endif

    private func applyAnalysisResult(_ res: ReceiptAnalysisResult) {
        analysisResult = res
        if let amt = res.detectedTotalAmount, amt > 0 {
            amountText = String(format: "%.2f", amt)
        }
        let firstLine = res.rawText
            .components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .first(where: { !$0.isEmpty && !$0.lowercased().hasPrefix("http") })
        if let firstLine, !firstLine.isEmpty {
            merchantTitle = firstLine
        } else if res.fiscalQr != nil {
            merchantTitle = fiscalReceiptDefaultTitle
        }

        let classified = CategoryClassifier.classifyWithSubcategories(
            merchant: merchantTitle,
            rawDetails: res.rawText,
            type: .expense,
            availableCategories: store.categories,
            availableSubcategories: store.subcategories,
            p2pRules: store.p2pRules
        )
        if let catId = classified.categoryId {
            selectedCategoryId = catId
        }
    }

    private func saveReceiptTransaction() {
        guard parsedAmount > 0 else { return }
        let accId = selectedAccountId ?? store.accounts.first?.id ?? UUID()
        let acc = store.accounts.first(where: { $0.id == accId })
        let title = merchantTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? fiscalReceiptDefaultTitle
            : merchantTitle.trimmingCharacters(in: .whitespacesAndNewlines)

        let tx = Transaction(
            title: title,
            amount: parsedAmount,
            currency: acc?.currency ?? store.userProfile.primaryCurrency,
            type: .expense,
            categoryId: selectedCategoryId,
            date: analysisResult?.fiscalQr?.date ?? Date(),
            accountId: accId,
            bankSource: acc?.bankName ?? "Cash",
            note: analysisResult?.fiscalQr?.fiscalNumber.map { "OFD #\($0)" } ?? ""
        )
        store.addTransaction(tx)

        if isSplitEnabled {
            if useCustomSplit {
                let p = primarySplitPercent / 100.0
                store.splitTransaction(tx, ratios: [p, 1.0 - p], secondaryCategoryId: secondaryCategoryId)
            } else if let preset = ReceiptSplitter.presets.first(where: { $0.id == selectedPresetId }) {
                store.splitTransaction(tx, preset: preset)
            }
        }

        HapticFeedback.success()
        savedBannerMessage = "\(title) • \(CurrencyService.shared.format(amount: parsedAmount, currency: tx.currency))"
        analysisResult = nil
        rawInputText = ""
        amountText = ""
        merchantTitle = ""
    }

    private var cameraButtonTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Камера"
        case .kk: return "Камера"
        case .en: return "Camera"
        }
    }

    private var fiscalReceiptDefaultTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Покупка по чеку"
        case .kk: return "Чек бойынша төлем"
        case .en: return "Receipt Purchase"
        }
    }
}

#if os(iOS)
private struct CameraImagePicker: UIViewControllerRepresentable {
    let onImagePicked: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let parent: CameraImagePicker

        init(_ parent: CameraImagePicker) {
            self.parent = parent
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let img = info[.originalImage] as? UIImage {
                parent.onImagePicked(img)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}
#endif
