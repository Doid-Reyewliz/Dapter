//
//  MoneyMath.swift
//  Dapter (iOS - Liquid Glass)
//
//  Exact decimal financial arithmetic using Foundation.Decimal with HALF_UP rounding
//  (.plain), matching app.dapter.finance.domain.util.MoneyMath.
//

import Foundation

public enum MoneyMath {
    private static let defaultScale = 2
    private static let posixLocale = Locale(identifier: "en_US_POSIX")

    // MARK: - Safe Double <-> Decimal Conversion

    private static func toDecimal(_ value: Double) -> Decimal {
        guard value.isFinite else { return .zero }
        if value == 0.0 { return .zero }
        let formatted = String(value)
        if let expIndex = formatted.firstIndex(where: { $0 == "e" || $0 == "E" }) {
            let mantissaPart = String(formatted[..<expIndex])
            let expPart = String(formatted[formatted.index(after: expIndex)...])
            if var mantissa = Decimal(string: mantissaPart, locale: posixLocale),
               let exp = Int(expPart),
               let exp16 = Int16(exactly: exp) {
                var result = Decimal()
                let err = NSDecimalMultiplyByPowerOf10(&result, &mantissa, exp16, .plain)
                if err == .noError || err == .lossOfPrecision {
                    return result
                }
                if err == .underflow {
                    return .zero
                }
            }
        }
        return Decimal(string: formatted, locale: posixLocale)
            ?? NSDecimalNumber(value: value).decimalValue
    }

    private static func toDouble(_ decimal: Decimal) -> Double {
        let str = NSDecimalNumber(decimal: decimal).description(withLocale: posixLocale)
        return Double(str) ?? NSDecimalNumber(decimal: decimal).doubleValue
    }

    // MARK: - Rounding

    public static func roundDecimal(_ amount: Decimal, scale: Int = 2) -> Decimal {
        var mutable = amount
        var result = Decimal()
        NSDecimalRound(&result, &mutable, max(0, scale), .plain)
        return result
    }

    public static func round(_ amount: Double, scale: Int = 2) -> Double {
        guard amount.isFinite else { return 0.0 }
        return toDouble(roundDecimal(toDecimal(amount), scale: scale))
    }

    // MARK: - Basic Arithmetic (Decimal)

    public static func add(_ a: Decimal, _ b: Decimal, scale: Int = 2) -> Decimal {
        roundDecimal(a + b, scale: scale)
    }

    public static func subtract(_ a: Decimal, _ b: Decimal, scale: Int = 2) -> Decimal {
        roundDecimal(a - b, scale: scale)
    }

    public static func multiply(_ a: Decimal, _ b: Decimal, scale: Int = 2) -> Decimal {
        roundDecimal(a * b, scale: scale)
    }

    public static func divide(_ a: Decimal, _ b: Decimal, scale: Int = 2) -> Decimal {
        guard b != .zero else { return .zero }
        return roundDecimal(a / b, scale: scale)
    }

    // MARK: - Basic Arithmetic (Double)

    public static func add(_ a: Double, _ b: Double, scale: Int = 2) -> Double {
        toDouble(add(toDecimal(a), toDecimal(b), scale: scale))
    }

    public static func subtract(_ a: Double, _ b: Double, scale: Int = 2) -> Double {
        toDouble(subtract(toDecimal(a), toDecimal(b), scale: scale))
    }

    public static func multiply(_ a: Double, _ b: Double, scale: Int = 2) -> Double {
        toDouble(multiply(toDecimal(a), toDecimal(b), scale: scale))
    }

    public static func divide(_ a: Double, _ b: Double, scale: Int = 2) -> Double {
        guard a.isFinite, b.isFinite, b != 0.0 else { return 0.0 }
        return toDouble(divide(toDecimal(a), toDecimal(b), scale: scale))
    }

    // MARK: - Exact Splits

