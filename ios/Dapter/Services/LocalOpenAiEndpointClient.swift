//
//  LocalOpenAiEndpointClient.swift
//  Dapter (iOS - Liquid Glass)
//
//  Optional OpenAI-compatible local HTTP client (MLX / Ollama / llama.cpp)
//  supporting /v1/models health checks, raw byte-level SSE streaming,
//  non-streaming JSON fallback, optional Bearer token, and <think> stripping.
//

import Foundation

public final class LocalOpenAiEndpointClient: @unchecked Sendable {
    private let session: URLSession

    public init(session: URLSession = .shared) {
        self.session = session
    }

    // MARK: - Endpoint Normalization & Validation

    public static func validateAndNormalizeBaseUrl(_ rawUrl: String) throws -> URL {
        let trimmed = rawUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let parsed = URL(string: trimmed),
              let scheme = parsed.scheme?.lowercased(),
              (scheme == "http" || scheme == "https"),
              let host = parsed.host,
              !host.isEmpty else {
            throw CloudAiError.invalidEndpoint(
                trimmed.isEmpty ? "Endpoint URL is empty." : "Invalid endpoint URL: \(trimmed)"
            )
        }

        var normalized = trimmed
        while normalized.hasSuffix("/") {
            normalized.removeLast()
        }
        if normalized.lowercased().hasSuffix("/v1") {
            normalized = String(normalized.dropLast(3))
        }
        guard let finalUrl = URL(string: normalized) else {
            throw CloudAiError.invalidEndpoint("Invalid endpoint URL: \(trimmed)")
        }
        return finalUrl
    }

    public static func chatCompletionsEndpoint(baseUrl: String) throws -> URL {
        let base = try validateAndNormalizeBaseUrl(baseUrl)
        return base.appendingPathComponent("v1").appendingPathComponent("chat").appendingPathComponent("completions")
    }

    public static func modelsEndpoint(baseUrl: String) throws -> URL {
        let base = try validateAndNormalizeBaseUrl(baseUrl)
        return base.appendingPathComponent("v1").appendingPathComponent("models")
    }

    // MARK: - Health Check (/v1/models)

    public func testConnection(
        baseUrl: String,
        bearerToken: String? = nil,
        language: AppLanguage = .ru
    ) async -> Result<[String], CloudAiError> {
        do {
            let url = try Self.modelsEndpoint(baseUrl: baseUrl)
            var request = URLRequest(url: url)
            request.httpMethod = "GET"
            request.timeoutInterval = 10
            if let token = resolvedToken(explicit: bearerToken) {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }

            let (data, response) = try await session.data(for: request)
            guard let http = response as? HTTPURLResponse else {
                return .failure(.networkError("Invalid HTTP response"))
            }
            guard (200...299).contains(http.statusCode) else {
                let raw = String(data: data, encoding: .utf8) ?? ""
                return .failure(.httpError(
                    code: http.statusCode,
                    message: GoogleHydrogenClient.formatHttpError(
                        code: http.statusCode,
                        rawBody: raw,
                        language: language,
                        modelDisplayName: "Local Server"
                    )
                ))
            }

            let models = Self.parseModelsList(from: data)
            return .success(models)
        } catch let err as CloudAiError {
            return .failure(err)
        } catch {
            return .failure(.networkError(error.localizedDescription))
        }
    }

    // MARK: - Request Builder

    public func buildChatCompletionBody(
        model: String,
        systemPrompt: String,
        history: [CloudAiChatTurn],
        userMessage: String,
        stream: Bool = true
    ) throws -> Data {
        var messages: [[String: Any]] = []
        let cleanSystem = systemPrompt.trimmingCharacters(in: .whitespacesAndNewlines)
        if !cleanSystem.isEmpty {
            messages.append(["role": "system", "content": cleanSystem])
        }

        for turn in history {
            let text = turn.text.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !text.isEmpty else { continue }
            let role = turn.role == .user ? "user" : (turn.role == .system ? "system" : "assistant")
            messages.append(["role": role, "content": text])
        }

        let cleanUser = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        if !cleanUser.isEmpty {
            messages.append(["role": "user", "content": cleanUser])
        }

        let effectiveModel = model.trimmingCharacters(in: .whitespacesAndNewlines)
        let payload: [String: Any] = [
            "model": effectiveModel.isEmpty ? "default" : effectiveModel,
            "messages": messages,
            "stream": stream
        ]
        return try JSONSerialization.data(withJSONObject: payload, options: [.sortedKeys])
    }

