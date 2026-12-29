//
//  LiquidMeshBackground.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Ambient living canvas with floating fluid orbs and aurora gradients.
//  Produces genuine optical refraction when frosted glass cards are placed above it.
//

import SwiftUI

public struct LiquidMeshBackground: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    
    // Animation states for organic drifting motion
    @State private var orb1Offset: CGSize = .init(width: -60, height: -120)
    @State private var orb2Offset: CGSize = .init(width: 80, height: -30)
    @State private var orb3Offset: CGSize = .init(width: -40, height: 160)
    @State private var orb4Offset: CGSize = .init(width: 70, height: 220)
    
    public init() {}
    
    private var isDark: Bool {
        colorScheme == .dark
    }
    
    public var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            
            ZStack {
                // 1. Deep Base Canvas Layer
                baseCanvas
                
                // 2. Fluid Ambient Colored Orbs (Refracted by frosted glass overlays)
                ZStack {
                    // Orb 1: Indigo branding core
                    Circle()
                        .fill(
                            RadialGradient(
                                colors: [
                                    LiquidGlassTheme.Colors.indigo.opacity(isDark ? 0.45 : 0.18),
                                    LiquidGlassTheme.Colors.indigo.opacity(0.0)
                                ],
                                center: .center,
                                startRadius: 20,
                                endRadius: size.width * 0.55
                            )
                        )
                        .frame(width: size.width * 0.85, height: size.width * 0.85)
                        .position(x: size.width * 0.25, y: size.height * 0.25)
                        .offset(orb1Offset)
                    
                    // Orb 2: Vibrant Cyan growth pulse
                    Circle()
                        .fill(
                            RadialGradient(
                                colors: [
                                    LiquidGlassTheme.Colors.cyan.opacity(isDark ? 0.38 : 0.16),
                                    LiquidGlassTheme.Colors.cyan.opacity(0.0)
                                ],
                                center: .center,
                                startRadius: 15,
                                endRadius: size.width * 0.50
                            )
                        )
                        .frame(width: size.width * 0.75, height: size.width * 0.75)
                        .position(x: size.width * 0.80, y: size.height * 0.40)
                        .offset(orb2Offset)
                    
                    // Orb 3: Deep Violet / Purple category aurora
                    Circle()
                        .fill(
                            RadialGradient(
                                colors: [
                                    LiquidGlassTheme.Colors.purple.opacity(isDark ? 0.36 : 0.14),
                                    LiquidGlassTheme.Colors.purple.opacity(0.0)
                                ],
                                center: .center,
                                startRadius: 20,
                                endRadius: size.width * 0.60
                            )
                        )
                        .frame(width: size.width * 0.85, height: size.width * 0.85)
                        .position(x: size.width * 0.20, y: size.height * 0.70)
                        .offset(orb3Offset)
                    
                    // Orb 4: Subtle Emerald wealth beacon
                    Circle()
                        .fill(
                            RadialGradient(
                                colors: [
                                    LiquidGlassTheme.Colors.emerald.opacity(isDark ? 0.30 : 0.12),
                                    LiquidGlassTheme.Colors.emerald.opacity(0.0)
                                ],
                                center: .center,
                                startRadius: 20,
                                endRadius: size.width * 0.45
                            )
                        )
                        .frame(width: size.width * 0.65, height: size.width * 0.65)
                        .position(x: size.width * 0.70, y: size.height * 0.85)
                        .offset(orb4Offset)
                }
                .blur(radius: 75) // Optical diffusion creates velvety liquid mesh
                
                // 3. Subtle Vignette & Sheen to maintain legibility at screen boundaries
                LinearGradient(
                    colors: [
                        Color.clear,
                        (isDark ? Color.black.opacity(0.25) : Color.white.opacity(0.15))
                    ],
                    startPoint: .center,
                    endPoint: .bottom
                )
            }
            .frame(width: size.width, height: size.height)
        }
        .ignoresSafeArea()
        .onAppear {
            guard !reduceMotion else { return }
            startFluidDrift()
        }
    }
    
    // MARK: - Canvas Background
    private var baseCanvas: some View {
        Group {
            if isDark {
                LinearGradient(
                    colors: [
                        LiquidGlassTheme.Colors.midnightBase,
                        LiquidGlassTheme.Colors.midnightElevated,
                        Color(hex: "#05070C")
                    ],
                    startPoint: .top,
                    endPoint: .bottom
                )
            } else {
                LinearGradient(
                    colors: [
                        LiquidGlassTheme.Colors.lightCanvas,
                        LiquidGlassTheme.Colors.lightSurface,
                        Color(hex: "#E2E8F0")
                    ],
                    startPoint: .top,
                    endPoint: .bottom
                )
            }
        }
    }
    
    // MARK: - Ambient Motion Animation
    private func startFluidDrift() {
        withAnimation(.easeInOut(duration: 9.5).repeatForever(autoreverses: true)) {
            orb1Offset = CGSize(width: 50, height: 60)
        }
        withAnimation(.easeInOut(duration: 11.0).repeatForever(autoreverses: true)) {
            orb2Offset = CGSize(width: -60, height: 70)
        }
        withAnimation(.easeInOut(duration: 12.5).repeatForever(autoreverses: true)) {
            orb3Offset = CGSize(width: 60, height: -50)
        }
        withAnimation(.easeInOut(duration: 10.2).repeatForever(autoreverses: true)) {
            orb4Offset = CGSize(width: -50, height: -60)
        }
    }
}
