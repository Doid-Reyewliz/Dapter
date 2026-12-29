//
//  HapticFeedback.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Centralized haptic feedback engine with UIKit integration and cross-platform safety.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

/// Provides tactile physical sensations for Liquid Glass interactions.
/// Designed for minimum latency by preparing feedback generators in advance.
@MainActor
public enum HapticFeedback {
    
    // MARK: - Impact Generators (Cached for responsiveness)
    #if os(iOS)
    private static let lightGenerator = UIImpactFeedbackGenerator(style: .light)
    private static let mediumGenerator = UIImpactFeedbackGenerator(style: .medium)
    private static let heavyGenerator = UIImpactFeedbackGenerator(style: .heavy)
    private static let softGenerator = UIImpactFeedbackGenerator(style: .soft)
    private static let rigidGenerator = UIImpactFeedbackGenerator(style: .rigid)
    private static let selectionGenerator = UISelectionFeedbackGenerator()
    private static let notificationGenerator = UINotificationFeedbackGenerator()
    #endif
    
    // MARK: - Public Triggers
    
    /// Trigger a gentle selection tick (tab bar switch, segmented control, slider).
    public static func selection() {
        #if os(iOS)
        selectionGenerator.prepare()
        selectionGenerator.selectionChanged()
        #endif
    }
    
    /// Light impact for standard touch, toggle, or soft glass surface interaction.
    public static func light() {
        #if os(iOS)
        lightGenerator.prepare()
        lightGenerator.impactOccurred()
        #endif
    }
    
    /// Medium impact for primary actions, card expansion, or confirmation.
    public static func medium() {
        #if os(iOS)
        mediumGenerator.prepare()
        mediumGenerator.impactOccurred()
        #endif
    }
    
    /// Heavy impact for destructive or significant high-priority triggers.
    public static func heavy() {
        #if os(iOS)
        heavyGenerator.prepare()
        heavyGenerator.impactOccurred()
        #endif
    }
    
    /// Soft velvety impact for fluid glass button presses and smooth gestures.
    public static func soft() {
        #if os(iOS)
        softGenerator.prepare()
        softGenerator.impactOccurred()
        #endif
    }
    
    /// Rigid crisp impact for boundary reaches, snap-to-grid, or hard stops.
    public static func rigid() {
        #if os(iOS)
        rigidGenerator.prepare()
        rigidGenerator.impactOccurred()
        #endif
    }
    
    /// Custom glass tap feeling: combines soft impact with responsive timing.
    public static func playGlassTap() {
        #if os(iOS)
        softGenerator.prepare()
        softGenerator.impactOccurred(intensity: 0.85)
        #endif
    }
    
    /// Tactile confirmation for completed transactions, goal additions, or imports.
    public static func success() {
        #if os(iOS)
        notificationGenerator.prepare()
        notificationGenerator.notificationOccurred(.success)
        #endif
    }
    
    /// Warning tactile indicator for budget thresholds or cautionary states.
    public static func warning() {
        #if os(iOS)
        notificationGenerator.prepare()
        notificationGenerator.notificationOccurred(.warning)
        #endif
    }
    
    /// Error tactile feedback for invalid input, sync errors, or failed operations.
    public static func error() {
        #if os(iOS)
        notificationGenerator.prepare()
        notificationGenerator.notificationOccurred(.error)
        #endif
    }
}
