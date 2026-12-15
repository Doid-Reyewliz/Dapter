//
//  ShareCardView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Cross-platform Share Card view rendering a MonthlyRecapData poster preview
//  with Private Mode masking, PNG export via RecapImageExporter, and PDF export via RecapPdfExporter.
//

import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct ShareCardView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    public let recapData: MonthlyRecapData

    @State private var isPrivateMode: Bool = false
    @State private var exportStatusMessage: String? = nil

    public init(recapData: MonthlyRecapData) {
        self.recapData = recapData
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var snapshot: RecapPosterTextSnapshot {
        RecapImageExporter.buildPosterTextSnapshot(
            recapData: recapData,
            isPrivateMode: isPrivateMode,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // Header
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.monthlyRecapTitle)
                            .font(.system(size: 22, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text(recapData.monthDisplayName)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()

                    Toggle(isOn: $isPrivateMode) {
                        Label(loc.privacyModeTitle, systemImage: isPrivateMode ? "eye.slash.fill" : "eye.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    .labelsHidden()
                    .tint(LiquidGlassTheme.Colors.cyan)
                }

                // Poster Preview Card
                posterPreviewCard

                // Export Actions
                VStack(spacing: 12) {
                    if let pngData = RecapImageExporter.renderPosterPngData(
                        recapData: recapData,
                        isPrivateMode: isPrivateMode,
                        language: appState.selectedLanguage
                    ) {
                        ShareLink(
                            item: ExportedBinaryFile(data: pngData, filename: "Dapter_Recap_\(recapData.monthKey).png"),
                            preview: SharePreview("Dapter \(recapData.monthDisplayName)", image: Image(systemName: "photo"))
                        ) {
                            HStack(spacing: 8) {
                                Image(systemName: "photo.fill")
                                Text(loc.recapSharePoster)
                            }
                            .font(.system(size: 16, weight: .semibold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                            .background(LiquidGlassTheme.Gradients.brandPrimary)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        }
                    }

                    let pdfData = RecapPdfExporter.generateRecapPdfData(
                        recapData: recapData,
                        language: appState.selectedLanguage
                    )
                    if !pdfData.isEmpty {
                        ShareLink(
                            item: ExportedBinaryFile(data: pdfData, filename: "Dapter_Report_\(recapData.monthKey).pdf"),
                            preview: SharePreview("Dapter PDF \(recapData.monthDisplayName)")
                        ) {
                            HStack(spacing: 8) {
                                Image(systemName: "doc.richtext.fill")
                                Text(loc.recapExportPdf)
                            }
                            .font(.system(size: 16, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                            .liquidGlass(cornerRadius: 16, isInteractive: true)
                        }
                    }

                    if let status = exportStatusMessage {
                        Text(status)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                }
            }
            .padding(20)
        }
        .onAppear {
            isPrivateMode = appState.isPrivacyModeEnabled
        }
    }

    private var posterPreviewCard: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                Text(snapshot.headerTitle)
                    .font(.system(size: 11, weight: .bold, design: .monospaced))
                    .foregroundStyle(Color.white.opacity(0.85))
                Spacer()
                Image(systemName: "sparkles")
                    .foregroundStyle(Color.white)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(loc.recapSavingsSummary)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(Color.white.opacity(0.8))

                Text(snapshot.netBalanceText)
                    .font(.system(size: 32, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(Color.white)
            }

            HStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(loc.income)
                        .font(.system(size: 11))
                        .foregroundStyle(Color.white.opacity(0.75))
                    Text(snapshot.totalIncomeText)
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(Color(hex: "#4ADE80"))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(Color.black.opacity(0.24))
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                VStack(alignment: .leading, spacing: 2) {
                    Text(loc.expense)
                        .font(.system(size: 11))
                        .foregroundStyle(Color.white.opacity(0.75))
                    Text(snapshot.totalExpensesText)
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(Color(hex: "#FB7185"))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(Color.black.opacity(0.24))
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }

            VStack(alignment: .leading, spacing: 8) {
                Text(loc.topCategories)
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundStyle(Color.white.opacity(0.9))

                if snapshot.categoryRows.isEmpty {
                    Text(loc.recapNoData)
                        .font(.system(size: 12))
                        .foregroundStyle(Color.white.opacity(0.7))
                } else {
                    ForEach(snapshot.categoryRows, id: \.rankAndName) { row in
                        HStack {
                            Text(row.rankAndName)
                                .font(.system(size: 13, weight: .medium))
                                .foregroundStyle(Color.white)
                            Spacer()
                            Text(row.amountAndShare)
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(Color.white.opacity(0.85))
                        }
                    }
                }
            }
            .padding(14)
            .background(Color.black.opacity(0.22))
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

            HStack {
                Text(snapshot.savingsRateText)
                Spacer()
                Text(snapshot.transactionCountText)
            }
            .font(.system(size: 11, weight: .semibold, design: .rounded))
            .foregroundStyle(Color.white.opacity(0.8))
        }
        .padding(22)
        .background(
            LinearGradient(
                colors: [Color(hex: "#1E1B4B"), Color(hex: "#0F172A"), Color(hex: "#083344")],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .strokeBorder(Color.white.opacity(0.22), lineWidth: 1.0)
        )
        .shadow(color: LiquidGlassTheme.Colors.shadowColor, radius: 20, x: 0, y: 10)
    }
}

private struct ExportedBinaryFile: Transferable {
    let data: Data
    let filename: String

    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .data) { file in
            file.data
        }
    }
}
