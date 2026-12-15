//
//  SecurityService.swift
//  Dapter (iOS - Liquid Glass)
//
//  PIN PBKDF2-HMAC-SHA256 verification, Keychain storage (with headless CI fallback),
//  LocalAuthentication biometrics, auto-lock timeout, and Shake-to-Privacy detector.
//

import Foundation
import CommonCrypto
import Observation
#if canImport(Security)
import Security
#endif
#if canImport(LocalAuthentication)
import LocalAuthentication
#endif
#if canImport(CoreMotion) && os(iOS)
import CoreMotion
#endif

// MARK: - Pure Unit-Testable Shake Detector
public enum ShakeDetector {
    public static let defaultThresholdG: Double = 2.4

    /// Evaluates whether 3-axis accelerometer reading (in Earth `g` units) exceeds the shake threshold.
    /// Safely returns `false` for non-finite inputs, non-positive thresholds, or rest gravity (~1.0g).
    public static func isShakeAcceleration(
        x: Double,
        y: Double,
        z: Double,
        thresholdG: Double = defaultThresholdG
    ) -> Bool {
        guard x.isFinite, y.isFinite, z.isFinite, thresholdG.isFinite, thresholdG > 0.0 else {
            return false
        }
        let magnitudeG = sqrt(x * x + y * y + z * z)
        return magnitudeG >= thresholdG
    }
}

// MARK: - Security & Privacy Service
@Observable
public final class SecurityService: @unchecked Sendable {
    public static let shared = SecurityService()

    public static let pbkdf2Iterations: UInt32 = 65_536
    public static let keyLengthBytes: Int = 32
    public static let saltLengthBytes: Int = 16
    public static let defaultAutoLockTimeoutSeconds: Int = 60

    private static let keychainService = "app.dapter.finance.security"
    private static let accountPinHash = "pin_hash"
    private static let accountPinSalt = "pin_salt"
    private static let accountAutoBackupSecret = "auto_backup_secret"

    private static let defaultsBiometricKey = "dapter_security_biometric_enabled"
    private static let defaultsTimeoutKey = "dapter_security_autolock_seconds"
    private static let fallbackPinHashKey = "dapter_fallback_pin_hash"
    private static let fallbackPinSaltKey = "dapter_fallback_pin_salt"
    private static let fallbackAutoBackupKey = "dapter_fallback_autobackup_secret"

    private let lockObj = NSLock()
    private var memorySecrets: [String: String] = [:]
    private var lastActivityDate: Date = Date()

    #if canImport(CoreMotion) && os(iOS)
    private let motionManager = CMMotionManager()
    private var lastShakeTimestamp: TimeInterval = -.infinity
    #endif

    public private(set) var isLocked: Bool = false
    public var isBiometricEnabled: Bool {
        didSet {
            UserDefaults.standard.set(isBiometricEnabled, forKey: Self.defaultsBiometricKey)
        }
    }
    private var storedAutoLockTimeoutSeconds: Int
    public var autoLockTimeoutSeconds: Int {
        get { storedAutoLockTimeoutSeconds }
        set {
            let clamped = max(10, newValue)
            if clamped != storedAutoLockTimeoutSeconds {
                storedAutoLockTimeoutSeconds = clamped
            }
            UserDefaults.standard.set(clamped, forKey: Self.defaultsTimeoutKey)
        }
    }

    public init() {
        let storedBiometric = UserDefaults.standard.bool(forKey: Self.defaultsBiometricKey)
        let storedTimeout = UserDefaults.standard.integer(forKey: Self.defaultsTimeoutKey)
        self.isBiometricEnabled = storedBiometric
        self.storedAutoLockTimeoutSeconds = storedTimeout > 0 ? max(10, storedTimeout) : Self.defaultAutoLockTimeoutSeconds
        self.isLocked = isPinSet()
    }

    public var isSecurityEnabled: Bool {
        isPinSet()
    }

    // MARK: - PIN Management

    public func isPinSet() -> Bool {
        let hash = readSecret(account: Self.accountPinHash, fallbackKey: Self.fallbackPinHashKey)
        let salt = readSecret(account: Self.accountPinSalt, fallbackKey: Self.fallbackPinSaltKey)
        return !(hash ?? "").isEmpty && !(salt ?? "").isEmpty
    }

    public func setPin(_ pin: String) {
        let trimmed = pin.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }

