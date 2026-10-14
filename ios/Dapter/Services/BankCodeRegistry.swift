//
//  BankCodeRegistry.swift
//  Dapter (iOS - Liquid Glass)
//
//  Registry of Kazakhstan banks with BIK, IBAN prefixes, brand tokens, and offline detection.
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
        shortName: String,
        bik: String,
        code: String,
        brandColorHex: String,
        sfSymbol: String
    ) {
        self.id = id
        self.displayName = displayName
        self.shortName = shortName
        self.bik = bik
        self.code = code
        self.brandColorHex = brandColorHex
        self.sfSymbol = sfSymbol
    }
}

// MARK: - Bank Code Registry
public enum BankCodeRegistry {
    public static let allBanks: [BankInfo] = [
        BankInfo(
            id: "kaspi",
            displayName: "Kaspi Bank",
            shortName: "Kaspi",
            bik: "CASPKZKA",
            code: "722",
            brandColorHex: "#F14635",
            sfSymbol: "creditcard.fill"
        ),
        BankInfo(
            id: "halyk",
            displayName: "Halyk Bank",
            shortName: "Halyk",
            bik: "HSBKKZKX",
            code: "601",
            brandColorHex: "#008853",
            sfSymbol: "building.columns.fill"
        ),
        BankInfo(
            id: "freedom",
            displayName: "Freedom Bank",
            shortName: "Freedom",
            bik: "KSNVKZKA",
            code: "551",
            brandColorHex: "#059669",
            sfSymbol: "shield.fill"
        ),
        BankInfo(
            id: "bcc",
            displayName: "Bank CenterCredit (BCC)",
            shortName: "BCC.KZ",
            bik: "KCJBKZKX",
            code: "856",
            brandColorHex: "#00965E",
            sfSymbol: "star.fill"
        ),
        BankInfo(
            id: "forte",
            displayName: "ForteBank",
            shortName: "Forte",
            bik: "IRTYKZKA",
            code: "965",
            brandColorHex: "#8B1E41",
            sfSymbol: "sparkles"
        ),
        BankInfo(
            id: "bereke",
            displayName: "Bereke Bank",
            shortName: "Bereke",
            bik: "BRKEKZKA",
            code: "914",
            brandColorHex: "#0A84FF",
            sfSymbol: "checkmark.seal.fill"
        ),
        BankInfo(
            id: "jusan",
            displayName: "Jusan Bank",
            shortName: "Jusan",
            bik: "TSESKZKA",
            code: "998",
            brandColorHex: "#FE5000",
            sfSymbol: "flame.fill"
        ),
        BankInfo(
            id: "eub",
            displayName: "Eurasian Bank",
            shortName: "Eurasian",
            bik: "EURIKZKA",
            code: "948",
            brandColorHex: "#1976D2",
            sfSymbol: "globe.americas.fill"
        ),
        BankInfo(
            id: "hcb",
            displayName: "Home Credit Bank",
            shortName: "Home Credit",
            bik: "INLMKZKA",
            code: "886",
            brandColorHex: "#E51937",
            sfSymbol: "house.fill"
        ),
        BankInfo(
            id: "altyn",
            displayName: "Altyn Bank",
            shortName: "Altyn",
            bik: "ATYNKZKA",
            code: "949",
            brandColorHex: "#EAB308",
            sfSymbol: "crown.fill"
        ),
        BankInfo(
            id: "rbk",
            displayName: "Bank RBK",
            shortName: "RBK",
            bik: "KINCKZKA",
            code: "821",
            brandColorHex: "#2563EB",
            sfSymbol: "briefcase.fill"
        ),
        BankInfo(
            id: "otbasy",
            displayName: "Otbasy Bank",
            shortName: "Otbasy",
            bik: "HCSKKZKA",
            code: "972",
            brandColorHex: "#10B981",
            sfSymbol: "figure.2.and.child.holdinghands"
        )
    ]
    
