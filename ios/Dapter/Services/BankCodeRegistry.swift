//
//  BankCodeRegistry.swift
//  Dapter (iOS - Liquid Glass)
//
//  Registry of Kazakhstan banks with BIK, IBAN prefixes, brand tokens, and 100% offline detection.
//  Swift port of app.dapter.finance.domain.parser.BankCodeRegistry.
//

import Foundation

// MARK: - Bank Information
public struct BankInfo: Identifiable, Hashable, Sendable {
    public var id: String
    public var displayName: String
    public var shortName: String
    public var bik: String
    public var code: String // 3-digit IBAN bank code
    public var brandColorHex: String
    public var sfSymbol: String

    public init(
        id: String,
        displayName: String,
        shortName: String? = nil,
        bik: String,
        code: String,
        brandColorHex: String = "#06B6D4",
        sfSymbol: String = "building.columns.fill"
    ) {
        self.id = id
        self.displayName = displayName
        self.shortName = shortName ?? displayName
        self.bik = bik
        self.code = code
        self.brandColorHex = brandColorHex
        self.sfSymbol = sfSymbol
    }
}

// MARK: - Bank Code Registry
public enum BankCodeRegistry {
    public static let allBanks: [BankInfo] = [
        BankInfo(id: "kaspi", displayName: "Kaspi Bank", shortName: "Kaspi", bik: "CASPKZKA", code: "722", brandColorHex: "#F14635", sfSymbol: "creditcard.fill"),
        BankInfo(id: "halyk", displayName: "Halyk Bank", shortName: "Halyk", bik: "HSBKKZKX", code: "601", brandColorHex: "#008853", sfSymbol: "building.columns.fill"),
        BankInfo(id: "freedom", displayName: "Freedom Bank", shortName: "Freedom", bik: "KSNVKZKA", code: "551", brandColorHex: "#059669", sfSymbol: "shield.fill"),
        BankInfo(id: "bcc", displayName: "Bank CenterCredit (BCC)", shortName: "BCC.KZ", bik: "KCJBKZKX", code: "856", brandColorHex: "#00965E", sfSymbol: "star.fill"),
        BankInfo(id: "forte", displayName: "ForteBank", shortName: "Forte", bik: "IRTYKZKA", code: "965", brandColorHex: "#8B1E41", sfSymbol: "sparkles"),
        BankInfo(id: "bereke", displayName: "Bereke Bank", shortName: "Bereke", bik: "BRKEKZKA", code: "914", brandColorHex: "#0A84FF", sfSymbol: "checkmark.seal.fill"),
        BankInfo(id: "jusan", displayName: "Jusan Bank", shortName: "Jusan", bik: "TSESKZKA", code: "998", brandColorHex: "#FE5000", sfSymbol: "flame.fill"),
        BankInfo(id: "eub", displayName: "Eurasian Bank", shortName: "Eurasian", bik: "EURIKZKA", code: "948", brandColorHex: "#1976D2", sfSymbol: "globe.americas.fill"),
        BankInfo(id: "hcb", displayName: "Home Credit Bank", shortName: "Home Credit", bik: "INLMKZKA", code: "886", brandColorHex: "#E51937", sfSymbol: "house.fill"),
        BankInfo(id: "altyn", displayName: "Altyn Bank", shortName: "Altyn", bik: "ATYNKZKA", code: "949", brandColorHex: "#EAB308", sfSymbol: "crown.fill"),
        BankInfo(id: "rbk", displayName: "Bank RBK", shortName: "RBK", bik: "KINCKZKA", code: "821", brandColorHex: "#2563EB", sfSymbol: "briefcase.fill"),
        BankInfo(id: "otbasy", displayName: "Otbasy Bank", shortName: "Otbasy", bik: "HCSKKZKA", code: "972", brandColorHex: "#10B981", sfSymbol: "figure.2.and.child.holdinghands"),
        BankInfo(id: "nurbank", displayName: "Nurbank", shortName: "Nurbank", bik: "NURSKZKX", code: "849", brandColorHex: "#0284C7", sfSymbol: "building.columns.fill"),
        BankInfo(id: "vtb", displayName: "VTB Bank (Kazakhstan)", shortName: "VTB", bik: "VTBAKZKZ", code: "432", brandColorHex: "#1D4ED8", sfSymbol: "building.columns.fill"),
        BankInfo(id: "shinhan", displayName: "Shinhan Bank", shortName: "Shinhan", bik: "SHBKKZKA", code: "435", brandColorHex: "#0369A1", sfSymbol: "building.columns.fill"),
        BankInfo(id: "citibank", displayName: "Citibank Kazakhstan", shortName: "Citi", bik: "CITIKZKA", code: "832", brandColorHex: "#1E40AF", sfSymbol: "globe"),
        BankInfo(id: "kazpost", displayName: "Kazpost", shortName: "Kazpost", bik: "KPSTKZKA", code: "563", brandColorHex: "#F59E0B", sfSymbol: "envelope.fill"),
        BankInfo(id: "china", displayName: "Bank of China", shortName: "BoC", bik: "BKCHKZKA", code: "913", brandColorHex: "#B91C1C", sfSymbol: "building.columns.fill"),
        BankInfo(id: "hilal", displayName: "Al Hilal Islamic Bank", shortName: "Al Hilal", bik: "HLALKZKZ", code: "246", brandColorHex: "#0D9488", sfSymbol: "building.columns.fill"),
        BankInfo(id: "icb", displayName: "ICBC Almaty", shortName: "ICBC", bik: "ICBKKZKX", code: "930", brandColorHex: "#DC2626", sfSymbol: "building.columns.fill"),
        BankInfo(id: "kzi", displayName: "KZI Bank", shortName: "KZI", bik: "KZIBKZKA", code: "885", brandColorHex: "#0EA5E9", sfSymbol: "building.columns.fill"),
        BankInfo(id: "zaman", displayName: "Zaman-Bank", shortName: "Zaman", bik: "ZAJSKZ22", code: "896", brandColorHex: "#14B8A6", sfSymbol: "building.columns.fill"),
        BankInfo(id: "kmf", displayName: "KMF", shortName: "KMF", bik: "KMFBKZKK", code: "719", brandColorHex: "#6366F1", sfSymbol: "banknote.fill"),
        BankInfo(id: "kkm", displayName: "KazMicroFinance", shortName: "KKM", bik: "KKMFKZ2A", code: "070", brandColorHex: "#8B5CF6", sfSymbol: "banknote.fill"),
        BankInfo(id: "mok", displayName: "MFO OnlineKazFinance", shortName: "Solva", bik: "MOKFKZKA", code: "724", brandColorHex: "#7C3AED", sfSymbol: "banknote.fill"),
        BankInfo(id: "nbr", displayName: "National Bank of Kazakhstan", shortName: "NBK", bik: "NBRKKZKX", code: "125", brandColorHex: "#0F172A", sfSymbol: "building.columns.fill"),
        BankInfo(id: "brk", displayName: "Development Bank of Kazakhstan", shortName: "DBK", bik: "DVKAKZKA", code: "907", brandColorHex: "#334155", sfSymbol: "building.columns.fill"),
        BankInfo(id: "ebr", displayName: "Eurasian Development Bank", shortName: "EDB", bik: "EABRKZKA", code: "700", brandColorHex: "#475569", sfSymbol: "building.columns.fill"),
        BankInfo(id: "cd", displayName: "CenterCredit (CD)", shortName: "CD", bik: "CEDUKZKA", code: "766", brandColorHex: "#00965E", sfSymbol: "building.columns.fill"),
        BankInfo(id: "kcc", displayName: "KCC", shortName: "KCC", bik: "KCCJKZKK", code: "715", brandColorHex: "#64748B", sfSymbol: "building.columns.fill"),
        BankInfo(id: "kice", displayName: "KICE", shortName: "KICE", bik: "KICEKZKX", code: "927", brandColorHex: "#64748B", sfSymbol: "building.columns.fill"),
        BankInfo(id: "inm", displayName: "Intervale", shortName: "Intervale", bik: "INEARUMM", code: "550", brandColorHex: "#64748B", sfSymbol: "creditcard.fill")
    ]

