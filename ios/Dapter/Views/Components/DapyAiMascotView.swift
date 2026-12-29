//
//  DapyAiMascotView.swift
//  Dapter (iOS & WidgetKit Shared)
//
//  Procedural 2.5D vector SwiftUI Canvas mascot renderer for Dapy, Octo, and Capy
//  across all 5 AiMascotMood states. Imports ONLY SwiftUI (+ DapyMascotTypes.swift)
//  so it compiles cleanly inside both Dapter and DapterWidgetExtension.
//

import SwiftUI

public struct DapyAiMascotView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public let persona: AiMascotPersona
    public let mood: AiMascotMood
    public let size: CGFloat
    public let isAnimated: Bool
    public let showShadow: Bool
    public let onTap: (() -> Void)?

    @State private var tapBoost: Bool = false

    public init(
        persona: AiMascotPersona = .dapy,
        mood: AiMascotMood = .calm,
        size: CGFloat = 88,
        isAnimated: Bool = true,
        showShadow: Bool = true,
        onTap: (() -> Void)? = nil
    ) {
        self.persona = persona
        self.mood = mood
        self.size = size
        self.isAnimated = isAnimated
        self.showShadow = showShadow
        self.onTap = onTap
    }

    private var shouldRunTimeline: Bool {
        isAnimated && !reduceMotion && size > 0
    }

    public var body: some View {
        Group {
            if shouldRunTimeline {
                TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: false)) { timeline in
                    mascotCanvas(time: timeline.date.timeIntervalSinceReferenceDate)
                }
            } else {
                mascotCanvas(time: 0.0)
            }
        }
        .frame(width: size, height: size)
        .scaleEffect(tapBoost ? 1.08 : 1.0)
        .animation(.spring(response: 0.30, dampingFraction: 0.55), value: tapBoost)
        .contentShape(Circle())
        .onTapGesture {
            guard let onTap else { return }
            tapBoost = true
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
                tapBoost = false
            }
            onTap()
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(persona.rawValue.capitalized))
    }

    private func mascotCanvas(time: TimeInterval) -> some View {
        Canvas { context, canvasSize in
            let w = canvasSize.width
            let h = canvasSize.height
            let minDim = min(w, h)
            guard minDim > 2 else { return }

            let isCompact = minDim <= 44
            let speedFactor: Double = {
                switch mood {
                case .thinking: return 2.85
                case .alert, .celebrating: return 3.3
                case .happy, .calm: return 2.25
                }
            }()

            let floatPhase = shouldRunTimeline ? CGFloat(time * speedFactor) : 0.0
            let gazePhase = shouldRunTimeline ? CGFloat(time * 1.75) : 0.0
            let propPhase = shouldRunTimeline ? CGFloat(time * 2.55) : 0.0
            let activityPulse = shouldRunTimeline ? CGFloat(0.5 + 0.5 * sin(time * 5.2)) : 0.35

            // Natural periodic blink every ~3.8s
            let blinkOpenness: CGFloat = {
                guard shouldRunTimeline else { return 1.0 }
                let cycle = time.truncatingRemainder(dividingBy: 3.8)
                if cycle >= 3.38 && cycle <= 3.64 {
                    let mid = 3.51
                    let dist = abs(cycle - mid) / 0.13
                    return CGFloat(max(0.08, min(1.0, dist)))
                }
                return 1.0
            }()

            if !isCompact && mood == .celebrating {
                drawCelebrationSparkles(
                    context: &context,
                    size: canvasSize,
                    persona: persona,
                    phase: floatPhase,
                    pulse: activityPulse
                )
            }

            switch persona {
            case .dapy:
                drawDapyMascot(
                    context: &context,
                    size: canvasSize,
                    mood: mood,
                    floatPhase: floatPhase,
                    gazePhase: gazePhase,
                    propPhase: propPhase,
                    blinkOpenness: blinkOpenness,
                    activityPulse: activityPulse,
                    showShadow: showShadow && !isCompact,
                    isCompact: isCompact
                )
            case .octo:
                drawOctoMascot(
                    context: &context,
                    size: canvasSize,
                    mood: mood,
                    floatPhase: floatPhase,
                    gazePhase: gazePhase,
                    blinkOpenness: blinkOpenness,
                    activityPulse: activityPulse,
                    showShadow: showShadow && !isCompact,
                    isCompact: isCompact
                )
            case .capy:
                drawCapyMascot(
                    context: &context,
                    size: canvasSize,
                    mood: mood,
                    floatPhase: floatPhase,
                    gazePhase: gazePhase,
                    blinkOpenness: blinkOpenness,
                    activityPulse: activityPulse,
                    showShadow: showShadow && !isCompact,
                    isCompact: isCompact
                )
            }
        }
    }
}