    private static let byCode: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.code, $0) })
    private static let byBik: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.bik.uppercased(), $0) })
    private static let byId: [String: BankInfo] = Dictionary(uniqueKeysWithValues: allBanks.map { ($0.id.lowercased(), $0) })
    
    public static func findByCode(_ code: String) -> BankInfo? {
        byCode[code]
    }
    
    public static func findByBik(_ bik: String) -> BankInfo? {
        byBik[bik.uppercased()]
    }
    
    public static func findById(_ id: String) -> BankInfo? {
        byId[id.lowercased()]
    }
    
    /// Identifies the issuing bank 100% offline from statement text or filename
    public static func detectBank(textContent: String, filename: String = "") -> BankInfo? {
        let lowerFn = filename.lowercased()
        
        // 1. Filename heuristic
        if lowerFn.contains("kaspi") || lowerFn.contains("каспи") { return findById("kaspi") }
        if lowerFn.contains("freedom") || lowerFn.contains("фридом") { return findById("freedom") }
        if lowerFn.contains("bereke") || lowerFn.contains("береке") { return findById("bereke") }
        if lowerFn.contains("halyk") || lowerFn.contains("халык") { return findById("halyk") }
        if lowerFn.contains("forte") || lowerFn.contains("форте") { return findById("forte") }
        if lowerFn.contains("centercredit") || lowerFn.contains("bcc") || lowerFn.contains("бцк") { return findById("bcc") }
        if lowerFn.contains("home credit") || lowerFn.contains("хоум") || lowerFn.contains("hcb") { return findById("hcb") }
        if lowerFn.contains("jusan") || lowerFn.contains("жусан") { return findById("jusan") }
        if lowerFn.contains("eurasian") || lowerFn.contains("евразийский") { return findById("eub") }
        if lowerFn.contains("altyn") || lowerFn.contains("алтын") { return findById("altyn") }
        if lowerFn.contains("rbk") || lowerFn.contains("рбк") { return findById("rbk") }
        if lowerFn.contains("otbasy") || lowerFn.contains("отбасы") { return findById("otbasy") }
        
        // 2. Header analysis (first 1000 characters)
        let header = String(textContent.prefix(1000))
        let headerLower = header.lowercased()
        
        // 2a. Match BIK in header
        for bank in allBanks {
            if header.localizedCaseInsensitiveContains(bank.bik) {
                return bank
            }
        }
        
        // 2b. Match IBAN pattern: KZ + 2 digits + 3 digits bank code
        if let ibanRegex = try? NSRegularExpression(pattern: "KZ\\d{2}(\\d{3})", options: .caseInsensitive) {
            let nsHeader = header as NSString
            let matches = ibanRegex.matches(in: header, range: NSRange(location: 0, length: nsHeader.length))
            if let firstMatch = matches.first, firstMatch.numberOfRanges > 1 {
                let code = nsHeader.substring(with: firstMatch.range(at: 1))
                if let bank = findByCode(code) {
                    return bank
                }
            }
        }
        
        // 2c. Brand keywords in header
        if headerLower.contains("kaspi gold") || headerLower.contains("kaspi pay") || headerLower.contains("kaspi bank") || headerLower.contains("выписка по kaspi") {
            return findById("kaspi")
        }
        if headerLower.contains("freedom") || headerLower.contains("фридом") || headerLower.contains("super card") || headerLower.contains("ffin") {
            return findById("freedom")
        }
        if headerLower.contains("halyk") || headerLower.contains("народный банк") || headerLower.contains("homebank") {
            return findById("halyk")
        }
        if headerLower.contains("centercredit") || headerLower.contains("центркредит") || headerLower.contains("bcc.kz") {
            return findById("bcc")
        }
        if headerLower.contains("forte") || headerLower.contains("форте") {
            return findById("forte")
        }
        if headerLower.contains("bereke") || headerLower.contains("береке") {
            return findById("bereke")
        }
        if headerLower.contains("jusan") || headerLower.contains("жусан") {
            return findById("jusan")
        }
        if headerLower.contains("home credit") || headerLower.contains("хоум") {
            return findById("hcb")
        }
        
        // 3. Fallback: Search across full text for BIK or brand
        let textLower = textContent.lowercased()
        if textLower.contains("kaspi") { return findById("kaspi") }
        if textLower.contains("freedom") { return findById("freedom") }
        if textLower.contains("halyk") { return findById("halyk") }
        if textLower.contains("centercredit") || textLower.contains("bcc") { return findById("bcc") }
        if textLower.contains("forte") { return findById("forte") }
        if textLower.contains("bereke") { return findById("bereke") }
        
        return nil
    }
}
