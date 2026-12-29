//
//  MonthlyRecapEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Monthly Wrapped-style financial recap engine + CoreGraphics/CoreText/ImageIO PNG poster
//  exporter + CoreGraphics/CoreText A4 vector PDF exporter (cross-platform iOS 17 + macOS 14).
//  Swift port of app.dapter.finance.domain.recap.MonthlyRecapEngine,
//  app.dapter.finance.domain.export.{RecapImageExporter, RecapPdfExporter}.
//

import Foundation
import CoreGraphics
import CoreText
import ImageIO
import UniformTypeIdentifiers

// MARK: - Recap DTOs

public struct TopCategoryRecapItem: Identifiable, Hashable, Sendable {
    public var id: UUID { categoryId }
    public let categoryId: UUID
    public let categoryName: String
    public let iconName: String
    public let colorHex: String
    public let amount: Double
    public let percentageOfTotal: Double

    public init(
        categoryId: UUID,
        categoryName: String,
        iconName: String,
        colorHex: String,
        amount: Double,
        percentageOfTotal: Double
    ) {
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.iconName = iconName
        self.colorHex = colorHex
        self.amount = amount
        self.percentageOfTotal = percentageOfTotal
    }
}

public struct MonthlyRecapData: Hashable, Sendable {
    public let monthKey: String
    public let monthDisplayName: String
    public let totalIncome: Double
    public let totalExpenses: Double
    public let netBalance: Double
    public let savingsRate: Double
    public let topCategories: [TopCategoryRecapItem]
    public let totalTransactionCount: Int
    public let dailyAverageSpending: Double
    public let largestExpense: Transaction?
    public let primaryCurrency: String

    public init(
        monthKey: String,
        monthDisplayName: String,
        totalIncome: Double,
        totalExpenses: Double,
        netBalance: Double,
        savingsRate: Double,
        topCategories: [TopCategoryRecapItem],
        totalTransactionCount: Int,
        dailyAverageSpending: Double,
        largestExpense: Transaction?,
        primaryCurrency: String = "KZT"
    ) {
        self.monthKey = monthKey
        self.monthDisplayName = monthDisplayName
        self.totalIncome = totalIncome
        self.totalExpenses = totalExpenses
        self.netBalance = netBalance
        self.savingsRate = savingsRate
        self.topCategories = topCategories
        self.totalTransactionCount = totalTransactionCount
        self.dailyAverageSpending = dailyAverageSpending
        self.largestExpense = largestExpense
        self.primaryCurrency = primaryCurrency
    }
}

// MARK: - Monthly Recap Engine