// MARK: - Palette Constants (Exact Android DapyAiMascot.kt Parity)
private enum MascotPalette {
    // Dapy
    static let dapyEyeDark = Color(red: 0x0B / 255.0, green: 0x14 / 255.0, blue: 0x26 / 255.0)
    static let dapyEyeTop = Color(red: 0x17 / 255.0, green: 0x25 / 255.0, blue: 0x54 / 255.0)
    static let dapyCatchCyan = Color(red: 0x67 / 255.0, green: 0xE8 / 255.0, blue: 0xF9 / 255.0)
    static let dapyCoverTop = Color(red: 0xA6 / 255.0, green: 0xB3 / 255.0, blue: 0xFA / 255.0)
    static let dapyCoverMid = Color(red: 0x60 / 255.0, green: 0xA5 / 255.0, blue: 0xFA / 255.0)
    static let dapyCoverDeep = Color(red: 0x47 / 255.0, green: 0x79 / 255.0, blue: 0xE9 / 255.0)
    static let dapyAuroraBlue = Color(red: 0x25 / 255.0, green: 0x63 / 255.0, blue: 0xEB / 255.0)
    static let dapyAuroraViolet = Color(red: 0xB0 / 255.0, green: 0x98 / 255.0, blue: 0xF8 / 255.0)
    static let dapySpiral = Color(red: 0xC0 / 255.0, green: 0xC9 / 255.0, blue: 0xDF / 255.0)
    static let dapyShadow = Color(red: 0x1E / 255.0, green: 0x3A / 255.0, blue: 0x8A / 255.0)
    static let dapyTongue = Color(red: 0xF6 / 255.0, green: 0x61 / 255.0, blue: 0x61 / 255.0)
    static let dapyFrameDark = Color(red: 0x31 / 255.0, green: 0x31 / 255.0, blue: 0x31 / 255.0)
    static let dapyPieLight = Color(red: 0x9E / 255.0, green: 0xA4 / 255.0, blue: 0xF9 / 255.0)
    static let dapyPieMid = Color(red: 0x79 / 255.0, green: 0x96 / 255.0, blue: 0xE4 / 255.0)
    static let dapyPieDark = Color(red: 0x50 / 255.0, green: 0x70 / 255.0, blue: 0xC2 / 255.0)

    // Octo
    static let octoTop = Color(red: 0xFC / 255.0, green: 0xA5 / 255.0, blue: 0xA5 / 255.0)
    static let octoMid = Color(red: 0xEF / 255.0, green: 0x44 / 255.0, blue: 0x44 / 255.0)
    static let octoDeep = Color(red: 0x99 / 255.0, green: 0x1B / 255.0, blue: 0x1B / 255.0)
    static let octoTentacle = Color(red: 0x7F / 255.0, green: 0x1D / 255.0, blue: 0x1D / 255.0)
    static let octoCoralGlow = Color(red: 0xFD / 255.0, green: 0xA4 / 255.0, blue: 0xAF / 255.0)
    static let octoEyeDark = Color(red: 0x23 / 255.0, green: 0x08 / 255.0, blue: 0x0D / 255.0)

    // Capy
    static let capyLight = Color(red: 0xE8 / 255.0, green: 0xC4 / 255.0, blue: 0xA0 / 255.0)
    static let capyMid = Color(red: 0xC4 / 255.0, green: 0x8E / 255.0, blue: 0x62 / 255.0)
    static let capyDeep = Color(red: 0x8D / 255.0, green: 0x5B / 255.0, blue: 0x38 / 255.0)
    static let capySnout = Color(red: 0x9E / 255.0, green: 0x6B / 255.0, blue: 0x46 / 255.0)
    static let capyInk = Color(red: 0x3B / 255.0, green: 0x22 / 255.0, blue: 0x14 / 255.0)
    static let capyBlush = Color(red: 0xFD / 255.0, green: 0xA4 / 255.0, blue: 0xAF / 255.0)
    static let tangGold = Color(red: 0xFD / 255.0, green: 0xE6 / 255.0, blue: 0x8A / 255.0)
    static let tangMid = Color(red: 0xFD / 255.0, green: 0xBA / 255.0, blue: 0x74 / 255.0)
    static let tangDeep = Color(red: 0xEA / 255.0, green: 0x58 / 255.0, blue: 0x0C / 255.0)
    static let leafGreen = Color(red: 0x4A / 255.0, green: 0xDE / 255.0, blue: 0x80 / 255.0)
}

