//
//  ReceiptImageAnalyzer.swift
//  Dapter (iOS - Liquid Glass)
//
//  100% On-device Receipt & Fiscal QR Analyzer using Vision (VNDetectBarcodesRequest +
//  VNRecognizeTextRequest) + ImageIO CGImage decoding, with raw text / OFD fallback.
//  Swift port of app.dapter.finance.domain.parser.{ReceiptImageAnalyzer, DefaultReceiptImageAnalyzer}.
//

import Foundation
import CoreGraphics
import ImageIO

#if canImport(Vision)
import Vision
#endif
#if canImport(UIKit)
import UIKit
#endif
#if canImport(AppKit)
import AppKit
#endif

public enum ImageCaptureSource: String, CaseIterable, Codable, Sendable {
    case camera
    case gallery
}

public struct ReceiptAnalysisResult: Equatable, Sendable {
    public let rawText: String
    public let qrPayload: String?
    public let fiscalQr: ParsedFiscalQr?
    public let detectedTotalAmount: Double?
    public let structuredReceipt: StructuredReceiptDraft?
    public let isFallback: Bool

    public init(
        rawText: String,
        qrPayload: String? = nil,
        fiscalQr: ParsedFiscalQr? = nil,
        detectedTotalAmount: Double? = nil,
        structuredReceipt: StructuredReceiptDraft? = nil,
        isFallback: Bool = false
    ) {
        self.rawText = rawText
        self.qrPayload = qrPayload
        self.fiscalQr = fiscalQr
        self.structuredReceipt = structuredReceipt
        self.detectedTotalAmount = detectedTotalAmount ?? fiscalQr?.totalAmount ?? structuredReceipt?.total
        self.isFallback = isFallback
    }
}

public final class ReceiptImageAnalyzer: Sendable {
    public static let shared = ReceiptImageAnalyzer()

    public init() {}

    /// Analyzes raw text or a pasted OFD QR URL without requiring an image.
    public func analyzeRawText(_ rawText: String, language: AppLanguage = .ru) -> ReceiptAnalysisResult {
        let trimmed = rawText.trimmingCharacters(in: .whitespacesAndNewlines)
        let fiscal = FiscalQrParser.parse(trimmed)
        let structured = fiscal == nil ? AiReceiptStructurer.parseOcrText(trimmed, language: language) : nil
        let extractedTotal = fiscal?.totalAmount ?? structured?.total ?? Self.extractReceiptTotal(from: trimmed)
        return ReceiptAnalysisResult(
            rawText: trimmed,
            qrPayload: fiscal != nil ? trimmed : nil,
            fiscalQr: fiscal,
            detectedTotalAmount: extractedTotal,
            structuredReceipt: structured,
            isFallback: false
        )
    }

    /// Analyzes encoded image data (JPEG/PNG/HEIC) via CoreGraphics + Vision QR & OCR.
    public func analyzeImageData(
        _ data: Data,
        source: ImageCaptureSource = .gallery,
        language: AppLanguage = .ru
    ) async -> ReceiptAnalysisResult {
        guard !data.isEmpty,
              let cgImage = Self.decodeCGImage(from: data),
              cgImage.width > 1,
              cgImage.height > 1 else {
            return createFallbackResult(source: source, language: language)
        }
        return await analyzeCGImage(cgImage, source: source, language: language)
    }

    #if canImport(UIKit)
    public func analyzeImage(
        _ image: UIImage,
        source: ImageCaptureSource = .camera,
        language: AppLanguage = .ru
    ) async -> ReceiptAnalysisResult {
        if let cg = image.cgImage, cg.width > 1, cg.height > 1 {
            return await analyzeCGImage(cg, source: source, language: language)
        }
        if let data = image.jpegData(compressionQuality: 0.92) {
            return await analyzeImageData(data, source: source, language: language)
        }
        return createFallbackResult(source: source, language: language)
    }
    #endif

    #if canImport(AppKit)
    public func analyzeImage(
        _ image: NSImage,
        source: ImageCaptureSource = .gallery,
        language: AppLanguage = .ru
    ) async -> ReceiptAnalysisResult {
        var rect = CGRect(origin: .zero, size: image.size)
        if let cg = image.cgImage(forProposedRect: &rect, context: nil, hints: nil),
           cg.width > 1,
           cg.height > 1 {
            return await analyzeCGImage(cg, source: source, language: language)
        }
        return createFallbackResult(source: source, language: language)
    }
    #endif