public enum MonthlyRecapEngine {
    public static func computeMonthlyRecap(
        transactions: [Transaction],
        categories: [FinancialCategory],
        year: Int,
        month: Int, // 1-indexed (1...12)
        groupedChildrenMap: [UUID: [Transaction]]? = nil,
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru,
        calendar: Calendar = .current
    ) -> MonthlyRecapData {
        let clampedMonth = min(max(month, 1), 12)

        var startComps = DateComponents()
        startComps.year = year
        startComps.month = clampedMonth
        startComps.day = 1
        startComps.hour = 0
        startComps.minute = 0
        startComps.second = 0

        let startDate = calendar.date(from: startComps) ?? Date()
        let daysInMonth = calendar.range(of: .day, in: .month, for: startDate)?.count ?? 30

        var endComps = DateComponents()
        endComps.year = year
        endComps.month = clampedMonth
        endComps.day = daysInMonth
        endComps.hour = 23
        endComps.minute = 59
        endComps.second = 59
        let endDate = calendar.date(from: endComps)?.addingTimeInterval(0.999) ?? startDate

        let monthKey = String(format: "%04d-%02d", year, clampedMonth)
        let displayFormatter = DateFormatter()
        displayFormatter.timeZone = calendar.timeZone
        displayFormatter.locale = Locale(identifier: language.code)
        displayFormatter.dateFormat = "LLLL yyyy"
        let monthDisplayName = displayFormatter.string(from: startDate).capitalized

        let childrenMap = groupedChildrenMap ?? TransactionGroup.groupedChildrenMap(from: transactions)

        let monthlyTxs = transactions.filter { tx in
            tx.splitParentId == nil &&
            !tx.isExcludedFromAnalytics &&
            tx.date >= startDate &&
            tx.date <= endDate &&
            tx.type != .transfer
        }

        var totalIncome = 0.0
        var totalExpenses = 0.0
        var categoryExpenses: [UUID: Double] = [:]
        var largestExpense: Transaction? = nil
        var maxExpensePrimary = -1.0

        for tx in monthlyTxs {
            let children = childrenMap[tx.id] ?? []
            let netAmt = children.isEmpty ? tx.amount : TransactionGroup.calculateNetAmount(parent: tx, children: children)
            let effectiveAmount = CurrencyService.shared.convert(
                amount: max(0.0, netAmt),
                from: tx.currency,
                to: primaryCurrency
            )
            switch tx.type {
            case .income:
                totalIncome = MoneyMath.add(totalIncome, effectiveAmount)
            case .expense:
                if effectiveAmount > 0.0 {
                    totalExpenses = MoneyMath.add(totalExpenses, effectiveAmount)
                    categoryExpenses[tx.categoryId] = MoneyMath.add(categoryExpenses[tx.categoryId] ?? 0.0, effectiveAmount)
                    if effectiveAmount > maxExpensePrimary {
                        maxExpensePrimary = effectiveAmount
                        largestExpense = tx
                    }
                }
            case .transfer:
                break
            }
        }

        let netBalance = MoneyMath.subtract(totalIncome, totalExpenses)
        let savingsRate: Double
        if totalIncome > 0.0 {
            let rawRate = (netBalance / totalIncome) * 100.0
            savingsRate = min(max(rawRate, -100.0), 100.0)
        } else {
            savingsRate = 0.0
        }

        let loc = AppLocalization.strings(for: language)
        let categoryMap = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, $0) })
        let topCategories: [TopCategoryRecapItem] = categoryExpenses
            .sorted { $0.value != $1.value ? $0.value > $1.value : $0.key.uuidString < $1.key.uuidString }
            .prefix(5)
            .map { catId, amount in
                let category = categoryMap[catId]
                let rawName = category?.name ?? loc.localizeCategory("Прочее")
                let localizedName = loc.localizeCategory(rawName)
                let icon = category?.icon ?? "tag.fill"
                let colorHex = category?.colorHex ?? "#94A3B8"
                let pct = totalExpenses > 0.0 ? (amount / totalExpenses) * 100.0 : 0.0
                return TopCategoryRecapItem(
                    categoryId: catId,
                    categoryName: localizedName,
                    iconName: icon,
                    colorHex: colorHex,
                    amount: amount,
                    percentageOfTotal: pct
                )
            }

        let dailyAvg = daysInMonth > 0 ? MoneyMath.divide(totalExpenses, Double(daysInMonth)) : 0.0

        return MonthlyRecapData(
            monthKey: monthKey,
            monthDisplayName: monthDisplayName,
            totalIncome: totalIncome,
            totalExpenses: totalExpenses,
            netBalance: netBalance,
            savingsRate: savingsRate,
            topCategories: topCategories,
            totalTransactionCount: monthlyTxs.count,
            dailyAverageSpending: dailyAvg,
            largestExpense: largestExpense,
            primaryCurrency: primaryCurrency
        )
    }

    /// Computes full-year financial recap statistics ("Итоги года" / "Жыл қорытындысы" / "Year in Review")
    /// for [year] across Jan 1..Dec 31.
    public static func computeYearlyRecap(
        year: Int,
        transactions: [Transaction],
        categories: [FinancialCategory],
        accounts: [Account] = [],
        displayCurrency: String = "KZT",
        groupedChildrenMap: [UUID: [Transaction]]? = nil,
        language: AppLanguage = .ru,
        calendar: Calendar = .current,
        now: Date = Date()
    ) -> MonthlyRecapData {
        _ = accounts
        var startComps = DateComponents()
        startComps.year = year
        startComps.month = 1
        startComps.day = 1
        startComps.hour = 0
        startComps.minute = 0
        startComps.second = 0

        let startDate = calendar.date(from: startComps) ?? now
        let daysInYear = max(365, calendar.range(of: .day, in: .year, for: startDate)?.count ?? 365)

        var endComps = DateComponents()
        endComps.year = year
        endComps.month = 12
        endComps.day = 31
        endComps.hour = 23
        endComps.minute = 59
        endComps.second = 59
        let endDate = calendar.date(from: endComps)?.addingTimeInterval(0.999) ?? startDate

        let currentYear = calendar.component(.year, from: now)
        let elapsedDays: Int
        if currentYear == year {
            let dayOfYear = calendar.ordinality(of: .day, in: .year, for: now) ?? daysInYear
            elapsedDays = min(max(dayOfYear, 1), daysInYear)
        } else {
            elapsedDays = daysInYear
        }

        let childrenMap = groupedChildrenMap ?? TransactionGroup.groupedChildrenMap(from: transactions)
        let yearlyTxs = transactions.filter { tx in
            tx.splitParentId == nil &&
            !tx.isExcludedFromAnalytics &&
            tx.date >= startDate &&
            tx.date <= endDate &&
            tx.type != .transfer
        }

        var totalIncome = 0.0
        var totalExpenses = 0.0
        var categoryExpenses: [UUID: Double] = [:]
        var largestExpense: Transaction? = nil
        var maxExpensePrimary = -1.0

        for tx in yearlyTxs {
            let children = childrenMap[tx.id] ?? []
            let netAmt = children.isEmpty ? tx.amount : TransactionGroup.calculateNetAmount(parent: tx, children: children)
            let effectiveAmount = CurrencyService.shared.convert(
                amount: max(0.0, netAmt),
                from: tx.currency,
                to: displayCurrency
            )
            switch tx.type {
            case .income:
                totalIncome = MoneyMath.add(totalIncome, effectiveAmount)
            case .expense:
                if effectiveAmount > 0.0 {
                    totalExpenses = MoneyMath.add(totalExpenses, effectiveAmount)
                    categoryExpenses[tx.categoryId] = MoneyMath.add(categoryExpenses[tx.categoryId] ?? 0.0, effectiveAmount)
                    if effectiveAmount > maxExpensePrimary {
                        maxExpensePrimary = effectiveAmount
                        largestExpense = tx
                    }
                }
            case .transfer:
                break
            }
        }

        let netBalance = MoneyMath.subtract(totalIncome, totalExpenses)
        let savingsRate: Double
        if totalIncome > 0.0 {
            let rawRate = (netBalance / totalIncome) * 100.0
            savingsRate = min(max(rawRate, -100.0), 100.0)
        } else {
            savingsRate = 0.0
        }

        let loc = AppLocalization.strings(for: language)
        let categoryMap = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, $0) })
        let topCategories: [TopCategoryRecapItem] = categoryExpenses
            .sorted { $0.value != $1.value ? $0.value > $1.value : $0.key.uuidString < $1.key.uuidString }
            .prefix(5)
            .map { catId, amount in
                let category = categoryMap[catId]
                let rawName = category?.name ?? loc.localizeCategory("Прочее")
                let localizedName = loc.localizeCategory(rawName)
                let icon = category?.icon ?? "tag.fill"
                let colorHex = category?.colorHex ?? "#94A3B8"
                let pct = totalExpenses > 0.0 ? (amount / totalExpenses) * 100.0 : 0.0
                return TopCategoryRecapItem(
                    categoryId: catId,
                    categoryName: localizedName,
                    iconName: icon,
                    colorHex: colorHex,
                    amount: amount,
                    percentageOfTotal: pct
                )
            }

        let displayLabel: String
        switch language {
        case .kk: displayLabel = "\(year) жыл"
        case .ru: displayLabel = "\(year) год"
        case .en: displayLabel = "\(year)"
        }

        let dailyAvg = elapsedDays > 0 ? MoneyMath.divide(totalExpenses, Double(elapsedDays)) : 0.0

        return MonthlyRecapData(
            monthKey: String(year),
            monthDisplayName: displayLabel,
            totalIncome: totalIncome,
            totalExpenses: totalExpenses,
            netBalance: netBalance,
            savingsRate: savingsRate,
            topCategories: topCategories,
            totalTransactionCount: yearlyTxs.count,
            dailyAverageSpending: dailyAvg,
            largestExpense: largestExpense,
            primaryCurrency: displayCurrency
        )
    }

    public static func parseYearMonth(_ monthKey: String?, calendar: Calendar = .current) -> (year: Int, month: Int) {
        if let raw = monthKey?.trimmingCharacters(in: .whitespacesAndNewlines), !raw.isEmpty {
            let parts = raw.split(separator: "-")
            if parts.count == 2,
               let y = Int(parts[0]),
               let m = Int(parts[1]),
               (1...12).contains(m) {
                return (y, m)
            }
        }
        let now = Date()
        return (calendar.component(.year, from: now), calendar.component(.month, from: now))
    }
}