// MARK: - 1. Dapy (2.5D Smart Spiral Notebook)
private func drawDapyMascot(
    context: inout GraphicsContext,
    size: CGSize,
    mood: AiMascotMood,
    floatPhase: CGFloat,
    gazePhase: CGFloat,
    propPhase: CGFloat,
    blinkOpenness: CGFloat,
    activityPulse: CGFloat,
    showShadow: Bool,
    isCompact: Bool
) {
    let minDim = min(size.width, size.height)
    let cx = size.width * 0.5
    let cy = size.height * (showShadow ? 0.46 : 0.50)

    let floatAmp = minDim * (isCompact ? 0.025 : 0.036)
    let floatY = sin(floatPhase) * floatAmp
    let tiltAngle = Angle.degrees(Double(cos(floatPhase)) * 2.2 - 5.5)

    let bodyW = minDim * (showShadow ? 0.64 : 0.72)
    let bodyH = bodyW * 0.76
    let cornerR = bodyW * 0.22

    if showShadow {
        drawGroundShadow(
            context: &context,
            center: CGPoint(x: cx, y: size.height * 0.89),
            width: bodyW * 0.86,
            height: minDim * 0.09,
            liftOffset: floatY,
            color: MascotPalette.dapyShadow
        )
    }

    // Soft aurora back glow
    let backRect = CGRect(
        x: cx - bodyW * 0.48 + bodyW * 0.06,
        y: cy - bodyH * 0.48 + floatY + bodyH * 0.04,
        width: bodyW * 0.94,
        height: bodyH * 0.92
    )
    let backPath = Path(roundedRect: backRect, cornerRadius: cornerR)
    context.drawLayer { layerCtx in
        layerCtx.translateBy(x: cx, y: cy + floatY)
        layerCtx.rotate(by: tiltAngle)
        layerCtx.translateBy(x: -cx, y: -(cy + floatY))

        // Aurora back cover
        layerCtx.fill(
            backPath,
            with: .linearGradient(
                Gradient(colors: [
                    MascotPalette.dapyAuroraBlue.opacity(0.62),
                    MascotPalette.dapyAuroraViolet.opacity(0.65),
                    MascotPalette.dapyCatchCyan.opacity(0.50)
                ]),
                startPoint: CGPoint(x: backRect.minX, y: backRect.midY),
                endPoint: CGPoint(x: backRect.maxX, y: backRect.midY)
            )
        )

        // Main notebook body
        let frontRect = CGRect(
            x: cx - bodyW * 0.5,
            y: cy - bodyH * 0.5 + floatY,
            width: bodyW,
            height: bodyH
        )
        let frontPath = Path(roundedRect: frontRect, cornerRadius: cornerR)
        layerCtx.fill(
            frontPath,
            with: .linearGradient(
                Gradient(colors: [
                    MascotPalette.dapyCoverTop,
                    MascotPalette.dapyCoverMid,
                    MascotPalette.dapyCoverDeep
                ]),
                startPoint: CGPoint(x: frontRect.minX, y: frontRect.minY),
                endPoint: CGPoint(x: frontRect.maxX, y: frontRect.maxY)
            )
        )

        // Gloss highlight rim
        layerCtx.stroke(
            frontPath,
            with: .color(Color.white.opacity(0.38)),
            lineWidth: max(1.0, minDim * 0.015)
        )

        // 5 spiral binding rings along top edge
        let ringCount = 5
        let ringSpan = bodyW * 0.68
        let ringStartX = cx - ringSpan * 0.5
        let ringR = max(2.2, bodyW * 0.052)
        for idx in 0..<ringCount {
            let rx = ringStartX + (ringSpan * CGFloat(idx) / CGFloat(ringCount - 1))
            let ry = frontRect.minY - ringR * 0.15
            var ringPath = Path()
            ringPath.addArc(
                center: CGPoint(x: rx, y: ry),
                radius: ringR,
                startAngle: .degrees(160),
                endAngle: .degrees(20),
                clockwise: false
            )
            layerCtx.stroke(
                ringPath,
                with: .color(MascotPalette.dapySpiral.opacity(0.85)),
                style: StrokeStyle(lineWidth: max(1.8, bodyW * 0.042), lineCap: .round)
            )
        }

        // Cyan cheeks
        let cheekR = bodyW * 0.13
        let cheekY = frontRect.midY + bodyH * 0.11
        let leftCheek = CGPoint(x: frontRect.minX + bodyW * 0.22, y: cheekY)
        let rightCheek = CGPoint(x: frontRect.maxX - bodyW * 0.22, y: cheekY)
        for cheek in [leftCheek, rightCheek] {
            let cRect = CGRect(x: cheek.x - cheekR, y: cheek.y - cheekR, width: cheekR * 2, height: cheekR * 2)
            layerCtx.fill(
                Path(ellipseIn: cRect),
                with: .radialGradient(
                    Gradient(colors: [
                        MascotPalette.dapyCatchCyan.opacity(mood == .happy || mood == .celebrating ? 0.55 : 0.36),
                        MascotPalette.dapyCatchCyan.opacity(0.0)
                    ]),
                    center: cheek,
                    startRadius: 0,
                    endRadius: cheekR
                )
            )
        }

        // Face features
        let gazeX = sin(gazePhase) * bodyW * 0.025
        let gazeY = cos(gazePhase * 2.0) * bodyH * 0.015
        let eyeY = frontRect.minY + bodyH * 0.44 + gazeY
        let eyeSpacing = bodyW * 0.21
        let leftEyeCenter = CGPoint(x: cx - eyeSpacing + gazeX, y: eyeY)
        let rightEyeCenter = CGPoint(x: cx + eyeSpacing + gazeX, y: eyeY)

        if mood == .happy || mood == .celebrating {
            let arcW = bodyW * 0.14
            let arcH = bodyH * 0.09
            let strokeW = max(1.8, bodyW * 0.046)
            for eye in [leftEyeCenter, rightEyeCenter] {
                var arc = Path()
                arc.move(to: CGPoint(x: eye.x - arcW * 0.5, y: eye.y + arcH * 0.25))
                arc.addQuadCurve(
                    to: CGPoint(x: eye.x + arcW * 0.5, y: eye.y + arcH * 0.25),
                    control: CGPoint(x: eye.x, y: eye.y - arcH * 0.7)
                )
                layerCtx.stroke(
                    arc,
                    with: .color(MascotPalette.dapyEyeDark),
                    style: StrokeStyle(lineWidth: strokeW, lineCap: .round)
                )
            }
        } else {
            let eyeW = bodyW * 0.115
            let eyeH = max(eyeW * 0.26, bodyH * 0.195 * blinkOpenness)
            for eye in [leftEyeCenter, rightEyeCenter] {
                let eRect = CGRect(x: eye.x - eyeW * 0.5, y: eye.y - eyeH * 0.5, width: eyeW, height: eyeH)
                layerCtx.fill(
                    Path(ellipseIn: eRect),
                    with: .linearGradient(
                        Gradient(colors: [MascotPalette.dapyEyeTop, MascotPalette.dapyEyeDark]),
                        startPoint: CGPoint(x: eRect.midX, y: eRect.minY),
                        endPoint: CGPoint(x: eRect.midX, y: eRect.maxY)
                    )
                )
                if blinkOpenness > 0.42 {
                    let wR = eyeW * 0.25
                    let wPt = CGPoint(x: eye.x - eyeW * 0.16, y: eye.y - eyeH * 0.22)
                    layerCtx.fill(
                        Path(ellipseIn: CGRect(x: wPt.x - wR, y: wPt.y - wR, width: wR * 2, height: wR * 2)),
                        with: .color(Color.white.opacity(0.95))
                    )
                    if !isCompact {
                        let cR = eyeW * 0.12
                        let cPt = CGPoint(x: eye.x + eyeW * 0.18, y: eye.y + eyeH * 0.20)
                        layerCtx.fill(
                            Path(ellipseIn: CGRect(x: cPt.x - cR, y: cPt.y - cR, width: cR * 2, height: cR * 2)),
                            with: .color(MascotPalette.dapyCatchCyan.opacity(0.75))
                        )
                    }
                }
            }

            // Glasses rim on THINKING mood
            if mood == .thinking {
                let lensR = bodyW * 0.135
                let rimStroke = max(1.4, bodyW * 0.028)
                for eye in [leftEyeCenter, rightEyeCenter] {
                    let lRect = CGRect(x: eye.x - lensR, y: eye.y - lensR, width: lensR * 2, height: lensR * 2)
                    layerCtx.fill(Path(ellipseIn: lRect), with: .color(Color.white.opacity(0.18)))
                    layerCtx.stroke(Path(ellipseIn: lRect), with: .color(MascotPalette.dapyFrameDark), lineWidth: rimStroke)
                }
                var bridge = Path()
                bridge.move(to: CGPoint(x: leftEyeCenter.x + lensR, y: eyeY))
                bridge.addLine(to: CGPoint(x: rightEyeCenter.x - lensR, y: eyeY))
                layerCtx.stroke(bridge, with: .color(MascotPalette.dapyFrameDark), lineWidth: rimStroke)
            }
        }

        // Mouth
        let mouthY = frontRect.minY + bodyH * 0.64 + gazeY * 0.35
        let mouthX = cx + gazeX * 0.45
        switch mood {
        case .alert:
            // Expressive open speaking/alert mouth with coral-pink tongue
            let mW = bodyW * 0.15
            let mH = bodyH * (0.11 + activityPulse * 0.04)
            let mRect = CGRect(x: mouthX - mW * 0.5, y: mouthY - mH * 0.35, width: mW, height: mH)
            layerCtx.fill(Path(roundedRect: mRect, cornerRadius: mH * 0.45), with: .color(MascotPalette.dapyEyeDark))
            let tRect = CGRect(x: mouthX - mW * 0.34, y: mRect.midY, width: mW * 0.68, height: mH * 0.46)
            layerCtx.fill(Path(ellipseIn: tRect), with: .color(MascotPalette.dapyTongue))
        case .thinking:
            let dotR = max(1.8, bodyW * 0.032)
            layerCtx.fill(
                Path(ellipseIn: CGRect(x: mouthX - dotR + bodyW * 0.02, y: mouthY - dotR, width: dotR * 2, height: dotR * 2)),
                with: .color(MascotPalette.dapyEyeDark)
            )
        default:
            let smileW = bodyW * (mood == .celebrating || mood == .happy ? 0.18 : 0.14)
            let smileDepth = bodyH * (mood == .celebrating || mood == .happy ? 0.10 : 0.07)
            var smile = Path()
            smile.move(to: CGPoint(x: mouthX - smileW * 0.5, y: mouthY))
            smile.addQuadCurve(
                to: CGPoint(x: mouthX + smileW * 0.5, y: mouthY),
                control: CGPoint(x: mouthX, y: mouthY + smileDepth)
            )
            layerCtx.stroke(
                smile,
                with: .color(MascotPalette.dapyEyeDark),
                style: StrokeStyle(lineWidth: max(1.6, bodyW * 0.04), lineCap: .round)
            )
        }

        // Scanning Loupe badge on THINKING when non-compact
        if mood == .thinking && !isCompact {
            let loupeDx = sin(propPhase) * bodyW * 0.08
            let loupeDy = cos(propPhase * 1.4) * bodyH * 0.04
            let loupeCenter = CGPoint(x: frontRect.maxX - bodyW * 0.18 + loupeDx, y: frontRect.maxY - bodyH * 0.22 + loupeDy)
            let lr = bodyW * 0.10
            layerCtx.fill(
                Path(ellipseIn: CGRect(x: loupeCenter.x - lr, y: loupeCenter.y - lr, width: lr * 2, height: lr * 2)),
                with: .color(MascotPalette.dapyPieLight.opacity(0.45))
            )
            layerCtx.stroke(
                Path(ellipseIn: CGRect(x: loupeCenter.x - lr, y: loupeCenter.y - lr, width: lr * 2, height: lr * 2)),
                with: .color(MascotPalette.dapyFrameDark),
                lineWidth: max(1.5, bodyW * 0.025)
            )
            var handle = Path()
            handle.move(to: CGPoint(x: loupeCenter.x + lr * 0.72, y: loupeCenter.y + lr * 0.72))
            handle.addLine(to: CGPoint(x: loupeCenter.x + lr * 1.45, y: loupeCenter.y + lr * 1.45))
            layerCtx.stroke(
                handle,
                with: .color(MascotPalette.dapyFrameDark),
                style: StrokeStyle(lineWidth: max(2.2, bodyW * 0.038), lineCap: .round)
            )
        }
    }
}

