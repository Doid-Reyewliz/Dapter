//
//  LiquidGlassTabBar.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Floating liquid glass dock navigation bar featuring ultra-thin frosted blur,
//  a matched-geometry glowing active tab indicator, spring physics, and tactile haptics.
//

import SwiftUI

// MARK: - Dapter Tab Items
public typealias DapterTab = AppTab

extension AppTab {
    public var title: String {
        titleEn
    }
}


// MARK: - Floating Liquid Glass Tab Bar
public struct LiquidGlassTabBar: View {
    @Binding public var selectedTab: DapterTab
    @Namespace private var tabNamespace
    
    public init(selectedTab: Binding<DapterTab>) {
        self._selectedTab = selectedTab
    }
    
    public var body: some View {
        HStack(spacing: 4) {
            ForEach(DapterTab.allCases) { tab in
                let isSelected = selectedTab == tab
                
                Button(action: {
                    if selectedTab != tab {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            selectedTab = tab
                        }
                    }
                }) {
                    VStack(spacing: 4) {
                        Image(systemName: tab.iconName)
                            .font(.system(size: isSelected ? 18 : 17, weight: isSelected ? .semibold : .medium))
                            .symbolRenderingMode(.hierarchical)
                        
                        Text(tab.title)
                            .font(.system(size: 10, weight: isSelected ? .semibold : .regular, design: .rounded))
                            .lineLimit(1)
                    }
                    .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 52) // Ensures touch target >= 44pt
                    .contentShape(Rectangle())
                    .background {
                        if isSelected {
                            // Sliding glowing liquid capsule indicator
                            Capsule()
                                .fill(
                                    LinearGradient(
                                        colors: [
                                            LiquidGlassTheme.Colors.indigo.opacity(0.85),
                                            LiquidGlassTheme.Colors.cyan.opacity(0.85)
                                        ],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .overlay(
                                    Capsule()
                                        .strokeBorder(
                                            LinearGradient(
                                                stops: [
                                                    .init(color: Color.white.opacity(0.60), location: 0.0),
                                                    .init(color: Color.white.opacity(0.15), location: 0.5),
                                                    .init(color: Color.white.opacity(0.30), location: 1.0)
                                                ],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            ),
                                            lineWidth: 1.0
                                        )
                                )
                                .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.40), radius: 10, x: 0, y: 3)
                                .matchedGeometryEffect(id: "activeTabIndicator", in: tabNamespace)
                        }
                    }
                }
                .buttonStyle(PlainButtonStyle())
                .accessibilityLabel(Text(tab.title))
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        // Outer floating dock pill container
        .background {
            Capsule()
                .fill(.ultraThinMaterial)
                .overlay(
                    Capsule()
                        .fill(LiquidGlassTheme.Colors.glassFillStandard)
                )
                .overlay(
                    Capsule()
                        .fill(LiquidGlassTheme.Gradients.glassShine)
                )
        }
        .overlay(
            Capsule()
                .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
        )
        .clipShape(Capsule())
        .shadow(color: Color.black.opacity(0.38), radius: 24, x: 0, y: 12)
        .shadow(color: Color.black.opacity(0.18), radius: 6, x: 0, y: 3)
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }
}

// MARK: - Liquid Glass Tab View Container
/// Hosts screen content with the floating LiquidGlassTabBar overlaid above the safe area.
public struct LiquidGlassTabView<Content: View>: View {
    @Binding public var selectedTab: DapterTab
    @ViewBuilder public let content: () -> Content
    
    public init(
        selectedTab: Binding<DapterTab>,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self._selectedTab = selectedTab
        self.content = content
    }
    
    public var body: some View {
        ZStack(alignment: .bottom) {
            content()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            
            LiquidGlassTabBar(selectedTab: $selectedTab)
        }
        .ignoresSafeArea(.keyboard, edges: .bottom)
    }
}
