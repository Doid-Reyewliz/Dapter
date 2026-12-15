//
//  FiscalQrParser.swift
//  Dapter (iOS - Liquid Glass)
//
//  Parser for Kazakhstan OFD / CIS fiscal receipt QR codes and URLs.
//  Swift port of app.dapter.finance.domain.parser.FiscalQrParser.
//

import Foundation

public struct ParsedFiscalQr: Equatable, Hashable, Sendable {
    public let totalAmount: Double
    public let date: Date
    public let fiscalNumber: String?
    public let fiscalSign: String?
    public let rawQrString: String

    public init(
        totalAmount: Double,
        date: Date,
        fiscalNumber: String? = nil,
        fiscalSign: String? = nil,
        rawQrString: String
    ) {
        self.totalAmount = totalAmount
        self.date = date
        self.fiscalNumber = fiscalNumber
        self.fiscalSign = fiscalSign
        self.rawQrString = rawQrString
    }
}

public enum FiscalQrParser {
    private static let timestampFormats: [String] = [
        "yyyyMMdd'T'HHmmss",
        "yyyyMMdd'T'HHmm",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyyMMddHHmmss",
        "dd.MM.yyyy HH:mm"
    ]

    public static func parse(_ rawQr: String) -> ParsedFiscalQr? {
        let trimmed = rawQr.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }

        let queryString: String
        if let qIndex = trimmed.firstIndex(of: "?") {
            queryString = String(trimmed[trimmed.index(after: qIndex)...])
        } else {
            queryString = trimmed
        }

        let params = parseQueryString(queryString)
        let amountStr = params["s"] ?? params["sum"] ?? params["amount"]
        if let rawAmt = amountStr,
           let totalAmount = Double(rawAmt.replacingOccurrences(of: ",", with: ".")),
           totalAmount.isFinite,
           totalAmount > 0.0 {
            let dateStr = params["t"] ?? params["date"] ?? params["time"]
            let parsedDate = dateStr.flatMap { parseTimestamp($0) } ?? Date()
            let fn = params["fn"] ?? params["fpd"] ?? params["reg"]
            let fp = params["fp"] ?? params["f"]

            return ParsedFiscalQr(
                totalAmount: totalAmount,
                date: parsedDate,
                fiscalNumber: fn,
                fiscalSign: fp,
                rawQrString: trimmed
            )
        }

        // Fallback regex search for s=, sum=, amount=
        if let regex = try? NSRegularExpression(
            pattern: "(?:^|[&?;\\s])(?:s|sum|amount)=([0-9]+(?:[.,][0-9]{1,2})?)",
            options: [.caseInsensitive]
        ) {
            let ns = trimmed as NSString
            if let match = regex.firstMatch(in: trimmed, range: NSRange(location: 0, length: ns.length)),
               match.numberOfRanges > 1 {
                let rawAmt = ns.substring(with: match.range(at: 1)).replacingOccurrences(of: ",", with: ".")
                if let amt = Double(rawAmt), amt.isFinite, amt > 0.0 {
                    return ParsedFiscalQr(
                        totalAmount: amt,
                        date: Date(),
                        fiscalNumber: nil,
                        fiscalSign: nil,
                        rawQrString: trimmed
                    )
                }
            }
        }

        return nil
    }

    private static func parseQueryString(_ query: String) -> [String: String] {
        var map: [String: String] = [:]
        let pairs = query.split(whereSeparator: { $0 == "&" || $0 == ";" })
        for pair in pairs {
            guard let eqIdx = pair.firstIndex(of: "=") else { continue }
            let key = String(pair[..<eqIdx]).trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let value = String(pair[pair.index(after: eqIdx)...]).trimmingCharacters(in: .whitespacesAndNewlines)
            if !key.isEmpty && !value.isEmpty {
                map[key] = value
            }
        }
        return map
    }

    private static func parseTimestamp(_ raw: String) -> Date? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        for pattern in timestampFormats {
            formatter.dateFormat = pattern
            if let date = formatter.date(from: raw) {
                return date
            }
        }
        return nil
    }
}