// MARK: - 2. Octo (Glossy 3D Baby Octopus)
private func drawOctoMascot(
    context: inout GraphicsContext,
    size: CGSize,
    mood: AiMascotMood,
    floatPhase: CGFloat,
    gazePhase: CGFloat,
    blinkOpenness: CGFloat,
    activityPulse: CGFloat,
    showShadow: Bool,
    isCompact: Bool
) {
    let minDim = min(size.width, size.height)
    let cx = size.width * 0.5
    let cy = size.height * (showShadow ? 0.44 : 0.47)

    let floatY = sin(floatPhase) * minDim * (isCompact ? 0.024 : 0.036)
    let headW = minDim * (showShadow ? 0.64 : 0.72)
    let headH = headW * 0.90

    if showShadow {
        drawGroundShadow(
            context: &context,
            center: CGPoint(x: cx, y: size.height * 0.90),
            width: headW * 0.86,
            height: minDim * 0.09,
            liftOffset: floatY,
            color: MascotPalette.octoTentacle
        )
    }

    let headRect = CGRect(x: cx - headW * 0.5, y: cy - headH * 0.5 + floatY, width: headW, height: headH)

    // 4 curled tentacles behind dome
    let tentConfigs: [(CGFloat, Double, CGFloat)] = [
        (-0.36, -24, 0.0),
        (-0.13, -8, 1.4),
        (0.13, 8, 2.8),
        (0.36, 24, 4.2)
    ]
    let tentW = headW * 0.23
    let tentH = headH * 0.36
    let tentBaseY = headRect.minY + headH * 0.78

    for (xFrac, baseDeg, phaseOff) in tentConfigs {
        let tx = cx + headW * xFrac
        let wiggle = Double(sin(floatPhase * 1.4 + phaseOff)) * (mood == .thinking ? 10.0 : 5.5)
        context.drawLayer { tCtx in
            let pivot = CGPoint(x: tx, y: tentBaseY)
            tCtx.translateBy(x: pivot.x, y: pivot.y)
            tCtx.rotate(by: .degrees(baseDeg + wiggle))
            tCtx.translateBy(x: -pivot.x, y: -pivot.y)

            let tRect = CGRect(x: tx - tentW * 0.5, y: tentBaseY - tentH * 0.12, width: tentW, height: tentH)
            tCtx.fill(
                Path(roundedRect: tRect, cornerRadius: tentW * 0.5),
                with: .linearGradient(
                    Gradient(colors: [MascotPalette.octoMid, MascotPalette.octoTentacle]),
                    startPoint: CGPoint(x: tRect.midX, y: tRect.minY),
                    endPoint: CGPoint(x: tRect.midX, y: tRect.maxY)
                )
            )
            let suckerR = tentW * 0.21
            let suckerCenter = CGPoint(x: tx, y: tentBaseY + tentH * 0.58)
            tCtx.fill(
                Path(ellipseIn: CGRect(x: suckerCenter.x - suckerR, y: suckerCenter.y - suckerR, width: suckerR * 2, height: suckerR * 2)),
                with: .color(MascotPalette.octoCoralGlow.opacity(0.85))
            )
        }
    }

    // Dome head
    let headPath = Path(ellipseIn: headRect)
    context.fill(
        headPath,
        with: .linearGradient(
            Gradient(colors: [MascotPalette.octoTop, MascotPalette.octoMid, MascotPalette.octoDeep]),
            startPoint: CGPoint(x: headRect.minX + headW * 0.15, y: headRect.minY),
            endPoint: CGPoint(x: headRect.maxX - headW * 0.10, y: headRect.maxY)
        )
    )

    // Specular highlight arc
    var spec = Path()
    spec.move(to: CGPoint(x: headRect.minX + headW * 0.18, y: headRect.minY + headH * 0.32))
    spec.addQuadCurve(
        to: CGPoint(x: headRect.minX + headW * 0.46, y: headRect.minY + headH * 0.11),
        control: CGPoint(x: headRect.minX + headW * 0.24, y: headRect.minY + headH * 0.12)
    )
    context.stroke(
        spec,
        with: .color(Color.white.opacity(0.48)),
        style: StrokeStyle(lineWidth: max(1.4, headW * 0.048), lineCap: .round)
    )

    let gazeX = sin(gazePhase) * headW * 0.025
    let gazeY = cos(gazePhase * 2.0) * headH * 0.015
    drawExpressiveRoundedFace(
        context: &context,
        faceCenter: CGPoint(x: cx + gazeX, y: headRect.minY + headH * 0.54 + gazeY),
        bodyW: headW,
        bodyH: headH,
        mood: mood,
        blinkOpenness: blinkOpenness,
        activityPulse: activityPulse,
        eyeFill: MascotPalette.octoEyeDark,
        cheekGlow: MascotPalette.octoCoralGlow,
        isCompact: isCompact
    )
}