    // MARK: - Streaming Chat Completions

    public func streamChatCompletion(
        baseUrl: String,
        model: String,
        bearerToken: String? = nil,
        systemPrompt: String,
        history: [CloudAiChatTurn] = [],
        userMessage: String,
        language: AppLanguage = .ru
    ) -> AsyncThrowingStream<String, Error> {
        let resolvedBearer = resolvedToken(explicit: bearerToken)

        return AsyncThrowingStream { continuation in
            let task = Task {
                do {
                    let url = try Self.chatCompletionsEndpoint(baseUrl: baseUrl)
                    let body = try buildChatCompletionBody(
                        model: model,
                        systemPrompt: systemPrompt,
                        history: history,
                        userMessage: userMessage,
                        stream: true
                    )

                    var request = URLRequest(url: url)
                    request.httpMethod = "POST"
                    request.timeoutInterval = 90
                    request.httpBody = body
                    request.setValue("application/json; charset=UTF-8", forHTTPHeaderField: "Content-Type")
                    request.setValue("text/event-stream", forHTTPHeaderField: "Accept")
                    if let token = resolvedBearer {
                        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
                    }

                    let (asyncBytes, response) = try await session.bytes(for: request)
                    try Task.checkCancellation()

                    guard let http = response as? HTTPURLResponse else {
                        throw CloudAiError.networkError("Invalid HTTP response")
                    }

                    if !(200...299).contains(http.statusCode) {
                        var errorData = Data()
                        for try await byte in asyncBytes {
                            try Task.checkCancellation()
                            errorData.append(byte)
                            if errorData.count >= 65_536 { break }
                        }
                        let rawBody = String(data: errorData, encoding: .utf8) ?? ""
                        throw CloudAiError.httpError(
                            code: http.statusCode,
                            message: GoogleHydrogenClient.formatHttpError(
                                code: http.statusCode,
                                rawBody: rawBody,
                                language: language,
                                modelDisplayName: "Local Server"
                            )
                        )
                    }

                    let contentType = http.value(forHTTPHeaderField: "Content-Type")?.lowercased() ?? ""
                    if contentType.contains("application/json") && !contentType.contains("text/event-stream") {
                        var fullData = Data()
                        for try await byte in asyncBytes {
                            try Task.checkCancellation()
                            fullData.append(byte)
                        }
                        if let text = Self.extractNonStreamingContent(from: fullData) {
                            let cleaned = Self.stripThinkBlocks(from: text)
                            if !cleaned.isEmpty {
                                continuation.yield(cleaned)
                            }
                        }
                        continuation.finish()
                        return
                    }

                    var stripper = StreamingThinkBlockStripper()
                    for try await rawDelta in Self.parseSseByteSequence(asyncBytes) {
                        try Task.checkCancellation()
                        let visible = stripper.process(rawDelta)
                        if !visible.isEmpty {
                            continuation.yield(visible)
                        }
                    }
                    let tail = stripper.finish()
                    if !tail.isEmpty {
                        continuation.yield(tail)
                    }

                    continuation.finish()
                } catch is CancellationError {
                    continuation.finish(throwing: CloudAiError.cancelled)
                } catch let err as CloudAiError {
                    continuation.finish(throwing: err)
                } catch let urlErr as URLError where urlErr.code == .cancelled {
                    continuation.finish(throwing: CloudAiError.cancelled)
                } catch {
                    continuation.finish(throwing: CloudAiError.networkError(error.localizedDescription))
                }
            }

            continuation.onTermination = { @Sendable _ in
                task.cancel()
            }
        }
    }