// MARK: - Poster Text Snapshot & PNG Exporter (CoreGraphics + CoreText + ImageIO)

public struct RecapPosterCategoryRow: Hashable, Sendable {
    public let rankAndName: String
    public let amountAndShare: String

    public init(rankAndName: String, amountAndShare: String) {
        self.rankAndName = rankAndName
        self.amountAndShare = amountAndShare
    }
}

public struct RecapPosterTextSnapshot: Hashable, Sendable {
    public let headerTitle: String
    public let netBalanceText: String
    public let savingsRateText: String
    public let transactionCountText: String
    public let totalIncomeText: String
    public let totalExpensesText: String
    public let categoryRows: [RecapPosterCategoryRow]
    public let footerText: String

    public init(
        headerTitle: String,
        netBalanceText: String,
        savingsRateText: String,
        transactionCountText: String,
        totalIncomeText: String,
        totalExpensesText: String,
        categoryRows: [RecapPosterCategoryRow],
        footerText: String
    ) {
        self.headerTitle = headerTitle
        self.netBalanceText = netBalanceText
        self.savingsRateText = savingsRateText
        self.transactionCountText = transactionCountText
        self.totalIncomeText = totalIncomeText
        self.totalExpensesText = totalExpensesText
        self.categoryRows = categoryRows
        self.footerText = footerText
    }
}