// MARK: - 3. Capy (Cozy 3D Zen Capybara with Tangerine)
private func drawCapyMascot(
    context: inout GraphicsContext,
    size: CGSize,
    mood: AiMascotMood,
    floatPhase: CGFloat,
    gazePhase: CGFloat,
    blinkOpenness: CGFloat,
    activityPulse: CGFloat,
    showShadow: Bool,
    isCompact: Bool
) {
    let minDim = min(size.width, size.height)
    let cx = size.width * 0.5
    let cy = size.height * (showShadow ? 0.53 : 0.55)

    let floatY = sin(floatPhase) * minDim * (isCompact ? 0.022 : 0.032)
    let bodyW = minDim * (showShadow ? 0.66 : 0.74)
    let bodyH = bodyW * 0.86
    let cornerR = bodyW * 0.40

    if showShadow {
        drawGroundShadow(
            context: &context,
            center: CGPoint(x: cx, y: size.height * 0.90),
            width: bodyW * 0.88,
            height: minDim * 0.09,
            liftOffset: floatY,
            color: MascotPalette.capyInk
        )
    }

    let bodyRect = CGRect(x: cx - bodyW * 0.5, y: cy - bodyH * 0.5 + floatY, width: bodyW, height: bodyH)

    // Ears
    let earW = bodyW * 0.18
    let earH = bodyH * 0.24
    for (sign, earX) in [(-1.0, bodyRect.minX + bodyW * 0.16), (1.0, bodyRect.minX + bodyW * 0.84)] {
        let earCenter = CGPoint(x: earX, y: bodyRect.minY + bodyH * 0.10)
        context.drawLayer { eCtx in
            eCtx.translateBy(x: earCenter.x, y: earCenter.y)
            eCtx.rotate(by: .degrees(sign * 18.0))
            eCtx.translateBy(x: -earCenter.x, y: -earCenter.y)
            let eRect = CGRect(x: earCenter.x - earW * 0.5, y: earCenter.y - earH * 0.5, width: earW, height: earH)
            eCtx.fill(
                Path(ellipseIn: eRect),
                with: .linearGradient(
                    Gradient(colors: [MascotPalette.capyMid, MascotPalette.capyDeep]),
                    startPoint: CGPoint(x: eRect.midX, y: eRect.minY),
                    endPoint: CGPoint(x: eRect.midX, y: eRect.maxY)
                )
            )
        }
    }

    // Body
    let bodyPath = Path(roundedRect: bodyRect, cornerRadius: cornerR)
    context.fill(
        bodyPath,
        with: .linearGradient(
            Gradient(colors: [MascotPalette.capyLight, MascotPalette.capyMid, MascotPalette.capyDeep]),
            startPoint: CGPoint(x: bodyRect.minX + bodyW * 0.15, y: bodyRect.minY),
            endPoint: CGPoint(x: bodyRect.maxX - bodyW * 0.12, y: bodyRect.maxY)
        )
    )

    // Cheeks
    let cheekR = bodyW * 0.145
    let cheekY = bodyRect.minY + bodyH * 0.55
    for chX in [cx - bodyW * 0.30, cx + bodyW * 0.30] {
        let center = CGPoint(x: chX, y: cheekY)
        context.fill(
            Path(ellipseIn: CGRect(x: center.x - cheekR, y: center.y - cheekR, width: cheekR * 2, height: cheekR * 2)),
            with: .radialGradient(
                Gradient(colors: [MascotPalette.capyBlush.opacity(0.50), .clear]),
                center: center,
                startRadius: 0,
                endRadius: cheekR
            )
        )
    }

    // Snout
    let snoutW = bodyW * 0.42
    let snoutH = bodyH * 0.34
    let snoutRect = CGRect(x: cx - snoutW * 0.5, y: bodyRect.minY + bodyH * 0.40, width: snoutW, height: snoutH)
    context.fill(
        Path(ellipseIn: snoutRect),
        with: .linearGradient(
            Gradient(colors: [MascotPalette.capySnout.opacity(0.88), MascotPalette.capyDeep.opacity(0.94)]),
            startPoint: CGPoint(x: snoutRect.midX, y: snoutRect.minY),
            endPoint: CGPoint(x: snoutRect.midX, y: snoutRect.maxY)
        )
    )

    // Nose
    let noseW = bodyW * 0.11
    let noseH = bodyH * 0.08
    let noseRect = CGRect(x: cx - noseW * 0.5, y: snoutRect.minY + snoutH * 0.18, width: noseW, height: noseH)
    context.fill(Path(ellipseIn: noseRect), with: .color(MascotPalette.capyInk))

    // Mouth
    let mouthTop = noseRect.maxY - noseH * 0.15
    let mouthStroke = max(1.3, bodyW * 0.026)
    if mood == .alert {
        let mW = bodyW * 0.11
        let mH = bodyH * (0.065 + activityPulse * 0.035)
        context.fill(
            Path(ellipseIn: CGRect(x: cx - mW * 0.5, y: mouthTop + bodyH * 0.02, width: mW, height: mH)),
            with: .color(MascotPalette.capyInk)
        )
    } else {
        let stemBottom = mouthTop + bodyH * 0.065
        let spread = bodyW * 0.075
        var mPath = Path()
        mPath.move(to: CGPoint(x: cx, y: mouthTop))
        mPath.addLine(to: CGPoint(x: cx, y: stemBottom))
        mPath.move(to: CGPoint(x: cx, y: stemBottom))
        mPath.addQuadCurve(
            to: CGPoint(x: cx - spread, y: stemBottom + bodyH * 0.01),
            control: CGPoint(x: cx - spread * 0.5, y: stemBottom + bodyH * 0.045)
        )
        mPath.move(to: CGPoint(x: cx, y: stemBottom))
        mPath.addQuadCurve(
            to: CGPoint(x: cx + spread, y: stemBottom + bodyH * 0.01),
            control: CGPoint(x: cx + spread * 0.5, y: stemBottom + bodyH * 0.045)
        )
        context.stroke(
            mPath,
            with: .color(MascotPalette.capyInk),
            style: StrokeStyle(lineWidth: mouthStroke, lineCap: .round, lineJoin: .round)
        )
    }

    // Eyes (open for thinking/alert, chill zen arcs for happy/calm/celebrating)
    let eyeY = bodyRect.minY + bodyH * 0.35 + sin(gazePhase * 2.0) * bodyH * 0.008
    let eyeSpacing = bodyW * 0.24
    let eyeGazeX = sin(gazePhase) * bodyW * 0.022
    if mood == .thinking || mood == .alert {
        let eyeR = bodyW * 0.052
        let curH = max(eyeR * 0.4, eyeR * 2.0 * blinkOpenness)
        for ex in [cx - eyeSpacing + eyeGazeX, cx + eyeSpacing + eyeGazeX] {
            let eRect = CGRect(x: ex - eyeR, y: eyeY - curH * 0.5, width: eyeR * 2, height: curH)
            context.fill(Path(ellipseIn: eRect), with: .color(MascotPalette.capyInk))
            if blinkOpenness > 0.45 {
                let cR = eyeR * 0.36
                context.fill(
                    Path(ellipseIn: CGRect(x: ex - eyeR * 0.28 - cR, y: eyeY - curH * 0.18 - cR, width: cR * 2, height: cR * 2)),
                    with: .color(Color.white.opacity(0.9))
                )
            }
        }
    } else {
        let arcW = bodyW * 0.135
        let arcH = bodyH * 0.055
        let arcStroke = max(1.6, bodyW * 0.036)
        for ex in [cx - eyeSpacing + eyeGazeX * 0.7, cx + eyeSpacing + eyeGazeX * 0.7] {
            var arc = Path()
            arc.move(to: CGPoint(x: ex - arcW * 0.5, y: eyeY + arcH * 0.3))
            arc.addQuadCurve(
                to: CGPoint(x: ex + arcW * 0.5, y: eyeY + arcH * 0.3),
                control: CGPoint(x: ex, y: eyeY - arcH * 0.9)
            )
            context.stroke(
                arc,
                with: .color(MascotPalette.capyInk),
                style: StrokeStyle(lineWidth: arcStroke, lineCap: .round)
            )
        }
    }

    // Balancing 3D Tangerine + Leaf on top of head
    let tangW = bodyW * 0.26
    let tangH = bodyH * 0.25
    let tangBob = sin(floatPhase - 0.5) * tangH * 0.06
    let tangCenter = CGPoint(x: cx, y: bodyRect.minY - tangH * 0.36 + tangBob)
    let tangRect = CGRect(x: tangCenter.x - tangW * 0.5, y: tangCenter.y - tangH * 0.5, width: tangW, height: tangH)

    context.fill(
        Path(ellipseIn: tangRect),
        with: .radialGradient(
            Gradient(colors: [MascotPalette.tangGold, MascotPalette.tangMid, MascotPalette.tangDeep]),
            center: CGPoint(x: tangCenter.x - tangW * 0.16, y: tangCenter.y - tangH * 0.20),
            startRadius: 0,
            endRadius: tangW * 0.72
        )
    )

    var leaf = Path()
    let lx = tangCenter.x + tangW * 0.02
    let ly = tangCenter.y - tangH * 0.44
    leaf.move(to: CGPoint(x: lx, y: ly))
    leaf.addQuadCurve(
        to: CGPoint(x: lx + tangW * 0.52, y: ly - tangH * 0.18),
        control: CGPoint(x: lx + tangW * 0.22, y: ly - tangH * 0.38)
    )
    leaf.addQuadCurve(
        to: CGPoint(x: lx, y: ly),
        control: CGPoint(x: lx + tangW * 0.26, y: ly + tangH * 0.08)
    )
    leaf.closeSubpath()
    context.fill(leaf, with: .color(MascotPalette.leafGreen))
}

