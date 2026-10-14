//
//  LiquidGlassModifiers.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Custom SwiftUI ViewModifiers implementing optical glass refraction,
//  specular edge reflections, ambient glows, and spring-tactile press states.
//

import SwiftUI

// MARK: - Liquid Glass Modifier
public struct LiquidGlassModifier: ViewModifier {
    public let cornerRadius: CGFloat
    public let strokeColor: Color?
    public let isInteractive: Bool
    public let material: Material
    
    public init(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        strokeColor: Color? = nil,
        isInteractive: Bool = false,
        material: Material = .ultraThinMaterial
    ) {
        self.cornerRadius = cornerRadius
        self.strokeColor = strokeColor
        self.isInteractive = isInteractive
        self.material = material
    }
    
    public func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        
        content
            .background {
                ZStack {
                    // 1. Apple Ultra-Thin Material for physical refraction of underlying elements
                    shape
                        .fill(material)
                    
                    // 2. Tinted frosted surface layer
                    shape
                        .fill(isInteractive ? LiquidGlassTheme.Colors.glassFillElevated : LiquidGlassTheme.Colors.glassFillStandard)
                    
                    // 3. Directional specular sheen overlay (top-leading to bottom-trailing)
                    shape
                        .fill(LiquidGlassTheme.Gradients.glassShine)
                }
            }
            .overlay {
                // 4. Directional specular light reflection border
                if let strokeColor = strokeColor {
                    shape
                        .strokeBorder(strokeColor, lineWidth: 1.0)
                } else {
                    shape
                        .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
                }
            }
            .clipShape(shape)
            // 5. Multi-stop optical floating shadow
            .shadow(color: Color.black.opacity(0.28), radius: 18, x: 0, y: 10)
            .shadow(color: Color.black.opacity(0.12), radius: 4, x: 0, y: 2)
    }
}

// MARK: - Specular Border Modifier
public struct SpecularBorderModifier: ViewModifier {
    public let cornerRadius: CGFloat
    public let lineWidth: CGFloat
    
    public init(cornerRadius: CGFloat = LiquidGlassTheme.Radii.card, lineWidth: CGFloat = 1.0) {
        self.cornerRadius = cornerRadius
        self.lineWidth = lineWidth
    }
    
    public func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .overlay(
                shape
                    .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: lineWidth)
            )
    }
}

// MARK: - Liquid Glow Modifier
public struct LiquidGlowModifier: ViewModifier {
    public let color: Color
    public let radius: CGFloat
    public let opacity: Double
    
    public init(color: Color, radius: CGFloat = 16, opacity: Double = 0.3) {
        self.color = color
        self.radius = radius
        self.opacity = opacity
    }
    
    public func body(content: Content) -> some View {
        content
            .shadow(color: color.opacity(opacity), radius: radius, x: 0, y: 0)
            .shadow(color: color.opacity(opacity * 0.6), radius: radius * 0.5, x: 0, y: 2)
    }
}

// MARK: - Glass Interactive Press Modifier & ButtonStyle
public struct GlassInteractivePressModifier: ViewModifier {
    @State private var isPressed: Bool = false
    public let scale: CGFloat
    public let triggerHaptic: Bool
    
    public init(scale: CGFloat = 0.97, triggerHaptic: Bool = true) {
        self.scale = scale
        self.triggerHaptic = triggerHaptic
    }
    
    public func body(content: Content) -> some View {
        content
            .scaleEffect(isPressed ? scale : 1.0)
            .opacity(isPressed ? 0.92 : 1.0)
            .animation(LiquidGlassTheme.Motion.springSnappy, value: isPressed)
            .simultaneousGesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { _ in
                        if !isPressed {
                            isPressed = true
                            if triggerHaptic {
                                HapticFeedback.playGlassTap()
                            }
                        }
                    }
                    .onEnded { _ in
                        isPressed = false
                    }
            )
    }
}

/// ButtonStyle providing a tactile spring press with haptic feedback for Liquid Glass controls
public struct GlassInteractiveButtonStyle: ButtonStyle {
    public let scale: CGFloat
    public let triggerHaptic: Bool
    
    public init(scale: CGFloat = 0.96, triggerHaptic: Bool = true) {
        self.scale = scale
        self.triggerHaptic = triggerHaptic
    }
    
    public func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? scale : 1.0)
            .opacity(configuration.isPressed ? 0.88 : 1.0)
            .animation(LiquidGlassTheme.Motion.springSnappy, value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, isPressed in
                if isPressed && triggerHaptic {
                    HapticFeedback.playGlassTap()
                }
            }
    }
}

// MARK: - View Extensions
public extension View {
    /// Applies the signature Liquid Glass frosted background with specular highlights and depth shadow.
    func liquidGlass(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        strokeColor: Color? = nil,
        isInteractive: Bool = false,
        material: Material = .ultraThinMaterial
    ) -> some View {
        modifier(LiquidGlassModifier(
            cornerRadius: cornerRadius,
            strokeColor: strokeColor,
            isInteractive: isInteractive,
            material: material
        ))
    }
    
    /// Applies a directional specular highlight border imitating top-left key light illumination.
    func specularBorder(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        lineWidth: CGFloat = 1.0
    ) -> some View {
        modifier(SpecularBorderModifier(cornerRadius: cornerRadius, lineWidth: lineWidth))
    }
    
    /// Adds an ambient optical glow behind the view in the specified brand or category accent.
    func liquidGlow(
        color: Color,
        radius: CGFloat = 16,
        opacity: Double = 0.3
    ) -> some View {
        modifier(LiquidGlowModifier(color: color, radius: radius, opacity: opacity))
    }
    
    /// Adds tactile spring scaling and glass tap haptics to interactive views.
    func glassInteractivePress(
        scale: CGFloat = 0.97,
        triggerHaptic: Bool = true
    ) -> some View {
        modifier(GlassInteractivePressModifier(scale: scale, triggerHaptic: triggerHaptic))
    }
    
    /// Convenience modifier for pill-shaped elements (tabs, filters, chips).
    func liquidGlassPill(strokeColor: Color? = nil, isInteractive: Bool = false) -> some View {
        liquidGlass(
            cornerRadius: LiquidGlassTheme.Radii.pill,
            strokeColor: strokeColor,
            isInteractive: isInteractive
        )
    }
}
