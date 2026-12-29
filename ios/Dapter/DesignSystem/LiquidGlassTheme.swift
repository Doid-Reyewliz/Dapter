//
//  LiquidGlassTheme.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Design tokens, adaptive light/dark color palettes, gradients, shadow hierarchies,
//  corner radii, and spring motion constants for the Liquid Glass design language.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

// MARK: - Color Hex & Adaptive Initializers
extension Color {
    /// Initializes a SwiftUI `Color` from a 3- or 6-character hex string (e.g. "#090D16" or "090D16").
    public init(hex: String, opacity: Double = 1.0) {
        let hexCleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: hexCleaned).scanHexInt64(&int)
        let r, g, b: UInt64
        switch hexCleaned.count {
        case 3: // RGB (12-bit)
            (r, g, b) = ((int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6: // RGB (24-bit)
            (r, g, b) = (int >> 16, int >> 8 & 0xFF, int & 0xFF)
        default:
            (r, g, b) = (0, 0, 0)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255,
            green: Double(g) / 255,
            blue: Double(b) / 255,
            opacity: opacity
        )
    }

    /// Creates a dynamic color adapting cleanly between Light and Dark appearances on iOS & macOS.
    public static func adaptive(light: Color, dark: Color) -> Color {
        #if canImport(UIKit)
        return Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(dark) : UIColor(light)
        })
        #elseif canImport(AppKit)
        return Color(NSColor(name: nil) { appearance in
            let match = appearance.bestMatch(from: [.darkAqua, .aqua])
            return match == .darkAqua ? NSColor(dark) : NSColor(light)
        })
        #else
        return dark
        #endif
    }
}

// MARK: - Liquid Glass Design System
public enum LiquidGlassTheme {

    // MARK: - Color Tokens
    public enum Colors {
        // MARK: Background Tiers
        /// Liquid midnight base (#090D16) - deepest dark canvas layer
        public static let midnightBase = Color(hex: "#090D16")
        /// Liquid midnight elevated (#0F172A) - deep slate canvas transition
        public static let midnightElevated = Color(hex: "#0F172A")
        /// Subtle dark surface (#1E293B) - secondary depth plane
        public static let slateSurface = Color(hex: "#1E293B")

        // MARK: Light Mode Counterparts
        /// Light mode canvas base
        public static let lightCanvas = Color(hex: "#F8FAFC")
        /// Light mode secondary elevation
        public static let lightSurface = Color(hex: "#F1F5F9")

        // MARK: Adaptive Glass Surface Opacities
        /// Nested row / chip backdrop
        public static let glassFillSubtle = Color.adaptive(
            light: Color(hex: "#0F172A").opacity(0.045),
            dark: Color.white.opacity(0.06)
        )
        /// Standard glass card surface
        public static let glassFillStandard = Color.adaptive(
            light: Color.white.opacity(0.72),
            dark: Color.white.opacity(0.09)
        )
        /// Elevated interactive glass surface
        public static let glassFillElevated = Color.adaptive(
            light: Color.white.opacity(0.88),
            dark: Color.white.opacity(0.14)
        )
        /// Focused/Active glass highlight
        public static let glassFillActive = Color.adaptive(
            light: Color(hex: "#0F172A").opacity(0.09),
            dark: Color.white.opacity(0.20)
        )
        /// Solid/frosted sheet & card backing surface
        public static let cardSurface = Color.adaptive(
            light: Color.white.opacity(0.84),
            dark: Color(hex: "#0F172A").opacity(0.78)
        )
        /// Adaptive elevation shadow color
        public static let shadowColor = Color.adaptive(
            light: Color(hex: "#0F172A").opacity(0.10),
            dark: Color.black.opacity(0.32)
        )

        // MARK: Specular Edge Highlights
        /// Top-leading primary specular highlight (directional light reflection)
        public static let specularHighlightPrimary = Color.adaptive(
            light: Color.white.opacity(0.95),
            dark: Color.white.opacity(0.35)
        )
        /// Intermediate specular mid-tone
        public static let specularHighlightMid = Color.adaptive(
            light: Color(hex: "#0F172A").opacity(0.08),
            dark: Color.white.opacity(0.06)
        )
        /// Bottom-trailing ambient bounce reflection
        public static let specularHighlightSecondary = Color.adaptive(
            light: Color(hex: "#0F172A").opacity(0.14),
            dark: Color.white.opacity(0.18)
        )

        // MARK: Vibrant Adaptive Accent Tokens
        /// Vibrant Cyan - dynamic growth, balances, primary actions
        public static let cyan = Color.adaptive(
            light: Color(hex: "#0891B2"),
            dark: Color(hex: "#06B6D4")
        )
        /// Vibrant Emerald - income, positive cashflow, targets reached
        public static let emerald = Color.adaptive(
            light: Color(hex: "#059669"),
            dark: Color(hex: "#10B981")
        )
        /// Vibrant Indigo - core branding, intelligence, insights
        public static let indigo = Color.adaptive(
            light: Color(hex: "#4F46E5"),
            dark: Color(hex: "#6366F1")
        )
        /// Vibrant Purple - categories, secondary metrics, subscriptions
        public static let purple = Color.adaptive(
            light: Color(hex: "#7C3AED"),
            dark: Color(hex: "#8B5CF6")
        )
        /// Vibrant Amber - warnings, attention, upcoming bills
        public static let amber = Color.adaptive(
            light: Color(hex: "#D97706"),
            dark: Color(hex: "#F59E0B")
        )
        /// Vibrant Crimson - expenses, alerts, threshold breaches
        public static let crimson = Color.adaptive(
            light: Color(hex: "#DC2626"),
            dark: Color(hex: "#EF4444")
        )
        /// Muted Slate - secondary labels, inactive states, subtle icons
        public static let mutedSlate = Color.adaptive(
            light: Color(hex: "#475569"),
            dark: Color(hex: "#94A3B8")
        )

