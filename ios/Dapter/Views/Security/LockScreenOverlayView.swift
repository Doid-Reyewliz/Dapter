//
//  LockScreenOverlayView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  PIN + FaceID / TouchID Lock Screen overlay powered by SecurityService.
//

import SwiftUI

public struct LockScreenOverlayView: View {
    @Environment(AppState.self) private var appState

    public let onUnlocked: () -> Void

    @State private var enteredPin: String = ""
    @State private var isErrorShake: Bool = false
    @State private var errorMessage: String? = nil
    @State private var isAuthenticatingBiometric: Bool = false

    private let pinLength = 4
    private let security = SecurityService.shared

    public init(onUnlocked: @escaping () -> Void) {
        self.onUnlocked = onUnlocked
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        TimelineView(.periodic(from: .now, by: 1.0)) { context in
            let remainingLockout = security.remainingLockoutSeconds(at: context.date)
            let isLockedOut = remainingLockout > 0

            ZStack {
                LiquidMeshBackground()
                    .ignoresSafeArea()

                Rectangle()
                    .fill(.ultraThinMaterial)
                    .ignoresSafeArea()

                VStack(spacing: 28) {
                    Spacer()

                    // Lock Icon & Title
                    VStack(spacing: 12) {
                        ZStack {
                            Circle()
                                .fill(isLockedOut ? LiquidGlassTheme.Gradients.warningGradient : LiquidGlassTheme.Gradients.brandPrimary)
                                .frame(width: 72, height: 72)
                                .shadow(color: (isLockedOut ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.cyan).opacity(0.45), radius: 16, x: 0, y: 6)

                            Image(systemName: isLockedOut ? "clock.badge.exclamationmark.fill" : "lock.shield.fill")
                                .font(.system(size: 32, weight: .semibold))
                                .foregroundStyle(Color.white)
                        }

                        Text(loc.lockScreenTitle)
                            .font(.system(size: 24, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        if isLockedOut {
                            Text("\(loc.lockoutCountdownLabel) \(formatCountdown(remainingLockout))")
                                .font(.system(size: 14, weight: .semibold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                .multilineTextAlignment(.center)
                        } else {
                            Text(errorMessage ?? loc.enterPin)
                                .font(.system(size: 14, weight: .medium))
                                .foregroundStyle(errorMessage != nil ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.textSecondary)
                                .multilineTextAlignment(.center)
                        }
                    }

                    // 4-Digit PIN Dots
                    HStack(spacing: 18) {
                        ForEach(0..<pinLength, id: \.self) { index in
                            let filled = index < enteredPin.count
                            Circle()
                                .fill(filled ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.glassFillSubtle)
                                .frame(width: 16, height: 16)
                                .overlay(
                                    Circle()
                                        .strokeBorder(
                                            filled ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                            lineWidth: 1.5
                                        )
                                )
                                .scaleEffect(filled ? 1.15 : 1.0)
                                .animation(LiquidGlassTheme.Motion.springSnappy, value: enteredPin.count)
                        }
                    }
                    .offset(x: isErrorShake ? -10 : 0)
                    .opacity(isLockedOut ? 0.45 : 1.0)

                    // Numeric Keypad
                    VStack(spacing: 14) {
                        ForEach(keypadRows, id: \.self) { row in
                            HStack(spacing: 20) {
                                ForEach(row, id: \.self) { key in
                                    keypadButton(for: key, isLockedOut: isLockedOut)
                                }
                            }
                        }
                    }
                    .padding(.top, 8)
                    .opacity(isLockedOut ? 0.5 : 1.0)

                    // Biometric Unlock Action
                    if security.isBiometricEnabled && security.isBiometricAvailable {
                        Button {
                            triggerBiometrics()
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "faceid")
                                    .font(.system(size: 18, weight: .semibold))
                                Text(loc.unlockWithBiometrics)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                            }
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .padding(.horizontal, 18)
                            .padding(.vertical, 10)
                            .liquidGlassPill(strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.35), isInteractive: true)
                        }
                        .buttonStyle(GlassInteractiveButtonStyle())
                        .disabled(isAuthenticatingBiometric)
                    }

                    Spacer()
                }
                .padding(.horizontal, 24)
            }
        }
        .onAppear {
            if security.isBiometricEnabled && security.isBiometricAvailable {
                triggerBiometrics()
            }
        }
    }

    private func formatCountdown(_ seconds: Int) -> String {
        let mins = seconds / 60
        let secs = seconds % 60
        if mins > 0 {
            return String(format: "%d:%02d", mins, secs)
        }
        return "\(secs)\(loc.lockoutSecondsUnit)"
    }

    private var keypadRows: [[String]] {
        [
            ["1", "2", "3"],
            ["4", "5", "6"],
            ["7", "8", "9"],
            ["bio", "0", "del"]
        ]
    }

    @ViewBuilder
    private func keypadButton(for key: String, isLockedOut: Bool) -> some View {
        if key == "bio" {
            if security.isBiometricEnabled && security.isBiometricAvailable {
                Button {
                    triggerBiometrics()
                } label: {
                    Image(systemName: "faceid")
                        .font(.system(size: 22, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        .frame(width: 72, height: 72)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(Circle())
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            } else {
                Color.clear.frame(width: 72, height: 72)
            }
        } else if key == "del" {
            Button {
                if !enteredPin.isEmpty {
                    HapticFeedback.light()
                    enteredPin.removeLast()
                    errorMessage = nil
                }
            } label: {
                Image(systemName: "delete.left.fill")
                    .font(.system(size: 20, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .frame(width: 72, height: 72)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .disabled(isLockedOut)
        } else {
            Button {
                if !isLockedOut {
                    appendDigit(key)
                }
            } label: {
                Text(key)
                    .font(.system(size: 26, weight: .semibold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .frame(width: 72, height: 72)
                    .background(.ultraThinMaterial)
                    .background(LiquidGlassTheme.Colors.glassFillStandard)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .disabled(isLockedOut)
        }
    }

    private func appendDigit(_ digit: String) {
        guard enteredPin.count < pinLength else { return }
        HapticFeedback.selection()
        errorMessage = nil
        enteredPin.append(digit)

        if enteredPin.count == pinLength {
            validateEnteredPin()
        }
    }

    private func validateEnteredPin() {
        if security.verifyPin(enteredPin) {
            HapticFeedback.success()
            enteredPin = ""
            onUnlocked()
        } else {
            HapticFeedback.error()
            errorMessage = loc.wrongPin
            withAnimation(.spring(response: 0.18, dampingFraction: 0.25)) {
                isErrorShake = true
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                isErrorShake = false
                enteredPin = ""
            }
        }
    }

    private func triggerBiometrics() {
        guard !isAuthenticatingBiometric else { return }
        isAuthenticatingBiometric = true
        Task {
            let success = await security.authenticateWithBiometrics(reason: loc.unlockWithBiometrics)
            await MainActor.run {
                isAuthenticatingBiometric = false
                if success {
                    HapticFeedback.success()
                    onUnlocked()
                }
            }
        }
    }
}