public enum RecapImageExporter {
    public static func maskCurrencyForPrivateMode(_ raw: String, isPrivateMode: Bool, currencySymbol: String = "₸") -> String {
        guard isPrivateMode else { return raw }
        if let openParen = raw.lastIndex(of: "("), raw.hasSuffix(")") {
            let suffix = String(raw[openParen...])
            return "•••• \(currencySymbol) \(suffix)"
        }
        return "•••• \(currencySymbol)"
    }

    public static func buildPosterTextSnapshot(
        recapData: MonthlyRecapData,
        isPrivateMode: Bool = false,
        language: AppLanguage = .en
    ) -> RecapPosterTextSnapshot {
        let currCode = recapData.primaryCurrency.isEmpty ? "KZT" : recapData.primaryCurrency
        let sym = CurrencyService.shared.symbol(for: currCode)
        let sign = recapData.netBalance >= 0 ? "+" : "-"
        let absNet = MoneyMath.formatMoney(abs(recapData.netBalance))
        let rawNet = "\(sign)\(absNet) \(sym)"
        let rawIncome = "+\(MoneyMath.formatMoney(recapData.totalIncome)) \(sym)"
        let rawExpenses = "-\(MoneyMath.formatMoney(recapData.totalExpenses)) \(sym)"

        let categoryRows = recapData.topCategories.prefix(5).enumerated().map { idx, cat in
            let rankText = "#\(idx + 1)  \(cat.categoryName)"
            let amtFmt = MoneyMath.formatMoney(cat.amount)
            let pctFmt = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), cat.percentageOfTotal)
            let rawAmountAndShare = "\(amtFmt) \(sym) (\(pctFmt)%)"
            return RecapPosterCategoryRow(
                rankAndName: rankText,
                amountAndShare: maskCurrencyForPrivateMode(rawAmountAndShare, isPrivateMode: isPrivateMode, currencySymbol: sym)
            )
        }

        let headerTitle: String
        let savingsLabel: String
        let operationsLabel: String
        let footer: String
        switch language {
        case .ru:
            headerTitle = "ИТОГИ DAPTER • \(recapData.monthDisplayName.uppercased())"
            savingsLabel = "Норма сбережений"
            operationsLabel = "Операций"
            footer = isPrivateMode ? "Создано в Dapter Finance • Режим приватности" : "Создано в Dapter Finance"
        case .kk:
            headerTitle = "DAPTER ҚОРЫТЫНДЫСЫ • \(recapData.monthDisplayName.uppercased())"
            savingsLabel = "Жинақтау үлесі"
            operationsLabel = "Операциялар"
            footer = isPrivateMode ? "Dapter Finance арқылы жасалған • Құпия режим" : "Dapter Finance арқылы жасалған"
        case .en:
            headerTitle = "DAPTER RECAP • \(recapData.monthDisplayName.uppercased())"
            savingsLabel = "Savings Rate"
            operationsLabel = "Operations"
            footer = isPrivateMode ? "Generated by Dapter Finance • Private Mode" : "Generated by Dapter Finance"
        }

        let savingsFmt = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), recapData.savingsRate)
        return RecapPosterTextSnapshot(
            headerTitle: headerTitle,
            netBalanceText: maskCurrencyForPrivateMode(rawNet, isPrivateMode: isPrivateMode, currencySymbol: sym),
            savingsRateText: "\(savingsLabel): \(savingsFmt)%",
            transactionCountText: "\(operationsLabel): \(recapData.totalTransactionCount)",
            totalIncomeText: maskCurrencyForPrivateMode(rawIncome, isPrivateMode: isPrivateMode, currencySymbol: sym),
            totalExpensesText: maskCurrencyForPrivateMode(rawExpenses, isPrivateMode: isPrivateMode, currencySymbol: sym),
            categoryRows: categoryRows,
            footerText: footer
        )
    }

    public static func renderPosterPngData(
        recapData: MonthlyRecapData,
        width: Int = 1080,
        height: Int = 1920,
        isPrivateMode: Bool = false,
        language: AppLanguage = .en
    ) -> Data? {
        guard width > 0, height > 0 else { return nil }
        let snapshot = buildPosterTextSnapshot(recapData: recapData, isPrivateMode: isPrivateMode, language: language)

        let colorSpace = CGColorSpaceCreateDeviceRGB()
        let bitmapInfo = CGImageAlphaInfo.premultipliedLast.rawValue | CGBitmapInfo.byteOrder32Big.rawValue
        guard let ctx = CGContext(
            data: nil,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: width * 4,
            space: colorSpace,
            bitmapInfo: bitmapInfo
        ) else {
            return nil
        }

        let w = CGFloat(width)
        let h = CGFloat(height)

        // 1. Background (#0B0F19)
        ctx.setFillColor(cgColor(hex: 0x0B0F19))
        ctx.fill(CGRect(x: 0, y: 0, width: w, height: h))

        // 2. Hero Gradient Card
        let heroTop: CGFloat = 96
        let heroBottom: CGFloat = 620
        let heroRect = rectFromTop(x: 64, topY: heroTop, width: w - 128, height: heroBottom - heroTop, canvasHeight: h)
        let heroPath = CGPath(roundedRect: heroRect, cornerWidth: 56, cornerHeight: 56, transform: nil)
        ctx.saveGState()
        ctx.addPath(heroPath)
        ctx.clip()
        if let gradient = CGGradient(
            colorsSpace: colorSpace,
            colors: [cgColor(hex: 0x3B76EF), cgColor(hex: 0x2563EB)] as CFArray,
            locations: [0.0, 1.0]
        ) {
            ctx.drawLinearGradient(
                gradient,
                start: CGPoint(x: heroRect.minX, y: heroRect.maxY),
                end: CGPoint(x: heroRect.maxX, y: heroRect.minY),
                options: []
            )
        }
        ctx.restoreGState()

        let netBalanceHeading: String
        let totalIncomeHeading: String
        let totalExpensesHeading: String
        let topCategoriesHeading: String
        let emptyExpensesLabel: String
        switch language {
        case .ru:
            netBalanceHeading = "Чистый баланс месяца"
            totalIncomeHeading = "Общий доход"
            totalExpensesHeading = "Общие расходы"
            topCategoriesHeading = "Топ категорий расходов"
            emptyExpensesLabel = "За этот месяц расходов не было"
        case .kk:
            netBalanceHeading = "Айлық таза баланс"
            totalIncomeHeading = "Жалпы кіріс"
            totalExpensesHeading = "Жалпы шығыс"
            topCategoriesHeading = "Шығын санаттарының тобы"
            emptyExpensesLabel = "Осы айда шығындар тіркелмеді"
        case .en:
            netBalanceHeading = "Net Monthly Balance"
            totalIncomeHeading = "Total Income"
            totalExpensesHeading = "Total Expenses"
            topCategoriesHeading = "Top Spending Categories"
            emptyExpensesLabel = "No expenses recorded this month"
        }

        drawText(snapshot.headerTitle, x: 120, topY: 185, canvasHeight: h, size: 34, bold: true, color: cgColor(hex: 0xDEE9FD), in: ctx)
        drawText(netBalanceHeading, x: 120, topY: 280, canvasHeight: h, size: 42, bold: false, color: cgColor(hex: 0xFFFFFF), in: ctx)
        drawText(snapshot.netBalanceText, x: 120, topY: 395, canvasHeight: h, size: 86, bold: true, color: cgColor(hex: 0xFFFFFF), in: ctx)

        // Pills
        ctx.setFillColor(cgColor(hex: 0x072054))
        let pill1 = rectFromTop(x: 120, topY: 455, width: 420, height: 80, canvasHeight: h)
        let pill2 = rectFromTop(x: 560, topY: 455, width: w - 680, height: 80, canvasHeight: h)
        ctx.addPath(CGPath(roundedRect: pill1, cornerWidth: 40, cornerHeight: 40, transform: nil))
        ctx.addPath(CGPath(roundedRect: pill2, cornerWidth: 40, cornerHeight: 40, transform: nil))
        ctx.fillPath()

        drawText(snapshot.savingsRateText, x: 148, topY: 506, canvasHeight: h, size: 30, bold: true, color: cgColor(hex: 0xDEE9FD), in: ctx)
        drawText(snapshot.transactionCountText, x: 588, topY: 506, canvasHeight: h, size: 30, bold: true, color: cgColor(hex: 0xDEE9FD), in: ctx)

        // 3. Income & Expense Bento Cards
        ctx.setFillColor(cgColor(hex: 0x182236))
        let leftCard = rectFromTop(x: 64, topY: 668, width: (w / 2.0) - 84, height: 272, canvasHeight: h)
        let rightCard = rectFromTop(x: (w / 2.0) + 20, topY: 668, width: (w / 2.0) - 84, height: 272, canvasHeight: h)
        ctx.addPath(CGPath(roundedRect: leftCard, cornerWidth: 44, cornerHeight: 44, transform: nil))
        ctx.addPath(CGPath(roundedRect: rightCard, cornerWidth: 44, cornerHeight: 44, transform: nil))
        ctx.fillPath()

        drawText(totalIncomeHeading, x: leftCard.minX + 44, topY: 668 + 80, canvasHeight: h, size: 30, bold: false, color: cgColor(hex: 0x94A3B8), in: ctx)
        drawText(totalExpensesHeading, x: rightCard.minX + 44, topY: 668 + 80, canvasHeight: h, size: 30, bold: false, color: cgColor(hex: 0x94A3B8), in: ctx)
        drawText(snapshot.totalIncomeText, x: leftCard.minX + 44, topY: 668 + 175, canvasHeight: h, size: 48, bold: true, color: cgColor(hex: 0x4ADE80), in: ctx)
        drawText(snapshot.totalExpensesText, x: rightCard.minX + 44, topY: 668 + 175, canvasHeight: h, size: 48, bold: true, color: cgColor(hex: 0xFB7185), in: ctx)

        // 4. Top Categories Card
        ctx.setFillColor(cgColor(hex: 0x182236))
        let catCard = rectFromTop(x: 64, topY: 988, width: w - 128, height: 752, canvasHeight: h)
        ctx.addPath(CGPath(roundedRect: catCard, cornerWidth: 48, cornerHeight: 48, transform: nil))
        ctx.fillPath()

        drawText(topCategoriesHeading, x: 116, topY: 988 + 90, canvasHeight: h, size: 42, bold: false, color: cgColor(hex: 0xFFFFFF), in: ctx)

        var yPos: CGFloat = 988 + 185
        if snapshot.categoryRows.isEmpty {
            drawText(emptyExpensesLabel, x: 116, topY: yPos, canvasHeight: h, size: 30, bold: false, color: cgColor(hex: 0x94A3B8), in: ctx)
        } else {
            for row in snapshot.categoryRows {
                drawText(row.rankAndName, x: 116, topY: yPos, canvasHeight: h, size: 36, bold: true, color: cgColor(hex: 0xF0F6FC), in: ctx)
                drawTextRightAligned(row.amountAndShare, rightX: w - 116, topY: yPos, canvasHeight: h, size: 30, bold: false, color: cgColor(hex: 0x94A3B8), in: ctx)
                yPos += 105
            }
        }

        // 5. Footer
        drawText(snapshot.footerText, x: 64, topY: 1835, canvasHeight: h, size: 30, bold: false, color: cgColor(hex: 0x94A3B8), in: ctx)

        guard let cgImage = ctx.makeImage(),
              let mutableData = CFDataCreateMutable(nil, 0),
              let destination = CGImageDestinationCreateWithData(mutableData, UTType.png.identifier as CFString, 1, nil) else {
            return nil
        }
        CGImageDestinationAddImage(destination, cgImage, nil)
        guard CGImageDestinationFinalize(destination) else { return nil }
        return mutableData as Data
    }
}