    // MARK: - SSE & JSON Parsers + <think> Stripping

    public static func parseSseByteSequence<S: AsyncSequence>(
        _ sequence: S
    ) -> AsyncThrowingStream<String, Error> where S.Element == UInt8 {
        AsyncThrowingStream { continuation in
            let task = Task {
                var lineBytes: [UInt8] = []
                var dataBuffer = ""

                func flush() {
                    let trimmed = dataBuffer.trimmingCharacters(in: .whitespacesAndNewlines)
                    dataBuffer = ""
                    guard !trimmed.isEmpty, trimmed != "[DONE]" else { return }
                    if let delta = extractStreamDelta(fromJsonString: trimmed), !delta.isEmpty {
                        continuation.yield(delta)
                    }
                }

                func handleLine(_ line: String) {
                    let clean = line.hasSuffix("\r") ? String(line.dropLast()) : line
                    if clean.hasPrefix("data:") {
                        let payload = String(clean.dropFirst(5)).trimmingCharacters(in: .whitespaces)
                        if !dataBuffer.isEmpty, isCompleteJson(dataBuffer) {
                            flush()
                        }
                        dataBuffer = dataBuffer.isEmpty ? payload : (dataBuffer + "\n" + payload)
                    } else if clean.trimmingCharacters(in: .whitespaces).isEmpty {
                        if !dataBuffer.isEmpty {
                            flush()
                        }
                    }
                }

                do {
                    for try await byte in sequence {
                        try Task.checkCancellation()
                        if byte == 0x0A {
                            let line = String(bytes: lineBytes, encoding: .utf8) ?? ""
                            lineBytes.removeAll(keepingCapacity: true)
                            handleLine(line)
                        } else {
                            lineBytes.append(byte)
                        }
                    }
                    if !lineBytes.isEmpty {
                        let line = String(bytes: lineBytes, encoding: .utf8) ?? ""
                        handleLine(line)
                    }
                    if !dataBuffer.isEmpty {
                        flush()
                    }
                    continuation.finish()
                } catch is CancellationError {
                    continuation.finish(throwing: CloudAiError.cancelled)
                } catch {
                    continuation.finish(throwing: error)
                }
            }

            continuation.onTermination = { @Sendable _ in
                task.cancel()
            }
        }
    }

    public static func parseOpenAiSseData(_ data: Data) -> [String] {
        var lineBytes: [UInt8] = []
        var dataBuffer = ""
        var rawDeltas: [String] = []

        func flush() {
            let trimmed = dataBuffer.trimmingCharacters(in: .whitespacesAndNewlines)
            dataBuffer = ""
            guard !trimmed.isEmpty, trimmed != "[DONE]" else { return }
            if let delta = extractStreamDelta(fromJsonString: trimmed), !delta.isEmpty {
                rawDeltas.append(delta)
            }
        }

        func handleLine(_ line: String) {
            let clean = line.hasSuffix("\r") ? String(line.dropLast()) : line
            if clean.hasPrefix("data:") {
                let payload = String(clean.dropFirst(5)).trimmingCharacters(in: .whitespaces)
                if !dataBuffer.isEmpty, isCompleteJson(dataBuffer) {
                    flush()
                }
                dataBuffer = dataBuffer.isEmpty ? payload : (dataBuffer + "\n" + payload)
            } else if clean.trimmingCharacters(in: .whitespaces).isEmpty {
                if !dataBuffer.isEmpty {
                    flush()
                }
            }
        }

        for byte in data {
            if byte == 0x0A {
                let line = String(bytes: lineBytes, encoding: .utf8) ?? ""
                lineBytes.removeAll(keepingCapacity: true)
                handleLine(line)
            } else {
                lineBytes.append(byte)
            }
        }
        if !lineBytes.isEmpty {
            let line = String(bytes: lineBytes, encoding: .utf8) ?? ""
            handleLine(line)
        }
        if !dataBuffer.isEmpty {
            flush()
        }

        var stripper = StreamingThinkBlockStripper()
        var visibleChunks: [String] = []
        for delta in rawDeltas {
            let visible = stripper.process(delta)
            if !visible.isEmpty {
                visibleChunks.append(visible)
            }
        }
        let tail = stripper.finish()
        if !tail.isEmpty {
            visibleChunks.append(tail)
        }
        return visibleChunks
    }

