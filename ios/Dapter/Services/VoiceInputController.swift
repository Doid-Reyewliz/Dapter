//
//  VoiceInputController.swift
//  Dapter (iOS - Liquid Glass)
//
//  Pure-Swift 16 kHz mono 16-bit PCM WAV encoder (100% unit-testable on macOS & iOS)
//  and iOS AVAudioEngine + SFSpeechRecognizer live voice capture controller.
//

import Foundation
import Observation

#if os(iOS) && canImport(AVFAudio) && canImport(Speech)
import AVFAudio
import Speech
#endif

// MARK: - Pure Swift WAV Audio Encoder (Unguarded Cross-Platform)

public enum WavAudioEncoder {
    public static let sampleRateHz: Int = 16_000
    public static let channels: Int = 1
    public static let bitsPerSample: Int = 16
    public static let headerSizeBytes: Int = 44

    /// Builds a standard 44-byte RIFF/WAVE PCM header (16 kHz, mono, 16-bit little-endian by default).
    public static func buildWavHeader(
        pcmByteCount: Int,
        sampleRate: Int = sampleRateHz,
        channels: Int = channels,
        bitsPerSample: Int = bitsPerSample
    ) -> Data {
        let safePcmBytes = max(0, pcmByteCount)
        let safeRate = max(1, sampleRate)
        let safeChannels = max(1, channels)
        let safeBits = max(8, bitsPerSample)
        let byteRate = safeRate * safeChannels * (safeBits / 8)
        let blockAlign = safeChannels * (safeBits / 8)
        let chunkSize = 36 + safePcmBytes

        var header = Data(capacity: headerSizeBytes)
        header.append(contentsOf: [0x52, 0x49, 0x46, 0x46]) // "RIFF"
        appendUInt32LE(UInt32(clamping: chunkSize), to: &header)
        header.append(contentsOf: [0x57, 0x41, 0x56, 0x45]) // "WAVE"
        header.append(contentsOf: [0x66, 0x6D, 0x74, 0x20]) // "fmt "
        appendUInt32LE(16, to: &header)                      // Subchunk1Size (PCM = 16)
        appendUInt16LE(1, to: &header)                       // AudioFormat (PCM = 1)
        appendUInt16LE(UInt16(clamping: safeChannels), to: &header)
        appendUInt32LE(UInt32(clamping: safeRate), to: &header)
        appendUInt32LE(UInt32(clamping: byteRate), to: &header)
        appendUInt16LE(UInt16(clamping: blockAlign), to: &header)
        appendUInt16LE(UInt16(clamping: safeBits), to: &header)
        header.append(contentsOf: [0x64, 0x61, 0x74, 0x61]) // "data"
        appendUInt32LE(UInt32(clamping: safePcmBytes), to: &header)
        return header
    }

    /// Encodes signed 16-bit PCM samples into a complete 16 kHz mono RIFF/WAVE payload.
    public static func encode16kHzMonoPcmWav(samples: [Int16]) -> Data {
        var pcmData = Data(capacity: samples.count * 2)
        for sample in samples {
            let u = UInt16(bitPattern: sample).littleEndian
            withUnsafeBytes(of: u) { pcmData.append(contentsOf: $0) }
        }
        return encodePcm16ToWav(pcmData: pcmData, sampleRate: sampleRateHz, channels: channels)
    }

    /// Wraps raw little-endian PCM-16 bytes with a 44-byte RIFF/WAVE header.
    public static func encodePcm16ToWav(
        pcmData: Data,
        sampleRate: Int = sampleRateHz,
        channels: Int = channels
    ) -> Data {
        var wav = buildWavHeader(
            pcmByteCount: pcmData.count,
            sampleRate: sampleRate,
            channels: channels,
            bitsPerSample: bitsPerSample
        )
        wav.append(pcmData)
        return wav
    }

    /// Validates that [data] has a well-formed 44-byte 16 kHz mono 16-bit PCM RIFF/WAVE header.
    public static func validateWavHeader(_ data: Data) -> Bool {
        guard data.count >= headerSizeBytes else { return false }
        let bytes = [UInt8](data.prefix(headerSizeBytes))

        guard String(bytes: bytes[0..<4], encoding: .ascii) == "RIFF",
              String(bytes: bytes[8..<12], encoding: .ascii) == "WAVE",
              String(bytes: bytes[12..<16], encoding: .ascii) == "fmt ",
              String(bytes: bytes[36..<40], encoding: .ascii) == "data" else {
            return false
        }

        let chunkSize = readUInt32LE(bytes, offset: 4)
        let subchunk1Size = readUInt32LE(bytes, offset: 16)
        let audioFormat = readUInt16LE(bytes, offset: 20)
        let numChannels = readUInt16LE(bytes, offset: 22)
        let sampleRate = readUInt32LE(bytes, offset: 24)
        let byteRate = readUInt32LE(bytes, offset: 28)
        let blockAlign = readUInt16LE(bytes, offset: 32)
        let bitsPerSample = readUInt16LE(bytes, offset: 34)
        let dataSize = readUInt32LE(bytes, offset: 40)

        guard subchunk1Size == 16,
              audioFormat == 1,
              numChannels == UInt16(channels),
              sampleRate == UInt32(sampleRateHz),
              byteRate == UInt32(sampleRateHz * channels * 2),
              blockAlign == UInt16(channels * 2),
              bitsPerSample == UInt16(Self.bitsPerSample),
              Int(dataSize) == data.count - headerSizeBytes,
              Int(chunkSize) == 36 + Int(dataSize) else {
            return false
        }

        return true
    }