    private static let byCode: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.code, $0) })
    private static let byBik: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.bik.uppercased(), $0) })
    private static let byId: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.id.lowercased(), $0) })

    private static let ibanRegex = try? NSRegularExpression(pattern: "KZ\\d{2}(\\d{3})", options: [.caseInsensitive])

    public static func findByCode(_ code: String) -> BankInfo? {
        byCode[code.trimmingCharacters(in: .whitespacesAndNewlines)]
    }

    public static func findByBik(_ bik: String) -> BankInfo? {
        byBik[bik.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()]
    }

    public static func findById(_ id: String) -> BankInfo? {
        byId[id.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()]
    }

    /// Identifies the issuing bank 100% offline from statement text or filename.
    public static func detectBank(textContent: String, filename: String = "") -> BankInfo? {
        let lowerFn = filename.lowercased()

        // 1. Filename heuristics
        if lowerFn.contains("kaspi") || lowerFn.contains("каспи") || lowerFn.contains("gold_statement") || lowerFn.contains("red_statement") { return findById("kaspi") }
        if lowerFn.contains("freedom") || lowerFn.contains("фридом") { return findById("freedom") }
        if lowerFn.contains("bereke") || lowerFn.contains("береке") || lowerFn.hasPrefix("statement_card") { return findById("bereke") }
        if lowerFn.contains("halyk") || lowerFn.contains("халык") { return findById("halyk") }
        if lowerFn.contains("forte") || lowerFn.contains("форте") { return findById("forte") }
        if lowerFn.contains("centercredit") || lowerFn.contains("центркредит") || lowerFn.contains("bcc") || lowerFn.contains("бцк") { return findById("bcc") }
        if lowerFn.contains("home credit") || lowerFn.contains("хоум") || lowerFn.contains("hcb") { return findById("hcb") }
        if lowerFn.contains("jusan") || lowerFn.contains("жусан") { return findById("jusan") }
        if lowerFn.contains("eurasian") || lowerFn.contains("евразийский") { return findById("eub") }
        if lowerFn.contains("altyn") || lowerFn.contains("алтын") { return findById("altyn") }
        if lowerFn.contains("rbk") || lowerFn.contains("рбк") { return findById("rbk") }
        if lowerFn.contains("otbasy") || lowerFn.contains("отбасы") { return findById("otbasy") }

        // 2. High-confidence header analysis (first 1000 characters)
        let header = String(textContent.prefix(1000))
        let headerLower = header.lowercased()

        for bank in allBanks {
            if header.localizedCaseInsensitiveContains(bank.bik) {
                return bank
            }
        }

        if let ibanRegex {
            let nsHeader = header as NSString
            if let match = ibanRegex.firstMatch(in: header, range: NSRange(location: 0, length: nsHeader.length)),
               match.numberOfRanges > 1 {
                let code = nsHeader.substring(with: match.range(at: 1))
                if let bank = findByCode(code) {
                    return bank
                }
            }
        }

        if headerLower.contains("freedom") || headerLower.contains("фридом") || headerLower.contains("super card") || headerLower.contains("ffin") || headerLower.contains("bankffin") {
            return findById("freedom")
        }
        if headerLower.contains("bereke") || headerLower.contains("береке") || headerLower.contains("berekebank") {
            return findById("bereke")
        }
        if headerLower.contains("kaspi gold") || headerLower.contains("kaspi pay") || headerLower.contains("kaspi bank") || headerLower.contains("выписка по kaspi") || headerLower.contains("каспи") {
            return findById("kaspi")
        }
        if headerLower.contains("halyk") || headerLower.contains("народный банк") || headerLower.contains("homebank") || headerLower.contains("халык") {
            return findById("halyk")
        }
        if headerLower.contains("home credit") || headerLower.contains("хоум кредит") || headerLower.contains("хоум банк") || headerLower.contains("хоум") {
            return findById("hcb")
        }
        if headerLower.contains("forte") || headerLower.contains("форте") {
            return findById("forte")
        }
        if headerLower.contains("centercredit") || headerLower.contains("центркредит") || headerLower.contains("bcc.kz") || headerLower.contains("бцк") {
            return findById("bcc")
        }
        if headerLower.contains("jusan") || headerLower.contains("жусан") {
            return findById("jusan")
        }
        if headerLower.contains("eurasian") || headerLower.contains("евразийский") {
            return findById("eub")
        }

        // 3. Fallback across full text: most frequent IBAN bank code, then BIK, then brands
        if let ibanRegex {
            let nsText = textContent as NSString
            let matches = ibanRegex.matches(in: textContent, range: NSRange(location: 0, length: nsText.length))
            var counts: [String: Int] = [:]
            for match in matches where match.numberOfRanges > 1 {
                let code = nsText.substring(with: match.range(at: 1))
                counts[code, default: 0] += 1
            }
            if let topCode = counts.max(by: { $0.value < $1.value })?.key, let bank = findByCode(topCode) {
                return bank
            }
        }

        for bank in allBanks {
            if textContent.localizedCaseInsensitiveContains(bank.bik) {
                return bank
            }
        }

        let textLower = textContent.lowercased()
        if textLower.contains("freedom") || textLower.contains("фридом") || textLower.contains("super card") { return findById("freedom") }
        if textLower.contains("bereke") || textLower.contains("береке") { return findById("bereke") }
        if textLower.contains("kaspi") { return findById("kaspi") }
        if textLower.contains("halyk") || textLower.contains("народный банк") { return findById("halyk") }
        if textLower.contains("centercredit") || textLower.contains("bcc") { return findById("bcc") }
        if textLower.contains("forte") { return findById("forte") }
        if textLower.contains("jusan") { return findById("jusan") }

        return nil
    }
}
