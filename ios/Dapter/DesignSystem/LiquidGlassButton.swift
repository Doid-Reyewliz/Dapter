//
//  LiquidGlassButton.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Production-ready Liquid Glass buttons with primary radiant gradients,
//  frosted glass secondary styling, pill capsule filters, and spring tactile feedback.
//

import SwiftUI

// MARK: - Button Style Enums
public enum LiquidGlassButtonStyleType {
    case primary(gradient: LinearGradient = LiquidGlassTheme.Gradients.brandPrimary)
    case secondary
    case glassPill(isSelected: Bool = false)
    case destructive
}

// MARK: - Primary Button Style
public struct LiquidGlassPrimaryButtonStyle: ButtonStyle {
    public let gradient: LinearGradient
    public let cornerRadius: CGFloat

    public init(
        gradient: LinearGradient = LiquidGlassTheme.Gradients.brandPrimary,
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.button
    ) {
        self.gradient = gradient
        self.cornerRadius = cornerRadius
    }

    public func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)

        configuration.label
            .font(.system(size: 16, weight: .semibold, design: .rounded))
            .foregroundStyle(Color.white)
            .padding(.horizontal, 20)
            .frame(height: 52)
            .frame(maxWidth: .infinity)
            .background {
                ZStack {
                    shape.fill(gradient)
                    shape.fill(LiquidGlassTheme.Gradients.glassShine)
                }
            }
            .overlay {
                shape
                    .strokeBorder(
                        LinearGradient(
                            stops: [
                                .init(color: Color.white.opacity(0.45), location: 0.0),
                                .init(color: Color.white.opacity(0.10), location: 0.5),
                                .init(color: Color.white.opacity(0.25), location: 1.0)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1.0
                    )
            }
            .clipShape(shape)
            .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(configuration.isPressed ? 0.20 : 0.40), radius: 14, x: 0, y: 6)
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .opacity(configuration.isPressed ? 0.90 : 1.0)
            .animation(LiquidGlassTheme.Motion.springSnappy, value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, isPressed in
                if isPressed {
                    HapticFeedback.playGlassTap()
                }
            }
    }
}

// MARK: - Secondary Button Style
public struct LiquidGlassSecondaryButtonStyle: ButtonStyle {
    public let cornerRadius: CGFloat
    public let strokeColor: Color?

    public init(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.button,
        strokeColor: Color? = nil
    ) {
        self.cornerRadius = cornerRadius
        self.strokeColor = strokeColor
    }

    public func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)

        configuration.label
            .font(.system(size: 16, weight: .semibold, design: .rounded))
            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            .padding(.horizontal, 20)
            .frame(height: 52)
            .frame(maxWidth: .infinity)
            .background {
                ZStack {
                    shape.fill(.ultraThinMaterial)
                    shape.fill(configuration.isPressed ? LiquidGlassTheme.Colors.glassFillActive : LiquidGlassTheme.Colors.glassFillStandard)
                    shape.fill(LiquidGlassTheme.Gradients.glassShine)
                }
            }
            .overlay {
                if let strokeColor = strokeColor {
                    shape.strokeBorder(strokeColor, lineWidth: 1.0)
                } else {
                    shape.strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
                }
            }
            .clipShape(shape)
            .shadow(color: LiquidGlassTheme.Colors.shadowColor, radius: 10, x: 0, y: 4)
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .animation(LiquidGlassTheme.Motion.springSnappy, value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, isPressed in
                if isPressed {
                    HapticFeedback.playGlassTap()
                }
            }
    }
}

// MARK: - Pill Button Style (Chips & Filters)
public struct LiquidGlassPillButtonStyle: ButtonStyle {
    public let isSelected: Bool
    public let accentColor: Color

    public init(isSelected: Bool = false, accentColor: Color = LiquidGlassTheme.Colors.cyan) {
        self.isSelected = isSelected
        self.accentColor = accentColor
    }