    private static func appendUInt32LE(_ value: UInt32, to data: inout Data) {
        var le = value.littleEndian
        withUnsafeBytes(of: &le) { data.append(contentsOf: $0) }
    }

    private static func appendUInt16LE(_ value: UInt16, to data: inout Data) {
        var le = value.littleEndian
        withUnsafeBytes(of: &le) { data.append(contentsOf: $0) }
    }

    private static func readUInt32LE(_ bytes: [UInt8], offset: Int) -> UInt32 {
        UInt32(bytes[offset])
            | (UInt32(bytes[offset + 1]) << 8)
            | (UInt32(bytes[offset + 2]) << 16)
            | (UInt32(bytes[offset + 3]) << 24)
    }

    private static func readUInt16LE(_ bytes: [UInt8], offset: Int) -> UInt16 {
        UInt16(bytes[offset]) | (UInt16(bytes[offset + 1]) << 8)
    }
}

// MARK: - Voice Recording Models

public struct VoiceRecordingResult: Equatable, Sendable {
    public let transcript: String
    public let wavData: Data
    public let durationSeconds: Double

    public init(transcript: String, wavData: Data, durationSeconds: Double) {
        self.transcript = transcript
        self.wavData = wavData
        self.durationSeconds = durationSeconds
    }
}

public enum VoiceInputState: Equatable, Sendable {
    case idle
    case requestingPermission
    case listening(level: Float, liveTranscript: String)
    case processing
    case error(String)
}

// MARK: - Voice Input Controller

@MainActor
@Observable
public final class VoiceInputController {
    public private(set) var state: VoiceInputState = .idle
    public private(set) var audioLevel: Float = 0.0
    public private(set) var liveTranscript: String = ""
    public var language: AppLanguage

    public var isListening: Bool {
        if case .listening = state { return true }
        return false
    }

    #if os(iOS) && canImport(AVFAudio) && canImport(Speech)
    private let hardware = IosAudioCaptureHardware()
    #endif
    private var startedAt: Date?

    public init(language: AppLanguage = .ru) {
        self.language = language
    }

    public func startListening() async {
        guard !isListening else { return }

        #if os(iOS) && canImport(AVFAudio) && canImport(Speech)
        state = .requestingPermission
        liveTranscript = ""
        audioLevel = 0.0

        let micGranted = await requestMicrophonePermission()
        guard micGranted else {
            let msg = Self.localizedPermissionError(language: language)
            state = .error(msg)
            return
        }

        let speechStatus = await requestSpeechAuthorization()
        let speechAuthorized = (speechStatus == .authorized)

        do {
            let localeId = Self.speechLocaleIdentifier(for: language)
            let recognizer = SFSpeechRecognizer(locale: Locale(identifier: localeId))
                ?? SFSpeechRecognizer(locale: Locale(identifier: "ru-RU"))
            try hardware.start(
                recognizer: speechAuthorized ? recognizer : nil,
                onLevel: { [weak self] level in
                    Task { @MainActor in
                        guard let self, self.isListening else { return }
                        self.audioLevel = level
                        self.state = .listening(level: level, liveTranscript: self.liveTranscript)
                    }
                },
                onTranscript: { [weak self] text in
                    Task { @MainActor in
                        guard let self, self.isListening else { return }
                        self.liveTranscript = text
                        self.state = .listening(level: self.audioLevel, liveTranscript: text)
                    }
                },
                onFailure: { [weak self] errMsg in
                    Task { @MainActor in
                        guard let self else { return }
                        self.hardware.stopAndDiscard()
                        self.startedAt = nil
                        self.audioLevel = 0.0
                        self.state = .error(errMsg)
                    }
                }
            )
            startedAt = Date()
            state = .listening(level: 0.0, liveTranscript: "")
        } catch {
            hardware.stopAndDiscard()
            let msg = Self.localizedUnavailableError(language: language, detail: error.localizedDescription)
            state = .error(msg)
        }
        #else
        state = .error(Self.localizedUnavailableError(language: language, detail: "macOS host"))
        #endif
    }

