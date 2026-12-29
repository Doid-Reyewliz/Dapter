//
//  ArchitectureSpec.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Source of Truth for Dapter iOS Architecture, Design System Tokens, and APIs
//

import SwiftUI

// MARK: - Design System Tokens & Specs
/*
 LIQUID GLASS DESIGN SYSTEM (iOS):
 1. Surface Philosophy:
    - Optical depth with .ultraThinMaterial and .thinMaterial
    - Multi-stop specular highlight borders (White 30% -> White 5% -> White 15%)
    - Directional top-left light source reflection
    - Fluid background ambient orbs (Indigo, Cyan, Emerald) that illuminate the frosted glass
    - Pill shapes and high corner radii (20pt - 28pt)
 
 2. Color Tokens:
    - Background: Color(hex: "#090D16") to Color(hex: "#0F172A")
    - Glass Card: Color.white.opacity(0.08) over .ultraThinMaterial
    - Specular Border: LinearGradient(colors: [Color.white.opacity(0.35), Color.white.opacity(0.05), Color.white.opacity(0.20)], startPoint: .topLeading, endPoint: .bottomTrailing)
    - Accent Cyan: Color(hex: "#06B6D4")
    - Accent Emerald: Color(hex: "#10B981")
    - Accent Indigo: Color(hex: "#6366F1")
    - Accent Violet: Color(hex: "#8B5CF6")
    - Accent Amber: Color(hex: "#F59E0B")
    - Accent Crimson: Color(hex: "#EF4444")
 
 3. Typography:
    - SF Pro Display & SF Pro Rounded for digits (.monospacedDigit())
    - High legibility, 4.5:1 minimum contrast ratio
 
 4. Motion & Tactile:
    - Springs: .spring(response: 0.36, dampingFraction: 0.76)
    - Tactile: UIImpactFeedbackGenerator / UISelectionFeedbackGenerator
*/

public enum LiquidGlassConstants {
    public static let cardCornerRadius: CGFloat = 24
    public static let pillCornerRadius: CGFloat = 32
    public static let borderWidth: CGFloat = 1.0
    public static let shadowRadius: CGFloat = 16
    public static let standardPadding: CGFloat = 16
}
