//
//  CurrencyService.swift
//  Dapter (iOS - Liquid Glass)
//
//  Multi-currency converter, offline-first exchange rates with live refresh,
//  and Kazakhstan localized currency formatter.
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

    public var nameEn: String {
        switch self {
        case .kzt: return "Kazakhstani Tenge"
        case .usd: return "US Dollar"
        case .eur: return "Euro"
        case .rub: return "Russian Ruble"
        case .cny: return "Chinese Yuan"
        case .gbp: return "British Pound"
        case .tryLira: return "Turkish Lira"
        case .aed: return "UAE Dirham"
        }
    }

    public func localizedName(for language: AppLanguage) -> String {
        switch language {
        case .ru: return nameRu
        case .kk: return nameKk
        case .en: return nameEn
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
public final class CurrencyService: @unchecked Sendable {
    public static let shared = CurrencyService()

    private static let apiEndpoint = URL(string: "https://open.er-api.com/v6/latest/KZT")!
    private static let cachedRatesKey = "dapter_currency_rates_cache_v1"
    private static let lastUpdatedKey = "dapter_currency_rates_updated_v1"

    private let lock = NSLock()
    private var cachedRates: [String: Double]
    private var lastUpdatedTimestamp: TimeInterval

    public init() {
        var initial: [String: Double] = [:]
        for curr in SupportedCurrency.allCases {
            initial[curr.rawValue] = curr.rateToKzt
        }
        if let saved = UserDefaults.standard.dictionary(forKey: Self.cachedRatesKey) as? [String: Double] {
            for (code, rate) in saved where rate > 0 {
                initial[code.uppercased()] = rate
            }
        }
        self.cachedRates = initial
        self.lastUpdatedTimestamp = UserDefaults.standard.double(forKey: Self.lastUpdatedKey)
    }

    public var lastUpdatedDate: Date? {
        lock.lock()
        defer { lock.unlock() }
        return lastUpdatedTimestamp > 0 ? Date(timeIntervalSince1970: lastUpdatedTimestamp) : nil
    }

    /// Returns cached or default KZT value of 1 unit of the given currency.
    public func rateToKzt(for code: String) -> Double {
        let upper = code.uppercased().trimmingCharacters(in: .whitespacesAndNewlines)
        lock.lock()
        defer { lock.unlock() }
        return cachedRates[upper] ?? SupportedCurrency(rawValue: upper)?.rateToKzt ?? 1.0
    }

    /// Refreshes exchange rates from open.er-api.com offline-first (silently keeps cached rates on failure).
    @discardableResult
    public func refreshRates() async -> Bool {
        var request = URLRequest(url: Self.apiEndpoint)
        request.timeoutInterval = 6.0
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                return false
            }
            guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let ratesDict = json["rates"] as? [String: Any] else {
                return false
            }

            let now = Date().timeIntervalSince1970
            let updated: [String: Double] = lock.withLock {
                var next = cachedRates
                for curr in SupportedCurrency.allCases where curr != .kzt {
                    if let ratePerKzt = (ratesDict[curr.rawValue] as? NSNumber)?.doubleValue, ratePerKzt > 0.0 {
                        next[curr.rawValue] = MoneyMath.divide(1.0, ratePerKzt, scale: 4)
                    }
                }
                cachedRates = next
                lastUpdatedTimestamp = now
                return next
            }

            UserDefaults.standard.set(updated, forKey: Self.cachedRatesKey)
            UserDefaults.standard.set(now, forKey: Self.lastUpdatedKey)
            return true
        } catch {
            return false
        }
    }

    /// Returns symbol for given 3-letter currency code or raw string
    public func symbol(for code: String) -> String {
        let upper = code.uppercased().trimmingCharacters(in: .whitespacesAndNewlines)
        if let currency = SupportedCurrency(rawValue: upper) {
            return currency.symbol
        }
        switch upper {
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

    /// Converts an amount from one currency to another using exact Decimal math & KZT base rates
    public func convert(amount: Double, from fromCurrency: String, to toCurrency: String) -> Double {
        let fromCode = fromCurrency.uppercased().trimmingCharacters(in: .whitespacesAndNewlines)
        let toCode = toCurrency.uppercased().trimmingCharacters(in: .whitespacesAndNewlines)

        if fromCode == toCode { return amount }

        let fromRate = rateToKzt(for: fromCode)
        let toRate = rateToKzt(for: toCode)
        return MoneyMath.convertCurrency(amount: amount, fromRate: fromRate, toRate: toRate, scale: 2)
    }

    /// Formats an amount with localized thousand separators and currency symbol
    public func format(
        amount: Double,
        currency: String = "KZT",
        showSign: Bool = false,
        minimumFractionDigits: Int = 0,
        maximumFractionDigits: Int = 2
    ) -> String {
        let safeAmount = amount.isFinite ? amount : 0.0
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.decimalSeparator = "."
        formatter.usesGroupingSeparator = true
        formatter.minimumFractionDigits = minimumFractionDigits
        formatter.maximumFractionDigits = maximumFractionDigits

        let absVal = MoneyMath.round(abs(safeAmount), scale: maximumFractionDigits)
        let numStr = formatter.string(from: NSNumber(value: absVal)) ?? String(format: "%.2f", absVal)
        let sym = symbol(for: currency)

        if showSign {
            let sign = safeAmount < 0 ? "-" : "+"
            return "\(sign)\(numStr) \(sym)"
        } else if safeAmount < 0 {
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