    public static func splitEvenly(total: Double, parts: Int) -> [Double] {
        guard parts > 0 else { return [] }
        guard total.isFinite else { return Array(repeating: 0.0, count: parts) }
        if parts == 1 { return [round(total, scale: defaultScale)] }

        let totalDec = roundDecimal(toDecimal(total), scale: defaultScale)
        let isNegative = totalDec < .zero
        let absTotal = isNegative ? -totalDec : totalDec

        let partsDec = Decimal(parts)
        var rawShare = absTotal / partsDec
        var baseShare = Decimal()
        NSDecimalRound(&baseShare, &rawShare, defaultScale, .down)

        let remainder = absTotal - (baseShare * partsDec)
        let remainderCents = NSDecimalNumber(decimal: roundDecimal(remainder * Decimal(100), scale: 0)).intValue
        let cent = Decimal(string: "0.01", locale: posixLocale) ?? Decimal(sign: .plus, exponent: -2, significand: 1)

        var result: [Double] = []
        result.reserveCapacity(parts)
        for idx in 0..<parts {
            var share = idx < remainderCents ? (baseShare + cent) : baseShare
            if isNegative { share = -share }
            result.append(toDouble(roundDecimal(share, scale: defaultScale)))
        }
        return result
    }

    public static func splitByRatios(total: Double, ratios: [Double]) -> [Double] {
        guard !ratios.isEmpty else { return [] }
        guard total.isFinite else { return Array(repeating: 0.0, count: ratios.count) }

        let safeRatios = ratios.map { ($0.isFinite && $0 > 0.0) ? $0 : 0.0 }
        let ratioDecimals = safeRatios.map { toDecimal($0) }
        let ratioSum = ratioDecimals.reduce(Decimal.zero, +)
        guard ratioSum > .zero else {
            return splitEvenly(total: total, parts: ratios.count)
        }

        let totalDec = roundDecimal(toDecimal(total), scale: defaultScale)
        let isNegative = totalDec < .zero
        let absTotal = isNegative ? -totalDec : totalDec

        let cent = Decimal(string: "0.01", locale: posixLocale) ?? Decimal(sign: .plus, exponent: -2, significand: 1)
        var flooredShares: [Decimal] = Array(repeating: .zero, count: ratios.count)
        var remainders: [(index: Int, fraction: Decimal)] = []
        remainders.reserveCapacity(ratios.count)

        var allocatedSum = Decimal.zero
        for (idx, ratio) in ratioDecimals.enumerated() {
            var exact = (absTotal * ratio) / ratioSum
            var floored = Decimal()
            NSDecimalRound(&floored, &exact, defaultScale, .down)
            flooredShares[idx] = floored
            allocatedSum += floored
            remainders.append((idx, exact - floored))
        }

        let missingCents = max(
            0,
            NSDecimalNumber(decimal: roundDecimal((absTotal - allocatedSum) * Decimal(100), scale: 0)).intValue
        )

        if missingCents > 0 {
            let sortedByFraction = remainders.sorted { lhs, rhs in
                if lhs.fraction != rhs.fraction {
                    return lhs.fraction > rhs.fraction
                }
                return lhs.index < rhs.index
            }
            for step in 0..<min(missingCents, sortedByFraction.count) {
                flooredShares[sortedByFraction[step].index] += cent
            }
        }

        return flooredShares.map { share in
            let signed = isNegative ? -share : share
            return toDouble(roundDecimal(signed, scale: defaultScale))
        }
    }

    // MARK: - Currency Conversion & Formatting

    public static func convertCurrency(
        amount: Double,
        fromRate: Double,
        toRate: Double,
        scale: Int = 2
    ) -> Double {
        guard amount.isFinite, fromRate.isFinite, toRate.isFinite, fromRate > 0.0, toRate > 0.0 else {
            return 0.0
        }
        if fromRate == toRate {
            return round(amount, scale: scale)
        }
        let amountDec = toDecimal(amount)
        let fromDec = toDecimal(fromRate)
        let toDec = toDecimal(toRate)
        let converted = (amountDec * fromDec) / toDec
        return toDouble(roundDecimal(converted, scale: scale))
    }

    public static func formatMoney(_ amount: Double) -> String {
        guard amount.isFinite else { return "0" }
        let rounded = roundDecimal(toDecimal(amount), scale: 0)
        let formatter = NumberFormatter()
        formatter.locale = posixLocale
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.usesGroupingSeparator = true
        formatter.minimumFractionDigits = 0
        formatter.maximumFractionDigits = 0
        return formatter.string(from: NSDecimalNumber(decimal: rounded)) ?? "0"
    }
}