        let salt = Self.generateRandomBytes(count: Self.saltLengthBytes)
        let hashHex = Self.hashPinPBKDF2(pin: trimmed, salt: salt)
        let saltHex = Self.toHex(salt)

        writeSecret(hashHex, account: Self.accountPinHash, fallbackKey: Self.fallbackPinHashKey)
        writeSecret(saltHex, account: Self.accountPinSalt, fallbackKey: Self.fallbackPinSaltKey)

        isLocked = false
        recordUserActivity()
    }

    public func verifyPin(_ pin: String) -> Bool {
        let trimmed = pin.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let storedHash = readSecret(account: Self.accountPinHash, fallbackKey: Self.fallbackPinHashKey),
              let storedSaltHex = readSecret(account: Self.accountPinSalt, fallbackKey: Self.fallbackPinSaltKey),
              let saltData = Self.fromHex(storedSaltHex) else {
            return false
        }

        let computedHex = Self.hashPinPBKDF2(pin: trimmed, salt: saltData)
        let isValid = Self.constantTimeEquals(
            Data(computedHex.utf8),
            Data(storedHash.utf8)
        )
        if isValid {
            unlock()
        }
        return isValid
    }

    public func clearPin() {
        deleteSecret(account: Self.accountPinHash, fallbackKey: Self.fallbackPinHashKey)
        deleteSecret(account: Self.accountPinSalt, fallbackKey: Self.fallbackPinSaltKey)
        isBiometricEnabled = false
        isLocked = false
    }

    // MARK: - Lock Lifecycle

    public func lock() {
        if isSecurityEnabled {
            isLocked = true
        }
    }

    public func unlock() {
        isLocked = false
        recordUserActivity()
    }

    public func recordUserActivity(at date: Date = Date()) {
        lockObj.lock()
        lastActivityDate = date
        lockObj.unlock()
    }

    @discardableResult
    public func checkAutoLock(now: Date = Date()) -> Bool {
        guard isSecurityEnabled, !isLocked else { return false }
        lockObj.lock()
        let elapsed = now.timeIntervalSince(lastActivityDate)
        lockObj.unlock()

        if elapsed > TimeInterval(autoLockTimeoutSeconds) {
            lock()
            return true
        }
        return false
    }

    public func onAppBackgrounded() {
        recordUserActivity()
    }

    @discardableResult
    public func onAppForegrounded(now: Date = Date()) -> Bool {
        checkAutoLock(now: now)
    }

    // MARK: - Biometrics

    public var isBiometricAvailable: Bool {
        #if canImport(LocalAuthentication)
        let context = LAContext()
        var error: NSError?
        return context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error)
        #else
        return false
        #endif
    }

    public func authenticateWithBiometrics(reason: String) async -> Bool {
        #if canImport(LocalAuthentication)
        let context = LAContext()
        var error: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error) else {
            return false
        }
        do {
            let success = try await context.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, localizedReason: reason)
            if success {
                await MainActor.run {
                    self.unlock()
                }
            }
            return success
        } catch {
            return false
        }
        #else
        return false
        #endif
    }

    // MARK: - Auto-Backup Secret

    public func getOrCreateAutoBackupSecret() -> String {
        if let existing = readSecret(
            account: Self.accountAutoBackupSecret,
            fallbackKey: Self.fallbackAutoBackupKey
        ), !existing.isEmpty {
            return existing
        }
        let secret = Self.toHex(Self.generateRandomBytes(count: 32))
        writeSecret(secret, account: Self.accountAutoBackupSecret, fallbackKey: Self.fallbackAutoBackupKey)
        return secret
    }

    // MARK: - Shake-to-Privacy Accelerometer Listener

    public func startShakeDetection(
        thresholdG: Double = ShakeDetector.defaultThresholdG,
        debounceMs: Int = 700,
        onShake: @escaping @Sendable () -> Void
    ) {
        #if canImport(CoreMotion) && os(iOS)
        guard motionManager.isAccelerometerAvailable else { return }
        motionManager.accelerometerUpdateInterval = 0.05
        let debounceSec = Double(max(0, debounceMs)) / 1000.0

        motionManager.startAccelerometerUpdates(to: .main) { [weak self] data, _ in
            guard let self, let acc = data?.acceleration else { return }
            if ShakeDetector.isShakeAcceleration(x: acc.x, y: acc.y, z: acc.z, thresholdG: thresholdG) {
                let now = ProcessInfo.processInfo.systemUptime
                if now - self.lastShakeTimestamp >= debounceSec {
                    self.lastShakeTimestamp = now
                    onShake()
                }
            }
        }
        #endif
    }

    public func stopShakeDetection() {
        #if canImport(CoreMotion) && os(iOS)
        if motionManager.isAccelerometerActive {
            motionManager.stopAccelerometerUpdates()
        }
        #endif
    }

    // MARK: - Cryptographic Primitives

    public static func hashPinPBKDF2(pin: String, salt: Data) -> String {
        guard !salt.isEmpty else { return "" }
        let passwordLength = pin.utf8.count
        var derivedKey = Data(count: keyLengthBytes)
        let status = derivedKey.withUnsafeMutableBytes { derivedBytes -> Int32 in
            guard let derivedBase = derivedBytes.bindMemory(to: UInt8.self).baseAddress else {
                return Int32(kCCMemoryFailure)
            }
            return salt.withUnsafeBytes { saltBytes -> Int32 in
                guard let saltBase = saltBytes.bindMemory(to: UInt8.self).baseAddress else {
                    return Int32(kCCParamError)
                }
                return pin.withCString { passPtr in
                    CCKeyDerivationPBKDF(
                        CCPBKDFAlgorithm(kCCPBKDF2),
                        passPtr,
                        passwordLength,
                        saltBase,
                        salt.count,
                        CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
                        pbkdf2Iterations,
                        derivedBase,
                        keyLengthBytes
                    )
                }
            }
        }
        guard status == kCCSuccess else { return "" }
        return toHex(derivedKey)
    }

    public static func constantTimeEquals(_ lhs: Data, _ rhs: Data) -> Bool {
        guard lhs.count == rhs.count else { return false }
        var diff: UInt8 = 0
        for (a, b) in zip(lhs, rhs) {
            diff |= (a ^ b)
        }
        return diff == 0
    }

    public static func generateRandomBytes(count: Int) -> Data {
        guard count > 0 else { return Data() }
        var bytes = [UInt8](repeating: 0, count: count)
        #if canImport(Security)
        let status = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        if status == errSecSuccess {
            return Data(bytes)
        }
        #endif
        var rng = SystemRandomNumberGenerator()
        for idx in 0..<count {
            bytes[idx] = UInt8.random(in: 0...255, using: &rng)
        }
        return Data(bytes)
    }

    public static func toHex(_ data: Data) -> String {
        data.map { String(format: "%02x", $0) }.joined()
    }

    public static func fromHex(_ hex: String) -> Data? {
        let cleaned = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        guard cleaned.count % 2 == 0 else { return nil }
        var data = Data(capacity: cleaned.count / 2)
        var idx = cleaned.startIndex
        while idx < cleaned.endIndex {
            let nextIdx = cleaned.index(idx, offsetBy: 2)
            guard let byte = UInt8(cleaned[idx..<nextIdx], radix: 16) else {
                return nil
            }
            data.append(byte)
            idx = nextIdx
        }
        return data
    }

    // MARK: - Keychain + Headless CI Fallback Storage

    private func writeSecret(_ value: String, account: String, fallbackKey: String) {
        let data = Data(value.utf8)
        #if canImport(Security)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: Self.keychainService,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
        var addQuery = query
        addQuery[kSecValueData as String] = data
        addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        let status = SecItemAdd(addQuery as CFDictionary, nil)
        if status == errSecSuccess {
            lockObj.lock()
            memorySecrets[account] = value
            lockObj.unlock()
            return
        }
        #endif
        // Fallback when Keychain returns errSecMissingEntitlement (-34018) in SwiftPM macOS tests
        lockObj.lock()
        memorySecrets[account] = value
        lockObj.unlock()
        UserDefaults.standard.set(value, forKey: fallbackKey)
    }

    private func readSecret(account: String, fallbackKey: String) -> String? {
        #if canImport(Security)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: Self.keychainService,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecSuccess, let data = result as? Data, let str = String(data: data, encoding: .utf8) {
            return str
        }
        #endif
        lockObj.lock()
        let mem = memorySecrets[account]
        lockObj.unlock()
        return mem ?? UserDefaults.standard.string(forKey: fallbackKey)
    }

    private func deleteSecret(account: String, fallbackKey: String) {
        #if canImport(Security)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: Self.keychainService,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
        #endif
        lockObj.lock()
        memorySecrets.removeValue(forKey: account)
        lockObj.unlock()
        UserDefaults.standard.removeObject(forKey: fallbackKey)
    }
}
