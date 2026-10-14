//
//  LiquidGlassTheme.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Design tokens, color palettes, gradients, shadow hierarchies, corner radii,
//  and spring motion constants for the Liquid Glass design language.
//

import SwiftUI

// MARK: - Color Hex Initializer
extension Color {
    /// Initializes a SwiftUI `Color` from a 6-character hex string (e.g. "#090D16" or "090D16").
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
}

// MARK: - Liquid Glass Design System
public enum LiquidGlassTheme {
    
    // MARK: - Color Tokens
    public enum Colors {
        // MARK: Background Tiers
        /// Liquid midnight base (#090D16) - deepest canvas layer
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
        
        // MARK: Glass Surface Opacities
        /// Subtle glass backdrop (6% white fill)
        public static let glassFillSubtle = Color.white.opacity(0.06)
        /// Standard glass card surface (9% white fill)
        public static let glassFillStandard = Color.white.opacity(0.09)
        /// Elevated interactive glass surface (14% white fill)
        public static let glassFillElevated = Color.white.opacity(0.14)
        /// Focused/Active glass highlight (20% white fill)
        public static let glassFillActive = Color.white.opacity(0.20)
        
        // MARK: Specular Edge Highlights
        /// Top-leading primary specular highlight (directional light reflection)
        public static let specularHighlightPrimary = Color.white.opacity(0.35)
        /// Intermediate specular mid-tone
        public static let specularHighlightMid = Color.white.opacity(0.06)
        /// Bottom-trailing ambient bounce reflection
        public static let specularHighlightSecondary = Color.white.opacity(0.18)
        
        // MARK: Vibrant Accent Tokens
        /// Vibrant Cyan (#06B6D4) - dynamic growth, balances, primary actions
        public static let cyan = Color(hex: "#06B6D4")
        /// Vibrant Emerald (#10B981) - income, positive cashflow, targets reached
        public static let emerald = Color(hex: "#10B981")
        /// Vibrant Indigo (#6366F1) - core branding, intelligence, insights
        public static let indigo = Color(hex: "#6366F1")
        /// Vibrant Purple (#8B5CF6) - categories, secondary metrics, subscriptions
        public static let purple = Color(hex: "#8B5CF6")
        /// Vibrant Amber (#F59E0B) - warnings, attention, upcoming bills
        public static let amber = Color(hex: "#F59E0B")
        /// Vibrant Crimson (#EF4444) - expenses, alerts, threshold breaches
        public static let crimson = Color(hex: "#EF4444")
        /// Muted Slate (#94A3B8) - secondary labels, inactive states, subtle icons
        public static let mutedSlate = Color(hex: "#94A3B8")
        
        // MARK: Convenience Aliases
        public static let accentCyan = cyan
        public static let accentEmerald = emerald
        public static let accentIndigo = indigo
        public static let accentPurple = purple
        public static let accentAmber = amber
        public static let accentCrimson = crimson
        public static let textMuted = textTertiary
        
        // MARK: Typography High-Contrast Colors (WCAG AAA compliant)
        /// Primary foreground text (pure white for 12+:1 contrast on midnight)
        public static let textPrimary = Color.white
        /// Secondary foreground text (#94A3B8 slate 400 - 5.5:1 contrast)
        public static let textSecondary = Color(hex: "#94A3B8")
        /// Tertiary muted detail text (#64748B slate 500)
        public static let textTertiary = Color(hex: "#64748B")
        /// High contrast dark text for light mode
        public static let textDark = Color(hex: "#0F172A")
        
        // MARK: Interop Aliases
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
                // Ambient soft blur for room elevation
                .shadow(color: Color.black.opacity(0.35), radius: 24, x: 0, y: 12)
                // Directional tight key shadow for sharpness
                .shadow(color: Color.black.opacity(0.20), radius: 6, x: 0, y: 3)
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