    public func makeBody(configuration: Configuration) -> some View {
        let shape = Capsule()

        configuration.label
            .font(.system(size: 14, weight: isSelected ? .semibold : .medium, design: .rounded))
            .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
            .padding(.horizontal, 16)
            .frame(height: 38)
            .background {
                ZStack {
                    if isSelected {
                        shape.fill(
                            LinearGradient(
                                colors: [accentColor.opacity(0.90), LiquidGlassTheme.Colors.indigo.opacity(0.90)],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                    } else {
                        shape.fill(.ultraThinMaterial)
                        shape.fill(LiquidGlassTheme.Colors.glassFillSubtle)
                    }
                    shape.fill(LiquidGlassTheme.Gradients.glassShine)
                }
            }
            .overlay {
                if isSelected {
                    shape.strokeBorder(Color.white.opacity(0.40), lineWidth: 1.0)
                } else {
                    shape.strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                }
            }
            .clipShape(shape)
            .shadow(
                color: isSelected ? accentColor.opacity(0.32) : LiquidGlassTheme.Colors.shadowColor.opacity(0.5),
                radius: isSelected ? 8 : 4,
                x: 0,
                y: 2
            )
            .scaleEffect(configuration.isPressed ? 0.94 : 1.0)
            .animation(LiquidGlassTheme.Motion.springSnappy, value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, isPressed in
                if isPressed {
                    HapticFeedback.selection()
                }
            }
    }
}

// MARK: - ButtonStyle Static Helpers
public extension ButtonStyle where Self == LiquidGlassPrimaryButtonStyle {
    static var liquidGlassPrimary: LiquidGlassPrimaryButtonStyle {
        LiquidGlassPrimaryButtonStyle()
    }

    static func liquidGlassPrimary(gradient: LinearGradient) -> LiquidGlassPrimaryButtonStyle {
        LiquidGlassPrimaryButtonStyle(gradient: gradient)
    }
}

public extension ButtonStyle where Self == LiquidGlassSecondaryButtonStyle {
    static var liquidGlassSecondary: LiquidGlassSecondaryButtonStyle {
        LiquidGlassSecondaryButtonStyle()
    }
}

public extension ButtonStyle where Self == LiquidGlassPillButtonStyle {
    static func liquidGlassPill(isSelected: Bool = false, accentColor: Color = LiquidGlassTheme.Colors.cyan) -> LiquidGlassPillButtonStyle {
        LiquidGlassPillButtonStyle(isSelected: isSelected, accentColor: accentColor)
    }
}

// MARK: - Standalone LiquidGlassButton View Component
public struct LiquidGlassButton: View {
    public let title: String
    public let icon: String?
    public let style: LiquidGlassButtonStyleType
    public let isFullWidth: Bool
    public let isLoading: Bool
    public let action: () -> Void

    public init(
        title: String,
        icon: String? = nil,
        style: LiquidGlassButtonStyleType = .primary(),
        isFullWidth: Bool = true,
        isLoading: Bool = false,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.icon = icon
        self.style = style
        self.isFullWidth = isFullWidth
        self.isLoading = isLoading
        self.action = action
    }

    public var body: some View {
        Button(action: {
            guard !isLoading else { return }
            action()
        }) {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .tint(styleTint)
                        .scaleEffect(0.9)
                } else if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: 16, weight: .semibold))
                }

                Text(title)
            }
            .frame(maxWidth: isFullWidth ? .infinity : nil)
        }
        .applyStyle(style)
    }

    private var styleTint: Color {
        switch style {
        case .secondary:
            return LiquidGlassTheme.Colors.textPrimary
        case .glassPill(let isSelected):
            return isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary
        default:
            return Color.white
        }
    }
}

// MARK: - Button View Style Dispatcher
private extension View {
    @ViewBuilder
    func applyStyle(_ style: LiquidGlassButtonStyleType) -> some View {
        switch style {
        case .primary(let gradient):
            self.buttonStyle(LiquidGlassPrimaryButtonStyle(gradient: gradient))
        case .secondary:
            self.buttonStyle(LiquidGlassSecondaryButtonStyle())
        case .glassPill(let isSelected):
            self.buttonStyle(LiquidGlassPillButtonStyle(isSelected: isSelected))
        case .destructive:
            self.buttonStyle(LiquidGlassPrimaryButtonStyle(gradient: LiquidGlassTheme.Gradients.warningGradient))
        }
    }
}

// MARK: - Standalone LiquidGlassPill View Component
public struct LiquidGlassPill: View {
    public let title: String
    public let icon: String?
    public let isSelected: Bool
    public let accentColor: Color
    public let action: () -> Void

    public init(
        title: String,
        icon: String? = nil,
        isSelected: Bool = false,
        accentColor: Color = LiquidGlassTheme.Colors.cyan,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.icon = icon
        self.isSelected = isSelected
        self.accentColor = accentColor
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: 12, weight: .semibold))
                }
                Text(title)
            }
        }
        .buttonStyle(LiquidGlassPillButtonStyle(isSelected: isSelected, accentColor: accentColor))
    }
}