    public static func extractStreamDelta(fromJsonString jsonString: String) -> String? {
        guard let data = jsonString.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let choices = root["choices"] as? [[String: Any]],
              let first = choices.first else {
            return nil
        }
        if let delta = first["delta"] as? [String: Any],
           let content = delta["content"] as? String {
            return content
        }
        if let message = first["message"] as? [String: Any],
           let content = message["content"] as? String {
            return content
        }
        return nil
    }

    public static func extractNonStreamingContent(from data: Data) -> String? {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let choices = root["choices"] as? [[String: Any]],
              let first = choices.first,
              let message = first["message"] as? [String: Any],
              let content = message["content"] as? String else {
            return nil
        }
        return content
    }

    public static func parseModelsList(from data: Data) -> [String] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        if let items = root["data"] as? [[String: Any]] {
            return items.compactMap { $0["id"] as? String }.filter { !$0.isEmpty }
        }
        if let models = root["models"] as? [[String: Any]] {
            return models.compactMap { ($0["id"] as? String) ?? ($0["name"] as? String) }.filter { !$0.isEmpty }
        }
        return []
    }

    public static func stripThinkBlocks(from text: String) -> String {
        guard !text.isEmpty else { return "" }
        let pattern = #"(?is)<think>.*?</think>"#
        let stripped = text.replacingOccurrences(of: pattern, with: "", options: .regularExpression)
        if let openRange = stripped.range(of: "<think>", options: .caseInsensitive) {
            return String(stripped[..<openRange.lowerBound]).trimmingCharacters(in: .whitespacesAndNewlines)
        }
        return stripped.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func isCompleteJson(_ text: String) -> Bool {
        guard let data = text.data(using: .utf8) else { return false }
        return (try? JSONSerialization.jsonObject(with: data)) != nil
    }

    private func resolvedToken(explicit: String?) -> String? {
        if let explicit {
            let trimmed = explicit.trimmingCharacters(in: .whitespacesAndNewlines)
            return trimmed.isEmpty ? nil : trimmed
        }
        return SecurityService.shared.readAiSecret(account: SecurityService.aiLocalEndpointTokenAccount)
    }
}

// MARK: - Streaming <think> Block Stripper
private struct StreamingThinkBlockStripper {
    private var insideThink = false
    private var buffer = ""

    mutating func process(_ chunk: String) -> String {
        buffer += chunk
        var output = ""

        while !buffer.isEmpty {
            if insideThink {
                if let closeRange = buffer.range(of: "</think>", options: .caseInsensitive) {
                    buffer = String(buffer[closeRange.upperBound...])
                    insideThink = false
                } else {
                    // Keep only possible partial "</think>" suffix (up to 7 chars)
                    if buffer.count > 7 {
                        buffer = String(buffer.suffix(7))
                    }
                    break
                }
            } else {
                if let openRange = buffer.range(of: "<think>", options: .caseInsensitive) {
                    output += String(buffer[..<openRange.lowerBound])
                    buffer = String(buffer[openRange.upperBound...])
                    insideThink = true
                } else {
                    // Hold back trailing '<' prefix if it could be start of "<think>"
                    if let lastLt = buffer.lastIndex(of: "<") {
                        let tail = String(buffer[lastLt...]).lowercased()
                        if "<think>".hasPrefix(tail) && tail.count < 7 {
                            output += String(buffer[..<lastLt])
                            buffer = String(buffer[lastLt...])
                            break
                        }
                    }
                    output += buffer
                    buffer = ""
                }
            }
        }
        return output
    }

    mutating func finish() -> String {
        defer { buffer = "" }
        if insideThink {
            return ""
        }
        return buffer
    }
}
