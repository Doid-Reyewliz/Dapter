//
//  ChatView.swift
//  Dapter (iOS - Liquid Glass)
//
//  Gemini Intelligence-inspired AI financial assistant screen:
//  - Clean Liquid Glass & tonal surfaces; energy-only Gemini gradient sweep
//    active ONLY while thinking, streaming, analyzing attachments, or voice-listening
//  - Respects @Environment(\.accessibilityReduceMotion)
//  - Borderless assistant prose + structured coach/query cards + up to 4 GroundedSourceChips
//  - Interactive AddReviewCard for all 7 MutationToolTypes + receipt scans + Confirm All + Edit
//  - Floating pill composer with '+' attachment sheet (.medium detent) & morphing mic/stop/send
//

import SwiftUI

public struct ChatView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var coordinator = AiChatCoordinator.shared
    @State private var inputText: String = ""
    @State private var isShowingAttachmentSheet: Bool = false
    @State private var isShowingModelCatalog: Bool = false
    @State private var editingDraftContext: DraftEditContext? = nil
    @FocusState private var isInputFocused: Bool

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var activePersona: AiMascotPersona {
        AiMascotPersona.fromKey(store.userProfile.aiMascotRaw)
    }

    private var engineMode: AiEngineMode {
        AiEngineMode.fromRaw(store.userProfile.aiEngineModeRaw)
    }

    private var isListening: Bool {
        coordinator.voiceController.isListening
    }

    private var voiceErrorMessage: String? {
        if case .error(let msg) = coordinator.voiceController.state {
            return msg
        }
        return nil
    }

    private var isAiEnergyActive: Bool {
        coordinator.isThinking ||
        coordinator.isStreaming ||
        coordinator.isGenerating ||
        coordinator.isAnalyzingAttachment ||
        isListening
    }

    private var trimmedInput: String {
        inputText.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var activeHeroMood: AiMascotMood {
        if coordinator.isThinking || coordinator.isAnalyzingAttachment {
            return .thinking
        }
        if coordinator.isStreaming || isListening {
            return .alert
        }
        return coordinator.activeMascotMood
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            VStack(spacing: 0) {
                chatHeaderBar
                    .padding(.horizontal, 16)
                    .padding(.top, 10)
                    .padding(.bottom, 10)

                Divider().opacity(0.18)

                messagesScrollArea

                composerDock
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                    .padding(.bottom, 10)
            }
        }
        .onAppear {
            coordinator.voiceController.language = appState.selectedLanguage
        }
        .onChange(of: appState.selectedLanguage) { _, newLang in
            coordinator.voiceController.language = newLang
        }
        .onDisappear {
            if coordinator.voiceController.isListening {
                coordinator.voiceController.cancel()
            }
        }
        .sheet(isPresented: $isShowingAttachmentSheet) {
            ChatAttachmentSheet { data, mimeType in
                Task {
                    await coordinator.processAttachment(
                        imageData: data,
                        mimeType: mimeType,
                        store: store,
                        language: appState.selectedLanguage
                    )
                }
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
            .presentationBackground(.clear)
        }
        .sheet(isPresented: $isShowingModelCatalog) {
            LocalAiModelCatalogSheet()
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(item: $editingDraftContext) { ctx in
            EditReviewDraftSheet(
                draft: ctx.draft,
                categories: store.categories,
                accounts: store.accounts,
                language: appState.selectedLanguage
            ) { updatedDraft in
                if let mIdx = store.chatMessages.firstIndex(where: { $0.id == ctx.messageId }),
                   let dIdx = store.chatMessages[mIdx].reviewDrafts.firstIndex(where: { $0.id == updatedDraft.id }) {
                    var msg = store.chatMessages[mIdx]
                    msg.reviewDrafts[dIdx] = updatedDraft
                    store.updateChatMessage(msg)
                }
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
            .presentationBackground(.clear)
        }
    }

    // MARK: - 1. Header

    private var chatHeaderBar: some View {
        HStack(spacing: 10) {
            ZStack {
                if isAiEnergyActive && !reduceMotion {
                    GeminiEnergyHalo(cornerRadius: 24, lineWidth: 2.0)
                        .frame(width: 48, height: 48)
                }

                DapyAiMascotView(
                    persona: activePersona,
                    mood: activeHeroMood,
                    size: 42,
                    isAnimated: true,
                    showShadow: false
                ) {
                    cycleMascot()
                }
            }

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(activePersona.displayName(for: appState.selectedLanguage))
                        .font(.system(size: 17, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    Menu {
                        ForEach(AiMascotPersona.allCases) { persona in
                            Button {
                                selectMascot(persona)
                            } label: {
                                Label(
                                    persona.displayName(for: appState.selectedLanguage),
                                    systemImage: persona == activePersona ? "checkmark" : "sparkles"
                                )
                            }
                        }
                    } label: {
                        Image(systemName: "chevron.down.circle.fill")
                            .font(.system(size: 13))
                            .foregroundStyle(activePersona.accentColor)
                    }
                }

                // Engine pill
                Button {
                    HapticFeedback.light()
                    isShowingModelCatalog = true
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: engineIconName)
                            .font(.system(size: 10, weight: .semibold))
                        Text(engineTitle)
                            .font(.system(size: 11, weight: .semibold, design: .rounded))
                            .lineLimit(1)
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .buttonStyle(PlainButtonStyle())
            }

            Spacer(minLength: 4)

            if coordinator.isGenerating {
                Button {
                    HapticFeedback.medium()
                    coordinator.cancelGeneration()
                } label: {
                    Image(systemName: "stop.circle.fill")
                        .font(.system(size: 20))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                        .frame(width: 34, height: 34)
                        .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                        .clipShape(Circle())
                }
                .accessibilityLabel(Text(loc.aiStopGeneration))
            } else if !store.chatMessages.isEmpty {
                Button {
                    HapticFeedback.light()
                    coordinator.clearHistory(store: store)
                } label: {
                    Image(systemName: "trash")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .frame(width: 34, height: 34)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(Circle())
                }
                .accessibilityLabel(Text(loc.aiClearChat))
            }

            Button {
                HapticFeedback.light()
                isShowingModelCatalog = true
            } label: {
                Image(systemName: "cpu")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .frame(width: 34, height: 34)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
            }
            .accessibilityLabel(Text(loc.aiModelCatalog))

            Button {
                HapticFeedback.light()
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.system(size: 25))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }

    // MARK: - 2. Messages Area

    private var messagesScrollArea: some View {
        ScrollViewReader { proxy in
            ScrollView(.vertical, showsIndicators: false) {
                LazyVStack(alignment: .leading, spacing: 16) {
                    if store.chatMessages.isEmpty && !coordinator.isGenerating {
                        welcomeEmptyState
                            .padding(.top, 20)
                    } else {
                        ForEach(store.chatMessages) { msg in
                            messageRow(for: msg)
                                .id(msg.id)
                        }
                    }

                    if coordinator.isGenerating || coordinator.isAnalyzingAttachment {
                        streamingStatusRow
                            .id("streaming_row")
                    }

                    Color.clear.frame(height: 12).id("bottom_anchor")
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
            }
            .onChange(of: store.chatMessages.count) { _, _ in
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    proxy.scrollTo("bottom_anchor", anchor: .bottom)
                }
            }
            .onChange(of: coordinator.streamingText) { _, _ in
                proxy.scrollTo("bottom_anchor", anchor: .bottom)
            }
        }
    }

    private var welcomeEmptyState: some View {
        VStack(spacing: 18) {
            DapyAiMascotView(
                persona: activePersona,
                mood: .happy,
                size: 96,
                isAnimated: true,
                showShadow: true
            ) {
                cycleMascot()
            }

            VStack(spacing: 6) {
                Text(activePersona.greetingHeadline(for: appState.selectedLanguage, userName: store.userProfile.name))
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(activePersona.greetingSubtitle(for: appState.selectedLanguage))
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 8) {
                ForEach(quickPrompts, id: \.self) { prompt in
                    Button {
                        HapticFeedback.selection()
                        sendPrompt(prompt)
                    } label: {
                        HStack(spacing: 10) {
                            Image(systemName: "sparkles")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(activePersona.accentColor)
                            Text(prompt)
                                .font(.system(size: 14, weight: .medium, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                .multilineTextAlignment(.leading)
                            Spacer(minLength: 0)
                            Image(systemName: "arrow.up.right")
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                        .background(LiquidGlassTheme.Colors.glassFillStandard)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                        )
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                }
            }
            .padding(.top, 6)
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private func messageRow(for msg: PersistedChatMessage) -> some View {
        switch msg.role {
        case .user:
            HStack {
                Spacer(minLength: 48)
                Text(msg.text)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 11)
                    .background(LiquidGlassTheme.Colors.glassFillElevated)
                    .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                    )
            }

        case .system:
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: msg.isError ? "exclamationmark.triangle.fill" : "info.circle.fill")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(msg.isError ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.amber)
                    .padding(.top, 2)

                Text(msg.text)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background((msg.isError ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.amber).opacity(0.12))
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))

        case .assistant:
            VStack(alignment: .leading, spacing: 10) {
                // Borderless readable prose directly on surface (Gemini Intelligence spec)
                if !msg.text.isEmpty {
                    Text(msg.text)
                        .font(.system(size: 15, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .lineSpacing(3)
                        .textSelection(.enabled)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }

                // Fact-check warning banner for analytical grounding issues
                if let fact = msg.factCheck, !fact.passed {
                    HStack(spacing: 8) {
                        Image(systemName: "exclamationmark.shield.fill")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                        Text(loc.aiHallucinationRisk)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                    .clipShape(Capsule())
                }

                // Structured Coach / History Cards
                if let affordability = coordinator.affordabilityReports[msg.id] {
                    AffordabilityCoachCard(report: affordability, loc: loc) {
                        coordinator.proposeCooldownDraft(from: affordability, hours: 48, store: store)
                    }
                }

                if let savings = coordinator.savingsPlanReports[msg.id] {
                    SavingsPlanCoachCard(report: savings, loc: loc) {
                        coordinator.proposeGoalDraft(from: savings, store: store)
                    }
                }

                if let historyResult = coordinator.historyQueryResults[msg.id] {
                    HistoryQueryResultCard(result: historyResult, loc: loc) { filterHint in
                        appState.openTransactions(filter: filterHint)
                    }
                }

                // Grounded Source Chips (up to 4)
                if !msg.sourceChips.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(Array(msg.sourceChips.prefix(4))) { chip in
                                Button {
                                    HapticFeedback.selection()
                                    appState.openTransactions(filter: chip.filterQuery ?? chip.label)
                                } label: {
                                    HStack(spacing: 5) {
                                        Image(systemName: "doc.text.magnifyingglass")
                                            .font(.system(size: 10, weight: .semibold))
                                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                        Text(chip.label)
                                            .font(.system(size: 11, weight: .semibold, design: .rounded))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                            .lineLimit(1)
                                        if let amt = chip.amountText {
                                            Text(amt)
                                                .font(.system(size: 11, weight: .bold, design: .rounded))
                                                .monospacedDigit()
                                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                        }
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                                    .overlay(
                                        Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                                    )
                                }
                                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
                            }
                        }
                    }
                }

                // Pending AddReviewCards + Confirm All
                let pendingDrafts = msg.reviewDrafts.filter { !$0.isConfirmed && !$0.isDismissed }
                if pendingDrafts.count >= 2 {
                    Button {
                        HapticFeedback.success()
                        _ = coordinator.confirmAllDrafts(forMessageId: msg.id, store: store)
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "checkmark.circle.fill")
                            Text("\(loc.aiConfirmAll) (\(pendingDrafts.count))")
                        }
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(LiquidGlassTheme.Gradients.positiveMesh)
                        .clipShape(Capsule())
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.97))
                }

                ForEach(msg.reviewDrafts) { draft in
                    AddReviewDraftCard(
                        draft: draft,
                        categories: store.categories,
                        language: appState.selectedLanguage,
                        loc: loc,
                        onConfirm: {
                            HapticFeedback.success()
                            _ = coordinator.confirmAddReviewDraft(draft, forMessageId: msg.id, store: store)
                        },
                        onEdit: {
                            HapticFeedback.light()
                            editingDraftContext = DraftEditContext(messageId: msg.id, draft: draft)
                        },
                        onDismiss: {
                            HapticFeedback.light()
                            coordinator.dismissDraft(draft.id, forMessageId: msg.id, store: store)
                        }
                    )
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    @ViewBuilder
    private var streamingStatusRow: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                ProgressView()
                    .controlSize(.small)
                    .tint(activePersona.accentColor)
                Text(loc.aiThinking)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            if !coordinator.streamingText.isEmpty {
                Text(coordinator.streamingText)
                    .font(.system(size: 15, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineSpacing(3)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel(Text(loc.aiThinking))
    }

    // MARK: - 3. Floating Pill Composer + Disclaimer

    private var composerDock: some View {
        VStack(spacing: 6) {
            if let voiceError = voiceErrorMessage {
                HStack(spacing: 8) {
                    Image(systemName: "mic.slash.fill")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    Text(voiceError)
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 4)
                    Button {
                        HapticFeedback.light()
                        coordinator.voiceController.cancel()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 15))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    .buttonStyle(PlainButtonStyle())
                    .accessibilityLabel(Text(loc.aiDismiss))
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Colors.crimson.opacity(0.32), lineWidth: 0.8)
                )
                .transition(.opacity)
            }

            if isListening {
                HStack(spacing: 8) {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.crimson)
                        .frame(width: 8, height: 8)
                    Text(coordinator.voiceController.liveTranscript.isEmpty ? loc.aiListening : coordinator.voiceController.liveTranscript)
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .lineLimit(2)
                    Spacer()
                    VoiceLevelBars(level: coordinator.voiceController.audioLevel, reduceMotion: reduceMotion)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(LiquidGlassTheme.Colors.glassFillStandard)
                .clipShape(Capsule())
                .transition(.opacity)
            }

            HStack(alignment: .bottom, spacing: 8) {
                // '+' Attachment Sheet Button
                Button {
                    HapticFeedback.light()
                    isShowingAttachmentSheet = true
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .frame(width: 36, height: 36)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(Circle())
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
                .accessibilityLabel(Text(loc.aiAttachmentSheetTitle))

                TextField(loc.aiInputPlaceholder, text: $inputText, axis: .vertical)
                    .font(.system(size: 15))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .tint(LiquidGlassTheme.Colors.cyan)
                    .lineLimit(1...5)
                    .focused($isInputFocused)
                    .padding(.vertical, 7)

                // Morphing Mic-to-Stop / Send Button
                if !trimmedInput.isEmpty {
                    Button {
                        sendCurrentInput()
                    } label: {
                        Image(systemName: "arrow.up")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(Color.white)
                            .frame(width: 36, height: 36)
                            .background(LiquidGlassTheme.Gradients.brandPrimary)
                            .clipShape(Circle())
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
                    .disabled(coordinator.isGenerating)
                } else {
                    Button {
                        toggleVoiceCapture()
                    } label: {
                        Image(systemName: isListening ? "stop.fill" : "mic.fill")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(isListening ? Color.white : LiquidGlassTheme.Colors.textPrimary)
                            .frame(width: 36, height: 36)
                            .background(isListening ? AnyShapeStyle(LiquidGlassTheme.Colors.crimson) : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle))
                            .clipShape(Circle())
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
                    .accessibilityLabel(Text(isListening ? loc.aiStopGeneration : loc.aiTapToSpeak))
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 7)
            .background {
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .fill(.ultraThinMaterial)
                    .overlay(
                        RoundedRectangle(cornerRadius: 28, style: .continuous)
                            .fill(LiquidGlassTheme.Colors.glassFillStandard)
                    )
            }
            .overlay {
                if isAiEnergyActive {
                    if reduceMotion {
                        RoundedRectangle(cornerRadius: 28, style: .continuous)
                            .strokeBorder(activePersona.accentColor.opacity(0.65), lineWidth: 1.5)
                    } else {
                        GeminiEnergyHalo(cornerRadius: 28, lineWidth: 1.8)
                    }
                } else {
                    RoundedRectangle(cornerRadius: 28, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
                }
            }
            .animation(.easeInOut(duration: 0.30), value: isAiEnergyActive)

            Text(loc.aiDisclaimer)
                .font(.system(size: 11, weight: .regular))
                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                .multilineTextAlignment(.center)
        }
    }

    // MARK: - Actions & Helpers

    private var quickPrompts: [String] {
        [loc.aiEmptyPrompt1, loc.aiEmptyPrompt2, loc.aiEmptyPrompt3, loc.aiEmptyPrompt4]
    }

    private var engineTitle: String {
        switch engineMode {
        case .local:
            return loc.aiEngineLocal
        case .localEndpoint:
            let model = store.userProfile.localEndpointModel.trimmingCharacters(in: .whitespacesAndNewlines)
            return model.isEmpty ? loc.aiEngineEndpoint : model
        case .cloudHydrogen:
            return CloudGoogleAiModel.fromKey(store.userProfile.cloudAiModelRaw).fullDisplayName
        }
    }

    private var engineIconName: String {
        switch engineMode {
        case .local: return "cpu"
        case .localEndpoint: return "server.rack"
        case .cloudHydrogen: return "sparkles"
        }
    }

    private func sendCurrentInput() {
        let query = trimmedInput
        guard !query.isEmpty else { return }
        HapticFeedback.light()
        inputText = ""
        isInputFocused = false
        coordinator.sendMessage(query, store: store, language: appState.selectedLanguage)
    }

    private func sendPrompt(_ prompt: String) {
        inputText = ""
        isInputFocused = false
        coordinator.sendMessage(prompt, store: store, language: appState.selectedLanguage)
    }

    private func toggleVoiceCapture() {
        if isListening {
            HapticFeedback.medium()
            if let result = coordinator.voiceController.stopListening(),
               !result.transcript.isEmpty {
                inputText = result.transcript
            }
        } else {
            HapticFeedback.light()
            Task {
                await coordinator.voiceController.startListening()
            }
        }
    }

    private func cycleMascot() {
        HapticFeedback.selection()
        let all = AiMascotPersona.allCases
        if let idx = all.firstIndex(of: activePersona) {
            selectMascot(all[(idx + 1) % all.count])
        }
    }

    private func selectMascot(_ persona: AiMascotPersona) {
        var updated = store.userProfile
        updated.aiMascotRaw = persona.rawValue
        store.updateUserProfile(updated)
    }
}

// MARK: - Gemini Active Energy Halo (Active States Only)
private struct GeminiEnergyHalo: View {
    let cornerRadius: CGFloat
    let lineWidth: CGFloat

    private static let geminiColors: [Color] = [
        Color(red: 0.24, green: 0.56, blue: 0.98),
        Color(red: 0.39, green: 0.40, blue: 0.95),
        Color(red: 0.66, green: 0.33, blue: 0.97),
        Color(red: 0.02, green: 0.71, blue: 0.83),
        Color(red: 0.24, green: 0.56, blue: 0.98)
    ]

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0)) { timeline in
            let angle = (timeline.date.timeIntervalSinceReferenceDate * 95.0).truncatingRemainder(dividingBy: 360.0)
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .strokeBorder(
                    AngularGradient(
                        colors: Self.geminiColors,
                        center: .center,
                        angle: .degrees(angle)
                    ),
                    lineWidth: lineWidth
                )
        }
        .allowsHitTesting(false)
    }
}

private struct VoiceLevelBars: View {
    let level: Float
    let reduceMotion: Bool

    var body: some View {
        HStack(spacing: 3) {
            ForEach(0..<4, id: \.self) { idx in
                let factor = reduceMotion ? 0.5 : CGFloat(max(0.25, min(1.0, Double(level) * (0.6 + Double(idx) * 0.2))))
                Capsule()
                    .fill(LiquidGlassTheme.Colors.cyan)
                    .frame(width: 3, height: 14 * factor)
            }
        }
        .frame(height: 16)
    }
}

// MARK: - Structured Coach & Query Cards

private struct AffordabilityCoachCard: View {
    let report: AffordabilityReport
    let loc: LocalizedStrings
    let onStartCooldown: () -> Void

    private var verdictColor: Color {
        switch report.verdict {
        case .canAffordSafely: return LiquidGlassTheme.Colors.emerald
        case .stretchWithTrim: return LiquidGlassTheme.Colors.amber
        case .riskyWaitCooldown: return LiquidGlassTheme.Colors.crimson
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(report.itemTitle)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Spacer()
                Text("\(MoneyMath.formatMoney(report.priceKzt)) ₸")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(verdictColor)
            }

            HStack(spacing: 12) {
                Text("\(MoneyMath.formatMoney(report.balanceAfterCashKzt)) ₸")
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                if let before = report.runwayBeforeDays, let after = report.runwayAfterCashDays {
                    Text("\(before)→\(after) \(loc.shortDaysUnit)")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(verdictColor)
                }
            }

            if report.verdict != .canAffordSafely {
                Button {
                    HapticFeedback.light()
                    onStartCooldown()
                } label: {
                    Label(loc.aiStartCooldown48h, systemImage: "hourglass")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(verdictColor)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 7)
                        .background(verdictColor.opacity(0.14))
                        .clipShape(Capsule())
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(14)
        .liquidGlass(cornerRadius: 20, strokeColor: verdictColor.opacity(0.32))
    }
}

private struct SavingsPlanCoachCard: View {
    let report: SavingsPlanReport
    let loc: LocalizedStrings
    let onCreateGoal: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(report.goalTitle)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                Spacer()
                Text("\(MoneyMath.formatMoney(report.targetAmountKzt)) ₸")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }

            Text("\(report.horizonLabel) • \(MoneyMath.formatMoney(report.requiredPerWeekKzt.rounded())) ₸ / 7\(loc.shortDaysUnit)")
                .font(.system(size: 12, weight: .medium))
                .monospacedDigit()
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

            Button {
                HapticFeedback.light()
                onCreateGoal()
            } label: {
                Label(loc.aiCreateGoal, systemImage: "flag.fill")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(LiquidGlassTheme.Gradients.positiveMesh)
                    .clipShape(Capsule())
            }
            .buttonStyle(PlainButtonStyle())
        }
        .padding(14)
        .liquidGlass(cornerRadius: 20, strokeColor: LiquidGlassTheme.Colors.emerald.opacity(0.32))
    }
}

private struct HistoryQueryResultCard: View {
    let result: HistoryQueryResult
    let loc: LocalizedStrings
    let onOpenTransactions: (String?) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(result.title)
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Text(result.periodLabel)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                Spacer()
                Text("\(MoneyMath.formatMoney(result.totalAmountKzt)) ₸")
                    .font(.system(size: 15, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
            }

            ForEach(Array(result.topGroups.prefix(3))) { grp in
                HStack {
                    Text(grp.label)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .lineLimit(1)
                    Spacer()
                    Text("\(MoneyMath.formatMoney(grp.totalKzt)) ₸")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(grp.isAlert ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.textSecondary)
                }
            }

            if result.showOpenTransactionsButton {
                Button {
                    HapticFeedback.selection()
                    onOpenTransactions(result.filterQueryHint)
                } label: {
                    Label(loc.aiOpenTransactions, systemImage: "arrow.up.right.square")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(14)
        .liquidGlass(cornerRadius: 20, strokeColor: LiquidGlassTheme.Colors.cyan.opacity(0.28))
    }
}

// MARK: - Interactive AddReviewDraftCard (All 7 MutationToolTypes + Receipts)

private struct AddReviewDraftCard: View {
    let draft: AddReviewDraft
    let categories: [FinancialCategory]
    let language: AppLanguage
    let loc: LocalizedStrings
    let onConfirm: () -> Void
    let onEdit: () -> Void
    let onDismiss: () -> Void

    private var categoryColor: Color {
        if let catId = draft.categoryId,
           let cat = categories.first(where: { $0.id == catId }) {
            return Color(hex: cat.colorHex)
        }
        switch draft.toolType {
        case .addGoal: return LiquidGlassTheme.Colors.emerald
        case .deleteTransaction: return LiquidGlassTheme.Colors.crimson
        case .addDebt: return LiquidGlassTheme.Colors.amber
        default: return LiquidGlassTheme.Colors.cyan
        }
    }

    private var toolLabel: String {
        switch (draft.toolType, language) {
        case (.addTransaction, .ru): return "Новая операция"
        case (.addTransaction, .kk): return "Жаңа операция"
        case (.addTransaction, .en): return "New Transaction"
        case (.updateTransaction, .ru): return "Изменение операции"
        case (.updateTransaction, .kk): return "Операцияны өзгерту"
        case (.updateTransaction, .en): return "Update Transaction"
        case (.deleteTransaction, .ru): return "Удаление операции"
        case (.deleteTransaction, .kk): return "Операцияны өшіру"
        case (.deleteTransaction, .en): return "Delete Transaction"
        case (.addDebt, .ru): return "Новый долг"
        case (.addDebt, .kk): return "Жаңа қарыз"
        case (.addDebt, .en): return "New Debt"
        case (.setBudget, .ru): return "Лимит бюджета"
        case (.setBudget, .kk): return "Бюджет лимиті"
        case (.setBudget, .en): return "Budget Limit"
        case (.addGoal, .ru): return "Финансовая цель"
        case (.addGoal, .kk): return "Қаржы мақсаты"
        case (.addGoal, .en): return "Savings Goal"
        case (.addImpulseCooldown, .ru): return "Пауза на покупку"
        case (.addImpulseCooldown, .kk): return "Сатып алу кідірісі"
        case (.addImpulseCooldown, .en): return "Impulse Cooldown"
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                HStack(spacing: 8) {
                    Circle()
                        .fill(categoryColor.opacity(0.18))
                        .frame(width: 32, height: 32)
                        .overlay {
                            Image(systemName: toolIcon)
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(categoryColor)
                        }
                    Text(toolLabel)
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                Spacer()

                // FactCheck Pill
                HStack(spacing: 4) {
                    Image(systemName: draft.factCheck.passed ? "checkmark.seal.fill" : "exclamationmark.triangle.fill")
                        .font(.system(size: 11))
                    Text(draft.factCheck.passed ? loc.aiFactsOk : loc.aiHallucinationRisk)
                        .font(.system(size: 10, weight: .bold, design: .rounded))
                }
                .foregroundStyle(draft.factCheck.passed ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background((draft.factCheck.passed ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber).opacity(0.14))
                .clipShape(Capsule())
            }

            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(draft.title)
                        .font(.system(size: 16, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    HStack(spacing: 6) {
                        if let catName = draft.categoryName, !catName.isEmpty {
                            Text(catName)
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundStyle(categoryColor)
                        }
                        if let accName = draft.accountName, !accName.isEmpty {
                            Text("• \(accName)")
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }
                }

                Spacer()

                Text(CurrencyService.shared.format(amount: draft.amount, currency: draft.currency))
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(draft.transactionType == .income ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.textPrimary)
            }

            if !draft.factCheck.passed && !draft.factCheck.warnings.isEmpty {
                Text(draft.factCheck.warnings.joined(separator: " "))
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.amber)
                    .padding(8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(LiquidGlassTheme.Colors.amber.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }

            if draft.isConfirmed {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark.circle.fill")
                    Text(loc.aiConfirmedBadge)
                }
                .font(.system(size: 12, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            } else if draft.isDismissed {
                Text(loc.aiDismissedBadge)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            } else {
                HStack(spacing: 8) {
                    Button(action: onDismiss) {
                        Text(loc.aiDismiss)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 9)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(PlainButtonStyle())

                    Button(action: onEdit) {
                        Text(loc.aiEditDraft)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 9)
                            .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(PlainButtonStyle())

                    Spacer(minLength: 4)

                    Button(action: onConfirm) {
                        HStack(spacing: 5) {
                            Image(systemName: "checkmark")
                                .font(.system(size: 11, weight: .bold))
                            Text(loc.aiConfirmSave)
                                .lineLimit(1)
                        }
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 9)
                        .background(LiquidGlassTheme.Gradients.brandPrimary)
                        .clipShape(Capsule())
                    }
                    .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
                }
            }
        }
        .padding(16)
        .liquidGlass(
            cornerRadius: 22,
            strokeColor: draft.factCheck.passed ? categoryColor.opacity(0.35) : LiquidGlassTheme.Colors.amber.opacity(0.55)
        )
    }

    private var toolIcon: String {
        switch draft.toolType {
        case .addTransaction: return "plus"
        case .updateTransaction: return "pencil"
        case .deleteTransaction: return "trash"
        case .addDebt: return "person.2.fill"
        case .setBudget: return "chart.pie.fill"
        case .addGoal: return "flag.fill"
        case .addImpulseCooldown: return "hourglass"
        }
    }
}

private struct DraftEditContext: Identifiable {
    var id: UUID { draft.id }
    let messageId: UUID
    let draft: AddReviewDraft
}

private struct EditReviewDraftSheet: View {
    @Environment(\.dismiss) private var dismiss
    let originalDraft: AddReviewDraft
    let categories: [FinancialCategory]
    let accounts: [Account]
    let language: AppLanguage
    let onSave: (AddReviewDraft) -> Void

    @State private var titleText: String = ""
    @State private var amountText: String = ""
    @State private var selectedCategoryId: UUID? = nil
    @State private var selectedAccountId: UUID? = nil

    init(
        draft: AddReviewDraft,
        categories: [FinancialCategory],
        accounts: [Account],
        language: AppLanguage,
        onSave: @escaping (AddReviewDraft) -> Void
    ) {
        self.originalDraft = draft
        self.categories = categories
        self.accounts = accounts
        self.language = language
        self.onSave = onSave
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: language)
    }

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(spacing: 16) {
                HStack {
                    Text(loc.aiEditDraft)
                        .font(.system(size: 19, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                TextField(loc.title, text: $titleText)
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                TextField(loc.amount, text: $amountText)
                    .dapterDecimalPad()
                    .monospacedDigit()
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                HStack {
                    Text(loc.category)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Picker("", selection: $selectedCategoryId) {
                        ForEach(categories) { cat in
                            Text(loc.localizeCategory(cat.name)).tag(Optional(cat.id))
                        }
                    }
                    .tint(LiquidGlassTheme.Colors.cyan)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                HStack {
                    Text(loc.account)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Picker("", selection: $selectedAccountId) {
                        ForEach(accounts.filter { !$0.isArchived }) { acc in
                            Text(acc.name).tag(Optional(acc.id))
                        }
                    }
                    .tint(LiquidGlassTheme.Colors.cyan)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                Spacer()

                LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                    var updated = originalDraft
                    let cleanTitle = titleText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !cleanTitle.isEmpty { updated.title = cleanTitle }
                    if let amt = MessageTemplate.parseSafeAmount(amountText), amt > 0.0 {
                        updated.amount = amt
                    }
                    updated.categoryId = selectedCategoryId
                    if let catId = selectedCategoryId,
                       let cat = categories.first(where: { $0.id == catId }) {
                        updated.categoryName = loc.localizeCategory(cat.name)
                    }
                    updated.accountId = selectedAccountId
                    if let accId = selectedAccountId,
                       let acc = accounts.first(where: { $0.id == accId }) {
                        updated.accountName = acc.name
                    }
                    onSave(updated)
                    dismiss()
                }
            }
            .padding(20)
        }
        .onAppear {
            titleText = originalDraft.title
            if originalDraft.amount > 0 {
                let posix = Locale(identifier: "en_US_POSIX")
                amountText = originalDraft.amount.truncatingRemainder(dividingBy: 1) == 0
                    ? String(format: "%.0f", locale: posix, originalDraft.amount)
                    : String(format: "%.2f", locale: posix, originalDraft.amount)
            } else {
                amountText = ""
            }
            selectedCategoryId = originalDraft.categoryId
            selectedAccountId = originalDraft.accountId
        }
    }
}