// MARK: - PDF Report Exporter (CoreGraphics + CoreText A4 Vector PDF)

public enum RecapPdfExporter {
    public static let pageWidth: CGFloat = 595.0
    public static let pageHeight: CGFloat = 842.0

    public static func generateRecapPdfData(
        recapData: MonthlyRecapData,
        language: AppLanguage = .en
    ) -> Data {
        var mediaBox = CGRect(x: 0, y: 0, width: pageWidth, height: pageHeight)
        guard let pdfData = CFDataCreateMutable(nil, 0),
              let consumer = CGDataConsumer(data: pdfData),
              let ctx = CGContext(consumer: consumer, mediaBox: &mediaBox, nil) else {
            return Data()
        }

        let currCode = recapData.primaryCurrency.isEmpty ? "KZT" : recapData.primaryCurrency
        let bannerTitle: String
        let bannerSubtitle: String
        let netBalanceLabel: String
        let totalIncomeLabel: String
        let totalExpensesLabel: String
        let savingsRateLabel: String
        let topCategoriesLabel: String
        let noExpensesLabel: String
        let largestExpenseLabel: String
        let fallbackExpenseTitle: String

        switch language {
        case .ru:
            bannerTitle = "Итоги месяца Dapter: \(recapData.monthDisplayName)"
            bannerSubtitle = "Проанализировано операций: \(recapData.totalTransactionCount)  •  Средний расход в день: \(MoneyMath.formatMoney(recapData.dailyAverageSpending)) \(currCode)"
            netBalanceLabel = "Чистый баланс"
            totalIncomeLabel = "Общий доход"
            totalExpensesLabel = "Общие расходы"
            savingsRateLabel = "Норма сбережений"
            topCategoriesLabel = "Топ категорий расходов"
            noExpensesLabel = "За \(recapData.monthDisplayName) расходов не зафиксировано."
            largestExpenseLabel = "Крупнейшая трата"
            fallbackExpenseTitle = "Расход"
        case .kk:
            bannerTitle = "Dapter ай қорытындысы: \(recapData.monthDisplayName)"
            bannerSubtitle = "Талданған операциялар: \(recapData.totalTransactionCount)  •  Күндік орташа шығын: \(MoneyMath.formatMoney(recapData.dailyAverageSpending)) \(currCode)"
            netBalanceLabel = "Таза баланс"
            totalIncomeLabel = "Жалпы кіріс"
            totalExpensesLabel = "Жалпы шығыс"
            savingsRateLabel = "Жинақтау үлесі"
            topCategoriesLabel = "Шығын санаттарының тобы"
            noExpensesLabel = "\(recapData.monthDisplayName) кезеңінде шығындар тіркелмеді."
            largestExpenseLabel = "Ең ірі шығын"
            fallbackExpenseTitle = "Шығыс"
        case .en:
            bannerTitle = "Dapter Monthly Recap: \(recapData.monthDisplayName)"
            bannerSubtitle = "Transactions analyzed: \(recapData.totalTransactionCount)  •  Daily average spend: \(MoneyMath.formatMoney(recapData.dailyAverageSpending)) \(currCode)"
            netBalanceLabel = "Net Balance"
            totalIncomeLabel = "Total Income"
            totalExpensesLabel = "Total Expenses"
            savingsRateLabel = "Savings Rate"
            topCategoriesLabel = "Top Spending Categories"
            noExpensesLabel = "No expenses recorded in \(recapData.monthDisplayName)."
            largestExpenseLabel = "Largest Single Expense"
            fallbackExpenseTitle = "Expense"
        }

        ctx.beginPDFPage(nil)

        // 1. Header Banner (#3B76EF)
        ctx.setFillColor(cgColor(hex: 0x3B76EF))
        ctx.fill(rectFromTop(x: 0, topY: 0, width: pageWidth, height: 120, canvasHeight: pageHeight))

        drawText(
            bannerTitle,
            x: 36,
            topY: 56,
            canvasHeight: pageHeight,
            size: 22,
            bold: true,
            color: cgColor(hex: 0xFFFFFF),
            in: ctx
        )
        drawText(
            bannerSubtitle,
            x: 36,
            topY: 88,
            canvasHeight: pageHeight,
            size: 12,
            bold: false,
            color: cgColor(hex: 0xDEE9FD),
            in: ctx
        )

        // 2. KPI Summary Box
        ctx.setFillColor(cgColor(hex: 0xF4F7FC))
        let kpiBox = rectFromTop(x: 36, topY: 140, width: 523, height: 135, canvasHeight: pageHeight)
        ctx.addPath(CGPath(roundedRect: kpiBox, cornerWidth: 12, cornerHeight: 12, transform: nil))
        ctx.fillPath()

        let savingsFmt = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), recapData.savingsRate)
        drawText("\(netBalanceLabel): \(MoneyMath.formatMoney(recapData.netBalance)) \(currCode)", x: 52, topY: 170, canvasHeight: pageHeight, size: 14, bold: true, color: cgColor(hex: 0x111827), in: ctx)
        drawText("\(totalIncomeLabel): \(MoneyMath.formatMoney(recapData.totalIncome)) \(currCode)", x: 52, topY: 198, canvasHeight: pageHeight, size: 14, bold: true, color: cgColor(hex: 0x111827), in: ctx)
        drawText("\(totalExpensesLabel): \(MoneyMath.formatMoney(recapData.totalExpenses)) \(currCode)", x: 52, topY: 226, canvasHeight: pageHeight, size: 14, bold: true, color: cgColor(hex: 0x111827), in: ctx)
        drawText("\(savingsRateLabel): \(savingsFmt)%", x: 52, topY: 254, canvasHeight: pageHeight, size: 14, bold: true, color: cgColor(hex: 0x111827), in: ctx)

        // 3. Top Categories
        var yOffset: CGFloat = 315
        drawText(topCategoriesLabel, x: 36, topY: yOffset, canvasHeight: pageHeight, size: 16, bold: true, color: cgColor(hex: 0x072054), in: ctx)
        yOffset += 28

        if recapData.topCategories.isEmpty {
            drawText(noExpensesLabel, x: 48, topY: yOffset, canvasHeight: pageHeight, size: 13, bold: false, color: cgColor(hex: 0x1E293B), in: ctx)
            yOffset += 24
        } else {
            for (index, item) in recapData.topCategories.enumerated() {
                let pctFmt = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), item.percentageOfTotal)
                let line = "#\(index + 1)  \(item.categoryName) — \(MoneyMath.formatMoney(item.amount)) \(currCode) (\(pctFmt)%)"
                drawText(line, x: 48, topY: yOffset, canvasHeight: pageHeight, size: 13, bold: false, color: cgColor(hex: 0x1E293B), in: ctx)
                yOffset += 24
            }
        }

        // 4. Largest Single Expense
        if let largest = recapData.largestExpense {
            yOffset += 20
            drawText(largestExpenseLabel, x: 36, topY: yOffset, canvasHeight: pageHeight, size: 16, bold: true, color: cgColor(hex: 0x072054), in: ctx)
            yOffset += 24
            let merchantLabel = largest.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? fallbackExpenseTitle : largest.title
            let largestCurr = largest.currency.isEmpty ? currCode : largest.currency
            drawText("\(merchantLabel) — \(MoneyMath.formatMoney(largest.amount)) \(largestCurr)", x: 48, topY: yOffset, canvasHeight: pageHeight, size: 13, bold: false, color: cgColor(hex: 0x1E293B), in: ctx)
        }

        ctx.endPDFPage()
        ctx.closePDF()

        return pdfData as Data
    }
}