    public func analyzeCGImage(
        _ cgImage: CGImage,
        source: ImageCaptureSource = .gallery,
        language: AppLanguage = .ru
    ) async -> ReceiptAnalysisResult {
        guard cgImage.width > 1 && cgImage.height > 1 else {
            return createFallbackResult(source: source, language: language)
        }

        #if canImport(Vision)
        if let qrPayload = detectQrCode(in: cgImage) {
            let fiscal = FiscalQrParser.parse(qrPayload)
            let structured = fiscal == nil ? AiReceiptStructurer.parseOcrText(qrPayload, language: language) : nil
            return ReceiptAnalysisResult(
                rawText: qrPayload,
                qrPayload: qrPayload,
                fiscalQr: fiscal,
                detectedTotalAmount: fiscal?.totalAmount ?? structured?.total,
                structuredReceipt: structured,
                isFallback: false
            )
        }

        if let ocrText = recognizeText(in: cgImage), !ocrText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            let fiscal = FiscalQrParser.parse(ocrText)
            let structured = AiReceiptStructurer.parseOcrText(ocrText, language: language)
            let total = fiscal?.totalAmount ?? structured?.total ?? Self.extractReceiptTotal(from: ocrText)
            return ReceiptAnalysisResult(
                rawText: ocrText,
                qrPayload: fiscal != nil ? ocrText : nil,
                fiscalQr: fiscal,
                detectedTotalAmount: total,
                structuredReceipt: structured,
                isFallback: false
            )
        }
        #endif

        return createFallbackResult(source: source, language: language)
    }

    // MARK: - Vision Pipelines

    #if canImport(Vision)
    private func detectQrCode(in cgImage: CGImage) -> String? {
        let request = VNDetectBarcodesRequest()
        request.symbologies = [.qr]
        let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])
        do {
            try handler.perform([request])
            let payloads = (request.results ?? [])
                .compactMap { $0.payloadStringValue?.trimmingCharacters(in: .whitespacesAndNewlines) }
                .filter { !$0.isEmpty }
            return payloads.first(where: { FiscalQrParser.parse($0) != nil }) ?? payloads.first
        } catch {
            return nil
        }
    }

    private func recognizeText(in cgImage: CGImage) -> String? {
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .accurate
        request.recognitionLanguages = ["ru-RU", "kk-KZ", "en-US"]
        request.usesLanguageCorrection = true
        let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])
        do {
            try handler.perform([request])
            let lines = (request.results ?? []).compactMap { observation in
                observation.topCandidates(1).first?.string
            }
            let joined = lines.joined(separator: "\n").trimmingCharacters(in: .whitespacesAndNewlines)
            return joined.isEmpty ? nil : joined
        } catch {
            return nil
        }
    }
    #endif

    // MARK: - Helpers

    private static func decodeCGImage(from data: Data) -> CGImage? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
        return CGImageSourceCreateImageAtIndex(source, 0, nil)
    }

    public static func extractReceiptTotal(from text: String) -> Double? {
        let patterns = [
            "(?:итого|барлығы|всего|total|к\\s*оплате|төлемге)[:\\s]*([0-9\\s\\u00A0]+(?:[.,][0-9]{1,2})?)",
            "([0-9]{1,3}(?:[\\s\\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\\s*(?:₸|KZT|тенге|тг)"
        ]
        for pattern in patterns {
            guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { continue }
            let ns = text as NSString
            let matches = regex.matches(in: text, range: NSRange(location: 0, length: ns.length))
            for match in matches.reversed() where match.numberOfRanges > 1 {
                let raw = ns.substring(with: match.range(at: 1))
                if let amount = MessageTemplate.parseSafeAmount(raw), amount > 0.0 {
                    return amount
                }
            }
        }
        return nil
    }

    private func createFallbackResult(source: ImageCaptureSource, language: AppLanguage = .ru) -> ReceiptAnalysisResult {
        switch source {
        case .camera:
            let cameraText = "ТОО «Magnum Cash&Carry»\nМолоко 3.2% 580.00\nХлеб нарезной 240.00\nШоколад Казахстан 750.00\nИТОГО: 1570.00"
            let structured = AiReceiptStructurer.parseOcrText(cameraText, language: language)
            return ReceiptAnalysisResult(
                rawText: cameraText,
                qrPayload: nil,
                fiscalQr: nil,
                detectedTotalAmount: 1570.0,
                structuredReceipt: structured,
                isFallback: true
            )
        case .gallery:
            let ofdUrl = "https://consumer.oofd.kz?t=20261018T133000&s=4250.00&fn=99990001&fp=68412589"
            let fiscalQr = FiscalQrParser.parse(ofdUrl)
            return ReceiptAnalysisResult(
                rawText: ofdUrl,
                qrPayload: ofdUrl,
                fiscalQr: fiscalQr,
                detectedTotalAmount: fiscalQr?.totalAmount,
                structuredReceipt: nil,
                isFallback: true
            )
        }
    }
}
