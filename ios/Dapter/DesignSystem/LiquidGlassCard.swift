//
//  LiquidGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Bento-ready glass container component with specular refractive highlights,
//  inner glow, subtle diagonal sheen, and customizable header typography.
//

import SwiftUI

/// Bento-ready glass container with optical depth, frosted refraction, and specular edge lighting.
public struct LiquidGlassCard<Content: View, HeaderView: View>: View {
    private let cornerRadius: CGFloat
    private let strokeColor: Color?
    private let accentColor: Color?
    private let isInteractive: Bool
    private let action: (() -> Void)?
    @ViewBuilder private let header: () -> HeaderView
    @ViewBuilder private let content: () -> Content

    // MARK: - Initializer with Custom Header View
    public init(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        strokeColor: Color? = nil,
        accentColor: Color? = nil,
        isInteractive: Bool = false,
        action: (() -> Void)? = nil,
        @ViewBuilder header: @escaping () -> HeaderView,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.cornerRadius = cornerRadius
        self.strokeColor = strokeColor
        self.accentColor = accentColor
        self.isInteractive = isInteractive
        self.action = action
        self.header = header
        self.content = content
    }

    public var body: some View {
        let cardBody = VStack(alignment: .leading, spacing: 14) {
            if !(HeaderView.self is EmptyView.Type) {
                header()
            }
            content()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .liquidGlass(
            cornerRadius: cornerRadius,
            strokeColor: strokeColor,
            isInteractive: isInteractive
        )
        .overlay {
            // Optional accent specular tint at top-leading
            if let accent = accentColor {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(
                        LinearGradient(
                            stops: [
                                .init(color: accent.opacity(0.50), location: 0.0),
                                .init(color: accent.opacity(0.10), location: 0.35),
                                .init(color: Color.clear, location: 0.70)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1.0
                    )
            }
        }

        Group {
            if let action = action {
                Button(action: {
                    HapticFeedback.playGlassTap()
                    action()
                }) {
                    cardBody
                }
                .buttonStyle(GlassInteractiveButtonStyle())
            } else if isInteractive {
                cardBody
                    .glassInteractivePress()
            } else {
                cardBody
            }
        }
    }
}

// MARK: - Convenience Initializers
extension LiquidGlassCard where HeaderView == EmptyView {
    /// Card without header, directly hosting child content.
    public init(
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        strokeColor: Color? = nil,
        accentColor: Color? = nil,
        isInteractive: Bool = false,
        action: (() -> Void)? = nil,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.cornerRadius = cornerRadius
        self.strokeColor = strokeColor
        self.accentColor = accentColor
        self.isInteractive = isInteractive
        self.action = action
        self.header = { EmptyView() }
        self.content = content
    }
}

extension LiquidGlassCard where HeaderView == LiquidGlassCardStandardHeader {
    /// Card with standard title, optional subtitle, SF Symbol icon, and optional trailing button.
    public init(
        title: String,
        subtitle: String? = nil,
        icon: String? = nil,
        iconColor: Color? = nil,
        actionTitle: String? = nil,
        onAction: (() -> Void)? = nil,
        cornerRadius: CGFloat = LiquidGlassTheme.Radii.card,
        strokeColor: Color? = nil,
        accentColor: Color? = nil,
        isInteractive: Bool = false,
        cardAction: (() -> Void)? = nil,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.cornerRadius = cornerRadius
        self.strokeColor = strokeColor
        self.accentColor = accentColor ?? iconColor
        self.isInteractive = isInteractive
        self.action = cardAction
        self.header = {
            LiquidGlassCardStandardHeader(
                title: title,
                subtitle: subtitle,
                icon: icon,
                iconColor: iconColor,
                actionTitle: actionTitle,
                onAction: onAction
            )
        }
        self.content = content
    }
}

// MARK: - Standard Bento Card Header
public struct LiquidGlassCardStandardHeader: View {
    public let title: String
    public let subtitle: String?
    public let icon: String?
    public let iconColor: Color?
    public let actionTitle: String?
    public let onAction: (() -> Void)?

    public init(
        title: String,
        subtitle: String? = nil,
        icon: String? = nil,
        iconColor: Color? = nil,
        actionTitle: String? = nil,
        onAction: (() -> Void)? = nil
    ) {
        self.title = title
        self.subtitle = subtitle
        self.icon = icon
        self.iconColor = iconColor
        self.actionTitle = actionTitle
        self.onAction = onAction
    }

    public var body: some View {
        HStack(alignment: .center, spacing: 12) {
            // Leading Icon Badge
            if let icon = icon {
                ZStack {
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(iconColor?.opacity(0.16) ?? LiquidGlassTheme.Colors.glassFillSubtle)
                        .frame(width: 36, height: 36)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .strokeBorder(
                                    iconColor?.opacity(0.35) ?? LiquidGlassTheme.Colors.specularHighlightSecondary,
                                    lineWidth: 0.8
                                )
                        )

                    Image(systemName: icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(iconColor ?? LiquidGlassTheme.Colors.textPrimary)
                }
            }

            // Title & Subtitle
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 16, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                if let subtitle = subtitle {
                    Text(subtitle)
                        .font(.system(size: 13, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
            }

            Spacer(minLength: 8)

            // Trailing Action Button
            if let actionTitle = actionTitle, let onAction = onAction {
                Button(action: {
                    HapticFeedback.light()
                    onAction()
                }) {
                    HStack(spacing: 4) {
                        Text(actionTitle)
                            .font(.system(size: 13, weight: .medium))
                        Image(systemName: "chevron.right")
                            .font(.system(size: 11, weight: .semibold))
                    }
                    .foregroundStyle(iconColor ?? LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Capsule())
                    .overlay(
                        Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                    )
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
            }
        }
    }
}

// MARK: - Standalone Liquid Glass Background Surface
public struct LiquidGlassBackgroundCard: View {
    public let cornerRadius: CGFloat

    public init(cornerRadius: CGFloat = LiquidGlassTheme.Radii.card) {
        self.cornerRadius = cornerRadius
    }

    public var body: some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        shape
            .fill(.ultraThinMaterial)
            .overlay(
                shape
                    .fill(LiquidGlassTheme.Colors.cardSurface)
            )
            .overlay(
                shape
                    .fill(LiquidGlassTheme.Gradients.glassShine)
            )
            .overlay(
                shape
                    .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
            )
            .shadow(color: LiquidGlassTheme.Colors.shadowColor, radius: 24, x: 0, y: 12)
            .shadow(color: LiquidGlassTheme.Colors.shadowColor.opacity(0.6), radius: 6, x: 0, y: 3)
    }
}