        // MARK: Typography High-Contrast Adaptive Colors (WCAG >= 4.5:1)
        /// Primary foreground text (#0F172A light / #FFFFFF dark)
        public static let textPrimary = Color.adaptive(
            light: Color(hex: "#0F172A"),
            dark: Color.white
        )
        /// Secondary foreground text (#475569 light / #94A3B8 dark)
        public static let textSecondary = Color.adaptive(
            light: Color(hex: "#475569"),
            dark: Color(hex: "#94A3B8")
        )
        /// Tertiary muted detail text (#64748B light / #7B8CA4 dark)
        public static let textTertiary = Color.adaptive(
            light: Color(hex: "#64748B"),
            dark: Color(hex: "#7B8CA4")
        )
        /// High contrast dark text for light surfaces
        public static let textDark = Color(hex: "#0F172A")

        // MARK: Convenience Interop Aliases
        public static var accentCyan: Color { cyan }
        public static var accentEmerald: Color { emerald }
        public static var accentIndigo: Color { indigo }
        public static var accentPurple: Color { purple }
        public static var accentAmber: Color { amber }
        public static var accentCrimson: Color { crimson }
        public static var textMuted: Color { textTertiary }
    }

    // MARK: - Gradient Tokens
    public enum Gradients {
        /// Directional specular border gradient mimicking top-left key illumination
        public static let specularBorder = LinearGradient(
            stops: [
                .init(color: Colors.specularHighlightPrimary, location: 0.0),
                .init(color: Colors.specularHighlightMid, location: 0.45),
                .init(color: Colors.specularHighlightSecondary, location: 1.0)
            ],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )

        /// Subtle diagonal sheen sweep across the glass surface
        public static let glassShine = LinearGradient(
            stops: [
                .init(color: Color.white.opacity(0.12), location: 0.0),
                .init(color: Color.white.opacity(0.02), location: 0.4),
                .init(color: Color.clear, location: 1.0)
            ],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )

        /// Primary brand accent gradient: Indigo -> Cyan
        public static let brandPrimary = LinearGradient(
            colors: [Colors.indigo, Colors.cyan],
            startPoint: .leading,
            endPoint: .trailing
        )

        /// Positive cashflow / savings gradient: Emerald -> Cyan
        public static let positiveMesh = LinearGradient(
            colors: [Colors.emerald, Colors.cyan],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )

        /// Vibrant highlight gradient: Purple -> Indigo
        public static let purpleIndigo = LinearGradient(
            colors: [Colors.purple, Colors.indigo],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )

        /// Alert / Expense gradient: Crimson -> Amber
        public static let warningGradient = LinearGradient(
            colors: [Colors.crimson, Colors.amber],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )

        /// Radial mesh glow generator for dynamic background orbs
        public static func meshOrb(color: Color) -> RadialGradient {
            RadialGradient(
                colors: [
                    color.opacity(0.55),
                    color.opacity(0.25),
                    color.opacity(0.0)
                ],
                center: .center,
                startRadius: 20,
                endRadius: 220
            )
        }
    }

    // MARK: - Corner Radii
    public enum Radii {
        /// Bento and content cards (24pt)
        public static let card: CGFloat = 24
        /// Primary and secondary action buttons (16pt)
        public static let button: CGFloat = 16
        /// Floating tab bar, pills, chips, and filters (32pt)
        public static let pill: CGFloat = 32
        /// Modal sheets, alert dialogs, popovers (28pt)
        public static let dialog: CGFloat = 28
        /// Badges, small tags, sub-indicators (12pt)
        public static let badge: CGFloat = 12
        /// Inner child nested containers inside cards (16pt)
        public static let nestedCard: CGFloat = 16
    }

    // MARK: - Shadow & Depth Standards
    public enum Shadows {
        /// Ambient low-frequency shadow for floating optical glass depth
        public static func applyFloatingDepth<T: View>(to view: T) -> some View {
            view
                .shadow(color: Colors.shadowColor, radius: 24, x: 0, y: 12)
                .shadow(color: Colors.shadowColor.opacity(0.65), radius: 6, x: 0, y: 3)
        }

        /// Glowing colored shadow for focused or highlighted states
        public static func applyGlow<T: View>(to view: T, color: Color, radius: CGFloat = 16, opacity: Double = 0.35) -> some View {
            view
                .shadow(color: color.opacity(opacity), radius: radius, x: 0, y: 4)
        }
    }

    // MARK: - Motion & Animation Standards
    public enum Motion {
        /// Standard liquid spring for smooth transitions and card opens
        public static let springDefault = Animation.spring(response: 0.36, dampingFraction: 0.76)
        /// Snappy responsive spring for buttons, tabs, and micro-interactions
        public static let springSnappy = Animation.spring(response: 0.25, dampingFraction: 0.70)
        /// Smooth fluid spring for drag gestures and sheets
        public static let springSmooth = Animation.spring(response: 0.48, dampingFraction: 0.84)
        /// Subtle floating animation for background mesh orbs (continuous drift)
        public static let ambientMesh = Animation.easeInOut(duration: 9.0).repeatForever(autoreverses: true)
    }
}

// MARK: - Global Interop Typealias
public typealias LiquidGlassColors = LiquidGlassTheme.Colors