    @discardableResult
    public func stopListening() -> VoiceRecordingResult? {
        #if os(iOS) && canImport(AVFAudio) && canImport(Speech)
        guard isListening else { return nil }
        state = .processing
        let duration = startedAt.map { max(0.0, Date().timeIntervalSince($0)) } ?? 0.0
        startedAt = nil

        let (pcmData, finalTranscript) = hardware.stopAndCollect()
        let transcript = (finalTranscript.isEmpty ? liveTranscript : finalTranscript)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        audioLevel = 0.0
        state = .idle

        let wavData = WavAudioEncoder.encodePcm16ToWav(pcmData: pcmData)
        guard !transcript.isEmpty || wavData.count > WavAudioEncoder.headerSizeBytes else {
            return nil
        }
        return VoiceRecordingResult(
            transcript: transcript,
            wavData: wavData,
            durationSeconds: duration
        )
        #else
        audioLevel = 0.0
        state = .idle
        return nil
        #endif
    }

    public func cancel() {
        #if os(iOS) && canImport(AVFAudio) && canImport(Speech)
        hardware.stopAndDiscard()
        #endif
        startedAt = nil
        audioLevel = 0.0
        liveTranscript = ""
        state = .idle
    }

    // MARK: - Helpers

    private static func speechLocaleIdentifier(for language: AppLanguage) -> String {
        switch language {
        case .kk: return "kk-KZ"
        case .ru: return "ru-RU"
        case .en: return "en-US"
        }
    }

    private static func localizedPermissionError(language: AppLanguage) -> String {
        switch language {
        case .kk: return "Дауыспен енгізу үшін микрофон рұқсаты қажет"
        case .ru: return "Для голосового ввода нужен доступ к микрофону"
        case .en: return "Microphone permission is required for voice input"
        }
    }

    private static func localizedUnavailableError(language: AppLanguage, detail: String) -> String {
        switch language {
        case .kk: return "Дауыспен енгізу қолжетімсіз: \(detail)"
        case .ru: return "Голосовой ввод недоступен: \(detail)"
        case .en: return "Voice input is unavailable: \(detail)"
        }
    }

    #if os(iOS) && canImport(AVFAudio) && canImport(Speech)
    private func requestMicrophonePermission() async -> Bool {
        await AVAudioApplication.requestRecordPermission()
    }

    private func requestSpeechAuthorization() async -> SFSpeechRecognizerAuthorizationStatus {
        await withCheckedContinuation { continuation in
            SFSpeechRecognizer.requestAuthorization { status in
                continuation.resume(returning: status)
            }
        }
    }
    #endif
}

// MARK: - iOS Hardware Audio & Speech Holder

#if os(iOS) && canImport(AVFAudio) && canImport(Speech)
private final class IosAudioCaptureHardware: @unchecked Sendable {
    private let lock = NSLock()
    private var audioEngine: AVAudioEngine?
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    private var pcmBuffer = Data()
    private var latestTranscript = ""
    private var isSessionActive = false

    deinit {
        stopAndDiscard()
    }

    func start(
        recognizer: SFSpeechRecognizer?,
        onLevel: @escaping @Sendable (Float) -> Void,
        onTranscript: @escaping @Sendable (String) -> Void,
        onFailure: @escaping @Sendable (String) -> Void
    ) throws {
        stopAndDiscard()

        let session = AVAudioSession.sharedInstance()
        try session.setCategory(.playAndRecord, mode: .measurement, options: [.duckOthers, .defaultToSpeaker])
        try session.setActive(true, options: .notifyOthersOnDeactivation)
        lock.lock()
        isSessionActive = true
        lock.unlock()

        let engine = AVAudioEngine()
        let inputNode = engine.inputNode
        let hwFormat = inputNode.outputFormat(forBus: 0)

        guard let targetFormat = AVAudioFormat(
            commonFormat: .pcmFormatInt16,
            sampleRate: Double(WavAudioEncoder.sampleRateHz),
            channels: AVAudioChannelCount(WavAudioEncoder.channels),
            interleaved: true
        ) else {
            throw NSError(domain: "DapterVoice", code: -1, userInfo: [NSLocalizedDescriptionKey: "Failed to configure 16kHz PCM format"])
        }

        let converter = AVAudioConverter(from: hwFormat, to: targetFormat)

        let request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true
        if recognizer?.supportsOnDeviceRecognition == true {
            request.requiresOnDeviceRecognition = true
        }

        lock.lock()
        self.audioEngine = engine
        self.recognitionRequest = request
        self.pcmBuffer.removeAll(keepingCapacity: true)
        self.latestTranscript = ""
        lock.unlock()

        if let recognizer, recognizer.isAvailable {
            let task = recognizer.recognitionTask(with: request) { [weak self] result, error in
                guard let self else { return }
                if let result {
                    let text = result.bestTranscription.formattedString
                    self.lock.lock()
                    self.latestTranscript = text
                    self.lock.unlock()
                    onTranscript(text)
                }
                if let error, result == nil {
                    let nsErr = error as NSError
                    // Ignore benign cancellation/no-speech codes when user stops recording
                    if nsErr.code != 1110 && nsErr.code != 216 && nsErr.code != 301 {
                        self.stopAndDiscard()
                        onFailure(error.localizedDescription)
                    }
                }
            }
            lock.lock()
            self.recognitionTask = task
            lock.unlock()
        }

        inputNode.installTap(onBus: 0, bufferSize: 1024, format: hwFormat) { [weak self] buffer, _ in
            guard let self else { return }
            request.append(buffer)

            // Compute normalized RMS amplitude from float channel data if available
            let rms = Self.computeNormalizedRms(from: buffer)
            onLevel(rms)

            // Convert to 16 kHz mono Int16 PCM
            if let converter,
               let convertedData = Self.convertTo16kHzMonoPcm16(buffer: buffer, converter: converter, targetFormat: targetFormat) {
                self.lock.lock()
                let maxBytes = WavAudioEncoder.sampleRateHz * 2 * 30 // 30s safety cap
                if self.pcmBuffer.count < maxBytes {
                    self.pcmBuffer.append(convertedData)
                }
                self.lock.unlock()
            }
        }

        engine.prepare()
        try engine.start()
    }