// MARK: - Shared Drawing Helpers
private func drawGroundShadow(
    context: inout GraphicsContext,
    center: CGPoint,
    width: CGFloat,
    height: CGFloat,
    liftOffset: CGFloat,
    color: Color
) {
    let scale = max(0.82, min(1.06, 1.0 - (-liftOffset / max(1.0, height * 6.0)) * 0.08))
    let w = width * scale
    let rect = CGRect(x: center.x - w * 0.5, y: center.y - height * 0.5, width: w, height: height)
    context.fill(
        Path(ellipseIn: rect),
        with: .radialGradient(
            Gradient(colors: [color.opacity(0.24), color.opacity(0.08), .clear]),
            center: center,
            startRadius: 0,
            endRadius: w * 0.55
        )
    )
}

private func drawExpressiveRoundedFace(
    context: inout GraphicsContext,
    faceCenter: CGPoint,
    bodyW: CGFloat,
    bodyH: CGFloat,
    mood: AiMascotMood,
    blinkOpenness: CGFloat,
    activityPulse: CGFloat,
    eyeFill: Color,
    cheekGlow: Color,
    isCompact: Bool
) {
    let eyeSpacing = bodyW * 0.195
    let leftEye = CGPoint(x: faceCenter.x - eyeSpacing, y: faceCenter.y - bodyH * 0.02)
    let rightEye = CGPoint(x: faceCenter.x + eyeSpacing, y: faceCenter.y - bodyH * 0.02)

    let cheekR = bodyW * 0.15
    for cheek in [
        CGPoint(x: leftEye.x - bodyW * 0.05, y: leftEye.y + bodyH * 0.11),
        CGPoint(x: rightEye.x + bodyW * 0.05, y: rightEye.y + bodyH * 0.11)
    ] {
        context.fill(
            Path(ellipseIn: CGRect(x: cheek.x - cheekR, y: cheek.y - cheekR, width: cheekR * 2, height: cheekR * 2)),
            with: .radialGradient(
                Gradient(colors: [cheekGlow.opacity(0.45), .clear]),
                center: cheek,
                startRadius: 0,
                endRadius: cheekR
            )
        )
    }

    let eyeW = bodyW * 0.105
    let eyeH = bodyH * 0.155
    if mood == .happy || mood == .celebrating {
        let strokeW = max(1.8, bodyW * 0.048)
        for eye in [leftEye, rightEye] {
            var arc = Path()
            arc.move(to: CGPoint(x: eye.x - eyeW * 0.65, y: eye.y + eyeH * 0.14))
            arc.addQuadCurve(
                to: CGPoint(x: eye.x + eyeW * 0.65, y: eye.y + eyeH * 0.14),
                control: CGPoint(x: eye.x, y: eye.y - eyeH * 0.58)
            )
            context.stroke(arc, with: .color(eyeFill), style: StrokeStyle(lineWidth: strokeW, lineCap: .round))
        }
    } else {
        let curH = max(eyeW * 0.24, eyeH * blinkOpenness)
        for eye in [leftEye, rightEye] {
            let rect = CGRect(x: eye.x - eyeW * 0.5, y: eye.y - curH * 0.5, width: eyeW, height: curH)
            context.fill(
                Path(ellipseIn: rect),
                with: .linearGradient(
                    Gradient(colors: [MascotPalette.dapyEyeTop, eyeFill]),
                    startPoint: CGPoint(x: rect.midX, y: rect.minY),
                    endPoint: CGPoint(x: rect.midX, y: rect.maxY)
                )
            )
            if blinkOpenness > 0.42 {
                let cR = eyeW * 0.24
                let wPt = CGPoint(x: eye.x - eyeW * 0.14, y: eye.y - curH * 0.22)
                context.fill(
                    Path(ellipseIn: CGRect(x: wPt.x - cR, y: wPt.y - cR, width: cR * 2, height: cR * 2)),
                    with: .color(Color.white.opacity(0.94))
                )
                if !isCompact {
                    let sR = cR * 0.45
                    let sPt = CGPoint(x: eye.x + eyeW * 0.16, y: eye.y + curH * 0.20)
                    context.fill(
                        Path(ellipseIn: CGRect(x: sPt.x - sR, y: sPt.y - sR, width: sR * 2, height: sR * 2)),
                        with: .color(cheekGlow.opacity(0.70))
                    )
                }
            }
        }
    }

    let mouthY = faceCenter.y + bodyH * 0.085
    let mouthStroke = max(1.5, bodyW * 0.04)
    switch mood {
    case .thinking:
        let r = bodyW * (0.036 + activityPulse * 0.008)
        context.fill(
            Path(ellipseIn: CGRect(x: faceCenter.x + bodyW * 0.02 - r, y: mouthY - r, width: r * 2, height: r * 2)),
            with: .color(eyeFill)
        )
    case .alert:
        let oH = bodyH * (0.05 + activityPulse * 0.04)
        let oW = bodyW * 0.115
        context.fill(
            Path(ellipseIn: CGRect(x: faceCenter.x - oW * 0.5, y: mouthY - oH * 0.35, width: oW, height: oH)),
            with: .color(eyeFill)
        )
    default:
        let smileW = bodyW * (mood == .celebrating || mood == .happy ? 0.175 : 0.145)
        let smileDepth = bodyH * (mood == .celebrating || mood == .happy ? 0.095 : 0.072)
        var smile = Path()
        smile.move(to: CGPoint(x: faceCenter.x - smileW * 0.5, y: mouthY))
        smile.addQuadCurve(
            to: CGPoint(x: faceCenter.x + smileW * 0.5, y: mouthY),
            control: CGPoint(x: faceCenter.x, y: mouthY + smileDepth)
        )
        context.stroke(smile, with: .color(eyeFill), style: StrokeStyle(lineWidth: mouthStroke, lineCap: .round))
    }
}

