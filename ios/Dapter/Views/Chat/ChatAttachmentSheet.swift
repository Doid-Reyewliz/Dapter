//
//  ChatAttachmentSheet.swift
//  Dapter (iOS - Liquid Glass)
//
//  Modal attachment sheet opened from the Chat composer '+' button:
//  - Camera (#if os(iOS) UIImagePickerController)
//  - Photo Library (#if canImport(PhotosUI) && os(iOS) PhotosPicker)
//  - PDF / Image File (.fileImporter)
//

import SwiftUI
import UniformTypeIdentifiers
#if canImport(PhotosUI) && os(iOS)
import PhotosUI
#endif
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif
#if canImport(PDFKit)
import PDFKit
#endif

public struct ChatAttachmentSheet: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    public let onAttachmentPicked: (Data, String) -> Void

    #if canImport(PhotosUI) && os(iOS)
    @State private var selectedPhotoItem: PhotosPickerItem? = nil
    #endif
    @State private var isShowingCamera: Bool = false
    @State private var isShowingFileImporter: Bool = false
    @State private var errorMessage: String? = nil

    public init(onAttachmentPicked: @escaping (Data, String) -> Void) {
        self.onAttachmentPicked = onAttachmentPicked
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(alignment: .leading, spacing: 18) {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(loc.aiAttachmentSheetTitle)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text(loc.aiAttachmentSheetSubtitle)
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()

                    Button {
                        HapticFeedback.light()
                        dismiss()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    .buttonStyle(PlainButtonStyle())
                }

                VStack(spacing: 10) {
                    #if os(iOS)
                    if UIImagePickerController.isSourceTypeAvailable(.camera) {
                        Button {
                            HapticFeedback.light()
                            isShowingCamera = true
                        } label: {
                            attachmentOptionRow(
                                icon: "camera.fill",
                                title: loc.aiTakePhoto,
                                tint: LiquidGlassTheme.Colors.cyan
                            )
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                    }
                    #endif

                    #if canImport(PhotosUI) && os(iOS)
                    PhotosPicker(selection: $selectedPhotoItem, matching: .images) {
                        attachmentOptionRow(
                            icon: "photo.on.rectangle.angled",
                            title: loc.aiAttachPhoto,
                            tint: LiquidGlassTheme.Colors.indigo
                        )
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                    .onChange(of: selectedPhotoItem) { _, newItem in
                        guard let newItem else { return }
                        Task {
                            if let rawData = try? await newItem.loadTransferable(type: Data.self),
                               let compressed = Self.normalizeImageData(rawData) {
                                await MainActor.run {
                                    HapticFeedback.success()
                                    onAttachmentPicked(compressed, "image/jpeg")
                                    dismiss()
                                }
                            }
                        }
                    }
                    #endif

                    Button {
                        HapticFeedback.light()
                        isShowingFileImporter = true
                    } label: {
                        attachmentOptionRow(
                            icon: "doc.fill",
                            title: loc.aiChooseFile,
                            tint: LiquidGlassTheme.Colors.purple
                        )
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                }

                if let errorMessage {
                    Text(errorMessage)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                }

                Spacer(minLength: 0)
            }
            .padding(20)
        }
        #if os(iOS)
        .sheet(isPresented: $isShowingCamera) {
            ChatCameraPicker { image in
                if let jpeg = image.jpegData(compressionQuality: 0.85) {
                    HapticFeedback.success()
                    onAttachmentPicked(jpeg, "image/jpeg")
                    dismiss()
                }
            }
            .ignoresSafeArea()
        }
        #endif
        .fileImporter(
            isPresented: $isShowingFileImporter,
            allowedContentTypes: [.image, .pdf],
            allowsMultipleSelection: false
        ) { result in
            switch result {
            case .success(let urls):
                guard let url = urls.first else { return }
                handleImportedFile(url)
            case .failure(let err):
                errorMessage = err.localizedDescription
            }
        }
    }

    private func attachmentOptionRow(icon: String, title: String, tint: Color) -> some View {
        HStack(spacing: 14) {
            ZStack {
                Circle()
                    .fill(tint.opacity(0.16))
                    .frame(width: 42, height: 42)
                Image(systemName: icon)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(tint)
            }

            Text(title)
                .font(.system(size: 15, weight: .semibold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            Spacer()

            Image(systemName: "chevron.right")
                .font(.system(size: 12, weight: .semibold))
                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
        }
        .padding(14)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
        )
    }

    private func handleImportedFile(_ url: URL) {
        let accessed = url.startAccessingSecurityScopedResource()
        defer {
            if accessed { url.stopAccessingSecurityScopedResource() }
        }

        guard let data = try? Data(contentsOf: url), !data.isEmpty else {
            return
        }

        if url.pathExtension.lowercased() == "pdf" {
            if let renderedImageData = Self.renderFirstPdfPageAsJpeg(data) {
                HapticFeedback.success()
                onAttachmentPicked(renderedImageData, "image/jpeg")
                dismiss()
            } else {
                errorMessage = loc.aiPdfRenderError
            }
        } else if let normalized = Self.normalizeImageData(data) {
            HapticFeedback.success()
            onAttachmentPicked(normalized, "image/jpeg")
            dismiss()
        } else {
            onAttachmentPicked(data, "image/jpeg")
            dismiss()
        }
    }

    private static func normalizeImageData(_ data: Data) -> Data? {
        #if canImport(UIKit)
        if let image = UIImage(data: data) {
            return image.jpegData(compressionQuality: 0.85) ?? data
        }
        return data
        #else
        return data
        #endif
    }

    private static func renderFirstPdfPageAsJpeg(_ pdfData: Data) -> Data? {
        #if canImport(PDFKit) && canImport(UIKit)
        guard let doc = PDFDocument(data: pdfData),
              let page = doc.page(at: 0) else {
            return nil
        }
        let bounds = page.bounds(for: .mediaBox)
        let scale: CGFloat = min(2.0, 1400.0 / max(1.0, bounds.width))
        let targetSize = CGSize(width: bounds.width * scale, height: bounds.height * scale)
        let renderer = UIGraphicsImageRenderer(size: targetSize)
        let image = renderer.image { ctx in
            UIColor.white.setFill()
            ctx.fill(CGRect(origin: .zero, size: targetSize))
            ctx.cgContext.translateBy(x: 0, y: targetSize.height)
            ctx.cgContext.scaleBy(x: scale, y: -scale)
            page.draw(with: .mediaBox, to: ctx.cgContext)
        }
        return image.jpegData(compressionQuality: 0.85)
        #elseif canImport(PDFKit) && canImport(AppKit)
        guard let doc = PDFDocument(data: pdfData),
              let page = doc.page(at: 0) else {
            return nil
        }
        let thumb = page.thumbnail(of: CGSize(width: 1024, height: 1400), for: .mediaBox)
        guard let tiff = thumb.tiffRepresentation,
              let bitmap = NSBitmapImageRep(data: tiff) else {
            return nil
        }
        return bitmap.representation(using: .jpeg, properties: [.compressionFactor: 0.85])
        #else
        return nil
        #endif
    }
}

#if os(iOS)
private struct ChatCameraPicker: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let onPicked: (UIImage) -> Void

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
        let parent: ChatCameraPicker
        init(_ parent: ChatCameraPicker) { self.parent = parent }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let img = info[.originalImage] as? UIImage {
                parent.onPicked(img)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}
#endif
