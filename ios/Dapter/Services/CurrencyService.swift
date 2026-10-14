//
//  CurrencyService.swift
//  Dapter (iOS - Liquid Glass)
//
//  Multi-currency converter, exchange rates, and Kazakhstan localized currency formatter.
//

import Foundation

// MARK: - Supported Currencies
public enum SupportedCurrency: String, CaseIterable, Identifiable, Codable, Sendable {
    case kzt = "KZT"
    case usd = "USD"
    case eur = "EUR"
    case rub = "RUB"
    case cny = "CNY"
    case gbp = "GBP"
    case tryLira = "TRY"
    case aed = "AED"
    
    public var id: String { rawValue }
    
    public var symbol: String {
        switch self {
        case .kzt: return "₸"
        case .usd: return "$"
        case .eur: return "€"
        case .rub: return "₽"
        case .cny: return "¥"
        case .gbp: return "£"
        case .tryLira: return "₺"
        case .aed: return "د.إ"
        }
    }
    
    public var nameRu: String {
        switch self {
        case .kzt: return "Казахстанский тенге"
        case .usd: return "Доллар США"
        case .eur: return "Евро"
        case .rub: return "Российский рубль"
        case .cny: return "Китайский юань"
        case .gbp: return "Британский фунт"
        case .tryLira: return "Турецкая лира"
        case .aed: return "Дирхам ОАЭ"
        }
    }
    
    public var nameKk: String {
        switch self {
        case .kzt: return "Қазақстан теңгесі"
        case .usd: return "АҚШ доллары"
        case .eur: return "Еуро"
        case .rub: return "Ресей рублі"
        case .cny: return "Қытай юані"
        case .gbp: return "Британ фунты"
        case .tryLira: return "Түрік лирасы"
        case .aed: return "БАӘ дирхамы"
        }
    }
    
    public var flag: String {
        switch self {
        case .kzt: return "🇰🇿"
        case .usd: return "🇺🇸"
        case .eur: return "🇪🇺"
        case .rub: return "🇷🇺"
        case .cny: return "🇨🇳"
        case .gbp: return "🇬🇧"
        case .tryLira: return "🇹🇷"
        case .aed: return "🇦🇪"
        }
    }
    
    /// Default market exchange rate against base KZT
    public var rateToKzt: Double {
        switch self {
        case .kzt: return 1.0
        case .usd: return 495.50
        case .eur: return 538.20
        case .rub: return 5.35
        case .cny: return 69.80
        case .gbp: return 635.00
        case .tryLira: return 14.40
        case .aed: return 134.90
        }
    }
}

// MARK: - Currency Service
public final class CurrencyService: Sendable {
    public static let shared = CurrencyService()
    
    public init() {}
    
    /// Returns symbol for given 3-letter currency code or raw string
    public func symbol(for code: String) -> String {
        if let currency = SupportedCurrency(rawValue: code.uppercased()) {
            return currency.symbol
        }
        switch code.uppercased() {
        case "KZT", "ТЕНГЕ", "ТГ", "₸": return "₸"
        case "USD", "$", "ДОЛЛАР": return "$"
        case "EUR", "€", "ЕВРО": return "€"
        case "RUB", "₽", "РУБЛЬ", "РУБ": return "₽"
        case "CNY", "¥", "ЮАНЬ": return "¥"
        case "GBP", "£", "ФУНТ": return "£"
        case "TRY", "₺", "ЛИРА": return "₺"
        case "AED", "ДИРХАМ": return "د.إ"
        default: return code
        }
    }
    
    /// Converts an amount from one currency to another using KZT base rates
    public func convert(amount: Double, from fromCurrency: String, to toCurrency: String) -> Double {
        let fromCode = fromCurrency.uppercased()
        let toCode = toCurrency.uppercased()
        
        if fromCode == toCode { return amount }
        
        let fromRate = SupportedCurrency(rawValue: fromCode)?.rateToKzt ?? 1.0
        let toRate = SupportedCurrency(rawValue: toCode)?.rateToKzt ?? 1.0
        
        let amountInKzt = amount * fromRate
        return amountInKzt / toRate
    }
    
    /// Formats an amount with localized thousand separators and currency symbol
    public func format(
        amount: Double,
        currency: String = "KZT",
        showSign: Bool = false,
        minimumFractionDigits: Int = 0,
        maximumFractionDigits: Int = 2
    ) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.minimumFractionDigits = minimumFractionDigits
        formatter.maximumFractionDigits = maximumFractionDigits
        
        let numStr = formatter.string(from: NSNumber(value: abs(amount))) ?? String(format: "%.2f", abs(amount))
        let sym = symbol(for: currency)
        
        if showSign {
            let sign = amount < 0 ? "-" : "+"
            return "\(sign)\(numStr) \(sym)"
        } else if amount < 0 {
            return "-\(numStr) \(sym)"
        } else {
            return "\(numStr) \(sym)"
        }
    }
    
    /// Detects currency string from bank statement snippets
    public func detectCurrency(from text: String) -> String {
        let upper = text.uppercased()
        if upper.contains("USD") || upper.contains("$") || upper.contains("ДОЛЛАР") { return "USD" }
        if upper.contains("EUR") || upper.contains("€") || upper.contains("ЕВРО") { return "EUR" }
        if upper.contains("RUB") || upper.contains("₽") || upper.contains("РУБ") { return "RUB" }
        if upper.contains("CNY") || upper.contains("¥") || upper.contains("ЮАН") { return "CNY" }
        if upper.contains("GBP") || upper.contains("£") || upper.contains("ФУНТ") { return "GBP" }
        if upper.contains("TRY") || upper.contains("₺") || upper.contains("ЛИР") { return "TRY" }
        if upper.contains("AED") || upper.contains("ДИРХ") { return "AED" }
        return "KZT"
    }
}