private func drawCelebrationSparkles(
    context: inout GraphicsContext,
    size: CGSize,
    persona: AiMascotPersona,
    phase: CGFloat,
    pulse: CGFloat
) {
    let minDim = min(size.width, size.height)
    let cx = size.width * 0.5
    let cy = size.height * 0.45
    let accent = persona.accentColor

    let offsets: [(CGFloat, CGFloat, CGFloat)] = [
        (-0.38, -0.30, 0.0),
        (0.39, -0.26, 1.5),
        (-0.42, 0.12, 2.7),
        (0.41, 0.14, 4.1)
    ]

    for (ox, oy, offsetPhase) in offsets {
        let px = cx + ox * minDim + cos(phase + offsetPhase) * minDim * 0.02
        let py = cy + oy * minDim + sin(phase + offsetPhase) * minDim * 0.03
        let rLong = minDim * (0.042 + pulse * 0.015)
        let rShort = rLong * 0.28
        var star = Path()
        star.move(to: CGPoint(x: px, y: py - rLong))
        star.addQuadCurve(to: CGPoint(x: px + rLong, y: py), control: CGPoint(x: px + rShort, y: py - rShort))
        star.addQuadCurve(to: CGPoint(x: px, y: py + rLong), control: CGPoint(x: px + rShort, y: py + rShort))
        star.addQuadCurve(to: CGPoint(x: px - rLong, y: py), control: CGPoint(x: px - rShort, y: py + rShort))
        star.addQuadCurve(to: CGPoint(x: px, y: py - rLong), control: CGPoint(x: px - rShort, y: py - rShort))
        star.closeSubpath()

        context.fill(star, with: .color(accent.opacity(0.65)))
    }
}