// MARK: - CoreGraphics + CoreText Drawing Primitives

private func cgColor(hex: UInt32, alpha: CGFloat = 1.0) -> CGColor {
    let r = CGFloat((hex >> 16) & 0xFF) / 255.0
    let g = CGFloat((hex >> 8) & 0xFF) / 255.0
    let b = CGFloat(hex & 0xFF) / 255.0
    return CGColor(colorSpace: CGColorSpaceCreateDeviceRGB(), components: [r, g, b, alpha]) ?? CGColor(gray: 0, alpha: alpha)
}

private func rectFromTop(x: CGFloat, topY: CGFloat, width: CGFloat, height: CGFloat, canvasHeight: CGFloat) -> CGRect {
    CGRect(x: x, y: canvasHeight - topY - height, width: width, height: height)
}

private func makeCoreTextFont(size: CGFloat, bold: Bool) -> CTFont {
    let base = CTFontCreateUIFontForLanguage(.system, size, nil) ?? CTFontCreateWithName("Helvetica" as CFString, size, nil)
    if bold, let boldFont = CTFontCreateCopyWithSymbolicTraits(base, size, nil, .traitBold, .traitBold) {
        return boldFont
    }
    return base
}

private func makeAttributedLine(_ string: String, size: CGFloat, bold: Bool, color: CGColor) -> CTLine {
    let font = makeCoreTextFont(size: size, bold: bold)
    let attrs: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): font,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color
    ]
    let attrStr = NSAttributedString(string: string, attributes: attrs)
    return CTLineCreateWithAttributedString(attrStr)
}

private func drawText(
    _ string: String,
    x: CGFloat,
    topY: CGFloat,
    canvasHeight: CGFloat,
    size: CGFloat,
    bold: Bool,
    color: CGColor,
    in ctx: CGContext
) {
    let line = makeAttributedLine(string, size: size, bold: bold, color: color)
    ctx.textMatrix = .identity
    ctx.textPosition = CGPoint(x: x, y: canvasHeight - topY)
    CTLineDraw(line, ctx)
}

private func drawTextRightAligned(
    _ string: String,
    rightX: CGFloat,
    topY: CGFloat,
    canvasHeight: CGFloat,
    size: CGFloat,
    bold: Bool,
    color: CGColor,
    in ctx: CGContext
) {
    let line = makeAttributedLine(string, size: size, bold: bold, color: color)
    let width = CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
    ctx.textMatrix = .identity
    ctx.textPosition = CGPoint(x: rightX - width, y: canvasHeight - topY)
    CTLineDraw(line, ctx)
}