    func stopAndCollect() -> (Data, String) {
        lock.lock()
        let engine = audioEngine
        let request = recognitionRequest
        let task = recognitionTask
        let pcm = pcmBuffer
        let transcript = latestTranscript
        let shouldDeactivate = isSessionActive
        audioEngine = nil
        recognitionRequest = nil
        recognitionTask = nil
        pcmBuffer.removeAll(keepingCapacity: false)
        latestTranscript = ""
        isSessionActive = false
        lock.unlock()

        engine?.inputNode.removeTap(onBus: 0)
        engine?.stop()
        request?.endAudio()
        task?.finish()
        if shouldDeactivate {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }

        return (pcm, transcript)
    }

    func stopAndDiscard() {
        lock.lock()
        let engine = audioEngine
        let request = recognitionRequest
        let task = recognitionTask
        let shouldDeactivate = isSessionActive
        audioEngine = nil
        recognitionRequest = nil
        recognitionTask = nil
        pcmBuffer.removeAll(keepingCapacity: false)
        latestTranscript = ""
        isSessionActive = false
        lock.unlock()

        engine?.inputNode.removeTap(onBus: 0)
        engine?.stop()
        request?.endAudio()
        task?.cancel()
        if shouldDeactivate {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }

    private static func computeNormalizedRms(from buffer: AVAudioPCMBuffer) -> Float {
        let frameCount = Int(buffer.frameLength)
        guard frameCount > 0 else { return 0.0 }
        if let floatData = buffer.floatChannelData {
            let samples = floatData[0]
            var sumSq: Double = 0.0
            for i in 0..<frameCount {
                let s = Double(samples[i])
                sumSq += s * s
            }
            let rms = sqrt(sumSq / Double(frameCount))
            return min(max(Float(rms * 6.0), 0.0), 1.0)
        }
        if let int16Data = buffer.int16ChannelData {
            let samples = int16Data[0]
            var sumSq: Double = 0.0
            for i in 0..<frameCount {
                let s = Double(samples[i]) / 32768.0
                sumSq += s * s
            }
            let rms = sqrt(sumSq / Double(frameCount))
            return min(max(Float(rms * 6.0), 0.0), 1.0)
        }
        return 0.0
    }

    private static func convertTo16kHzMonoPcm16(
        buffer: AVAudioPCMBuffer,
        converter: AVAudioConverter,
        targetFormat: AVAudioFormat
    ) -> Data? {
        let ratio = targetFormat.sampleRate / max(1.0, buffer.format.sampleRate)
        let capacity = AVAudioFrameCount(ceil(Double(buffer.frameLength) * ratio)) + 16
        guard let outputBuffer = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: capacity) else {
            return nil
        }

        var error: NSError?
        var inputConsumed = false
        let status = converter.convert(to: outputBuffer, error: &error) { _, outStatus in
            if inputConsumed {
                outStatus.pointee = .noDataNow
                return nil
            }
            inputConsumed = true
            outStatus.pointee = .haveData
            return buffer
        }

        guard status != .error, error == nil, outputBuffer.frameLength > 0,
              let int16Ptr = outputBuffer.int16ChannelData?[0] else {
            return nil
        }
        let byteCount = Int(outputBuffer.frameLength) * 2
        return Data(bytes: int16Ptr, count: byteCount)
    }
}
#endif
