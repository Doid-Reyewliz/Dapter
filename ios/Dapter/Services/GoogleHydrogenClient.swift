//
//  GoogleHydrogenClient.swift
//  Dapter (iOS - Liquid Glass)
//
//  Gemini REST API streaming & non-streaming client for Cloud Google AI models
//  (Hydrogen, Neon, Helium). Uses thinkingConfig.thinkingLevel, raw UInt8 SSE
//  parsing, Vision inlineData, optional function declarations, and thought filtering.
//

import Foundation

// MARK: - Cloud AI Errors & Types
public enum CloudAiError: Error, LocalizedError, Equatable, Sendable {
    case missingApiKey(modelName: String, message: String)
    case invalidEndpoint(String)
    case httpError(code: Int, message: String)
    case cancelled
    case emptyResponse
    case networkError(String)

    public var errorDescription: String? {
        switch self {
        case .missingApiKey(_, let message): return message
        case .invalidEndpoint(let message): return message
        case .httpError(_, let message): return message
        case .cancelled: return "Request cancelled."
        case .emptyResponse: return "Model returned an empty response."
        case .networkError(let message): return message
        }
    }
}

public struct CloudAiInlineData: Codable, Hashable, Sendable {
    public var mimeType: String
    public var dataBase64: String

    public init(mimeType: String, dataBase64: String) {
        self.mimeType = mimeType
        self.dataBase64 = dataBase64
    }

    public init(mimeType: String, data: Data) {
        self.mimeType = mimeType
        self.dataBase64 = data.base64EncodedString()
    }
}

public struct CloudAiFunctionCall: Codable, Hashable, Sendable {
    public var name: String
    public var argumentsJson: String

    public init(name: String, argumentsJson: String = "{}") {
        self.name = name
        self.argumentsJson = argumentsJson
    }

    public var argumentsDictionary: [String: Any] {
        guard let data = argumentsJson.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return [:]
        }
        return obj
    }
}

public struct CloudAiFunctionResponse: Codable, Hashable, Sendable {
    public var name: String
    public var responseJson: String

    public init(name: String, responseJson: String) {
        self.name = name
        self.responseJson = responseJson
    }
}

public struct CloudAiChatTurn: Codable, Hashable, Sendable {
    public var role: ChatMessageRole
    public var text: String
    public var attachments: [CloudAiInlineData]
    public var functionCalls: [CloudAiFunctionCall]
    public var functionResponses: [CloudAiFunctionResponse]

    public var functionCall: CloudAiFunctionCall? {
        get { functionCalls.first }
        set { functionCalls = newValue.map { [$0] } ?? [] }
    }

    public var functionResponse: CloudAiFunctionResponse? {
        get { functionResponses.first }
        set { functionResponses = newValue.map { [$0] } ?? [] }
    }

    public init(
        role: ChatMessageRole,
        text: String,
        attachments: [CloudAiInlineData] = [],
        functionCall: CloudAiFunctionCall? = nil,
        functionResponse: CloudAiFunctionResponse? = nil,
        functionCalls: [CloudAiFunctionCall] = [],
        functionResponses: [CloudAiFunctionResponse] = []
    ) {
        self.role = role
        self.text = text
        self.attachments = attachments
        if !functionCalls.isEmpty {
            self.functionCalls = functionCalls
        } else if let functionCall {
            self.functionCalls = [functionCall]
        } else {
            self.functionCalls = []
        }
        if !functionResponses.isEmpty {
            self.functionResponses = functionResponses
        } else if let functionResponse {
            self.functionResponses = [functionResponse]
        } else {
            self.functionResponses = []
        }
    }
}

public struct CloudAiFunctionDeclaration: Codable, Hashable, Sendable {
    public var name: String
    public var description: String
    public var parametersSchemaJson: String

    public init(name: String, description: String, parametersSchemaJson: String) {
        self.name = name
        self.description = description
        self.parametersSchemaJson = parametersSchemaJson
    }
}

public enum CloudAiStreamEvent: Equatable, Sendable {
    case thinking
    case textDelta(String)
    case functionCall(CloudAiFunctionCall)
}

public struct CloudAiEventStream: AsyncSequence, @unchecked Sendable {
    public typealias Element = CloudAiStreamEvent

    private let base: AsyncThrowingStream<CloudAiStreamEvent, Error>

    public init(_ base: AsyncThrowingStream<CloudAiStreamEvent, Error>) {
        self.base = base
    }

    public func makeAsyncIterator() -> AsyncIterator {
        AsyncIterator(iterator: base.makeAsyncIterator())
    }

    public struct AsyncIterator: AsyncIteratorProtocol {
        private var iterator: AsyncThrowingStream<CloudAiStreamEvent, Error>.AsyncIterator

        init(iterator: AsyncThrowingStream<CloudAiStreamEvent, Error>.AsyncIterator) {
            self.iterator = iterator
        }

        public mutating func next() async throws -> CloudAiStreamEvent? {
            if Task.isCancelled {
                throw CloudAiError.cancelled
            }
            let value = try await iterator.next()
            if Task.isCancelled {
                throw CloudAiError.cancelled
            }
            return value
        }
    }
}

public struct CloudAiGenerateResult: Equatable, Sendable {
    public var text: String
    public var functionCalls: [CloudAiFunctionCall]
    public var sawThinking: Bool

    public init(
        text: String,
        functionCalls: [CloudAiFunctionCall] = [],
        sawThinking: Bool = false
    ) {
        self.text = text
        self.functionCalls = functionCalls
        self.sawThinking = sawThinking
    }
}

// MARK: - Google Hydrogen Client
public final class GoogleHydrogenClient: @unchecked Sendable {
    public static let modelIdHydrogen = "gemini-4-hydrogen"
    public static let modelIdNeon = "gemini-4-neon"
    public static let modelIdHelium = "gemini-4-helium"
    public static let defaultBaseUrl = "https://generativelanguage.googleapis.com"
    public static let defaultThinkingLevel = "medium"

    private let baseUrl: String
    private let defaultModelId: String
    private let session: URLSession

    public init(
        baseUrl: String = GoogleHydrogenClient.defaultBaseUrl,
        defaultModelId: String = GoogleHydrogenClient.modelIdHydrogen,
        session: URLSession = .shared
    ) {
        self.baseUrl = baseUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        self.defaultModelId = defaultModelId
        self.session = session
    }

    // MARK: - Endpoints

    public func streamEndpoint(modelId: String? = nil) throws -> URL {
        let resolvedModel = CloudGoogleAiModel.sanitizedModelId(modelId ?? defaultModelId)
        let urlString = "\(baseUrl)/v1beta/models/\(resolvedModel):streamGenerateContent?alt=sse"
        guard let url = URL(string: urlString) else {
            throw CloudAiError.invalidEndpoint(urlString)
        }
        return url
    }

    public func generateEndpoint(modelId: String? = nil) throws -> URL {
        let resolvedModel = CloudGoogleAiModel.sanitizedModelId(modelId ?? defaultModelId)
        let urlString = "\(baseUrl)/v1beta/models/\(resolvedModel):generateContent"
        guard let url = URL(string: urlString) else {
            throw CloudAiError.invalidEndpoint(urlString)
        }
        return url
    }

    // MARK: - Request Building

    public func buildRequestPayload(
        systemPrompt: String,
        history: [CloudAiChatTurn],
        userMessage: String,
        attachments: [CloudAiInlineData] = [],
        thinkingLevel: String = GoogleHydrogenClient.defaultThinkingLevel,
        functionDeclarations: [CloudAiFunctionDeclaration] = []
    ) -> [String: Any] {
        var contents: [[String: Any]] = []

        for turn in history {
            var parts: [[String: Any]] = []
            let cleanText = turn.text.trimmingCharacters(in: .whitespacesAndNewlines)
            if !cleanText.isEmpty {
                parts.append(["text": cleanText])
            }
            for att in turn.attachments where !att.dataBase64.isEmpty {
                parts.append([
                    "inlineData": [
                        "mimeType": att.mimeType,
                        "data": att.dataBase64
                    ]
                ])
            }
            for call in turn.functionCalls {
                let argsObj = (call.argumentsJson.data(using: .utf8).flatMap {
                    try? JSONSerialization.jsonObject(with: $0) as? [String: Any]
                }) ?? [:]
                parts.append([
                    "functionCall": [
                        "name": call.name,
                        "args": argsObj
                    ]
                ])
            }
            for fnResp in turn.functionResponses {
                let respObj = (fnResp.responseJson.data(using: .utf8).flatMap {
                    try? JSONSerialization.jsonObject(with: $0) as? [String: Any]
                }) ?? ["result": fnResp.responseJson]
                parts.append([
                    "functionResponse": [
                        "name": fnResp.name,
                        "response": respObj
                    ]
                ])
            }
            guard !parts.isEmpty else { continue }
            let role: String
            if !turn.functionResponses.isEmpty {
                role = "user"
            } else {
                role = turn.role == .user ? "user" : "model"
            }
            contents.append(["role": role, "parts": parts])
        }

        let trimmedUser = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        var userParts: [[String: Any]] = []
        if !trimmedUser.isEmpty {
            userParts.append(["text": trimmedUser])
        }
        for att in attachments where !att.dataBase64.isEmpty {
            userParts.append([
                "inlineData": [
                    "mimeType": att.mimeType,
                    "data": att.dataBase64
                ]
            ])
        }
        if !userParts.isEmpty {
            contents.append(["role": "user", "parts": userParts])
        }

        let normalizedThinking = thinkingLevel.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let safeThinkingLevel: String
        switch normalizedThinking {
        case "low", "medium", "high", "xhigh":
            safeThinkingLevel = normalizedThinking
        default:
            safeThinkingLevel = Self.defaultThinkingLevel
        }

        var payload: [String: Any] = [
            "contents": contents,
            "generationConfig": [
                "thinkingConfig": [
                    "thinkingLevel": safeThinkingLevel
                ]
            ]
        ]

        let cleanSystem = systemPrompt.trimmingCharacters(in: .whitespacesAndNewlines)
        if !cleanSystem.isEmpty {
            payload["systemInstruction"] = [
                "parts": [["text": cleanSystem]]
            ]
        }

        if !functionDeclarations.isEmpty {
            let decls: [[String: Any]] = functionDeclarations.map { decl in
                let paramsObj = (decl.parametersSchemaJson.data(using: .utf8).flatMap {
                    try? JSONSerialization.jsonObject(with: $0) as? [String: Any]
                }) ?? ["type": "object", "properties": [:]]
                return [
                    "name": decl.name,
                    "description": decl.description,
                    "parameters": paramsObj
                ]
            }
            payload["tools"] = [["functionDeclarations": decls]]
        }

        return payload
    }

    public func buildRequestData(
        systemPrompt: String,
        history: [CloudAiChatTurn],
        userMessage: String,
        attachments: [CloudAiInlineData] = [],
        thinkingLevel: String = GoogleHydrogenClient.defaultThinkingLevel,
        functionDeclarations: [CloudAiFunctionDeclaration] = []
    ) throws -> Data {
        let payload = buildRequestPayload(
            systemPrompt: systemPrompt,
            history: history,
            userMessage: userMessage,
            attachments: attachments,
            thinkingLevel: thinkingLevel,
            functionDeclarations: functionDeclarations
        )
        return try JSONSerialization.data(withJSONObject: payload, options: [.sortedKeys])
    }

    public func makeURLRequest(
        url: URL,
        apiKey: String,
        bodyData: Data,
        acceptEventStream: Bool
    ) -> URLRequest {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = acceptEventStream ? 90 : 25
        request.httpBody = bodyData
        request.setValue("application/json; charset=UTF-8", forHTTPHeaderField: "Content-Type")
        request.setValue(apiKey.trimmingCharacters(in: .whitespacesAndNewlines), forHTTPHeaderField: "x-goog-api-key")
        if acceptEventStream {
            request.setValue("text/event-stream", forHTTPHeaderField: "Accept")
        }
        return request
    }

    // MARK: - Streaming SSE

    public func streamResponse(
        apiKey: String,
        systemPrompt: String,
        history: [CloudAiChatTurn] = [],
        userMessage: String,
        attachments: [CloudAiInlineData] = [],
        thinkingLevel: String = GoogleHydrogenClient.defaultThinkingLevel,
        functionDeclarations: [CloudAiFunctionDeclaration] = [],
        language: AppLanguage = .ru,
        modelId: String? = nil
    ) -> CloudAiEventStream {
        let selectedModel = CloudGoogleAiModel.fromKey(modelId ?? defaultModelId)
        let effectiveModelId = CloudGoogleAiModel.sanitizedModelId(modelId ?? defaultModelId)
        let cleanKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)

        let stream = AsyncThrowingStream<CloudAiStreamEvent, Error> { continuation in
            let task = Task {
                do {
                    guard !cleanKey.isEmpty else {
                        throw CloudAiError.missingApiKey(
                            modelName: selectedModel.fullDisplayName,
                            message: Self.missingApiKeyError(language: language, modelDisplayName: selectedModel.fullDisplayName)
                        )
                    }

                    let url = try streamEndpoint(modelId: effectiveModelId)
                    let bodyData = try buildRequestData(
                        systemPrompt: systemPrompt,
                        history: history,
                        userMessage: userMessage,
                        attachments: attachments,
                        thinkingLevel: thinkingLevel,
                        functionDeclarations: functionDeclarations
                    )
                    let request = makeURLRequest(url: url, apiKey: cleanKey, bodyData: bodyData, acceptEventStream: true)

                    let (asyncBytes, response) = try await session.bytes(for: request)
                    try Task.checkCancellation()

                    guard let httpResponse = response as? HTTPURLResponse else {
                        throw CloudAiError.networkError("Invalid HTTP response")
                    }

                    if !(200...299).contains(httpResponse.statusCode) {
                        var errorData = Data()
                        for try await byte in asyncBytes {
                            try Task.checkCancellation()
                            errorData.append(byte)
                            if errorData.count >= 65_536 { break }
                        }
                        let rawBody = String(data: errorData, encoding: .utf8) ?? ""
                        throw CloudAiError.httpError(
                            code: httpResponse.statusCode,
                            message: Self.formatHttpError(
                                code: httpResponse.statusCode,
                                rawBody: rawBody,
                                language: language,
                                modelDisplayName: selectedModel.fullDisplayName
                            )
                        )
                    }

                    for try await event in Self.parseSseByteSequence(asyncBytes) {
                        try Task.checkCancellation()
                        continuation.yield(event)
                    }

                    continuation.finish()
                } catch is CancellationError {
                    continuation.finish(throwing: CloudAiError.cancelled)
                } catch let err as CloudAiError {
                    continuation.finish(throwing: err)
                } catch let urlErr as URLError where urlErr.code == .cancelled {
                    continuation.finish(throwing: CloudAiError.cancelled)
                } catch {
                    continuation.finish(throwing: CloudAiError.networkError(Self.formatNetworkError(error, language: language)))
                }
            }

            continuation.onTermination = { @Sendable _ in
                task.cancel()
            }
        }
        return CloudAiEventStream(stream)
    }

    // MARK: - Non-Streaming Generate & Connection Test

    public func generateContent(
        apiKey: String,
        systemPrompt: String,
        history: [CloudAiChatTurn] = [],
        userMessage: String,
        attachments: [CloudAiInlineData] = [],
        thinkingLevel: String = GoogleHydrogenClient.defaultThinkingLevel,
        functionDeclarations: [CloudAiFunctionDeclaration] = [],
        language: AppLanguage = .ru,
        modelId: String? = nil
    ) async throws -> CloudAiGenerateResult {
        let selectedModel = CloudGoogleAiModel.fromKey(modelId ?? defaultModelId)
        let effectiveModelId = CloudGoogleAiModel.sanitizedModelId(modelId ?? defaultModelId)
        let cleanKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)

        guard !cleanKey.isEmpty else {
            throw CloudAiError.missingApiKey(
                modelName: selectedModel.fullDisplayName,
                message: Self.missingApiKeyError(language: language, modelDisplayName: selectedModel.fullDisplayName)
            )
        }

        let url = try generateEndpoint(modelId: effectiveModelId)
        let bodyData = try buildRequestData(
            systemPrompt: systemPrompt,
            history: history,
            userMessage: userMessage,
            attachments: attachments,
            thinkingLevel: thinkingLevel,
            functionDeclarations: functionDeclarations
        )
        let request = makeURLRequest(url: url, apiKey: cleanKey, bodyData: bodyData, acceptEventStream: false)

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch is CancellationError {
            throw CloudAiError.cancelled
        } catch let urlErr as URLError where urlErr.code == .cancelled {
            throw CloudAiError.cancelled
        } catch {
            throw CloudAiError.networkError(Self.formatNetworkError(error, language: language))
        }

        guard let http = response as? HTTPURLResponse else {
            throw CloudAiError.networkError("Invalid HTTP response")
        }

        guard (200...299).contains(http.statusCode) else {
            let rawBody = String(data: data, encoding: .utf8) ?? ""
            throw CloudAiError.httpError(
                code: http.statusCode,
                message: Self.formatHttpError(
                    code: http.statusCode,
                    rawBody: rawBody,
                    language: language,
                    modelDisplayName: selectedModel.fullDisplayName
                )
            )
        }

        let jsonStr = String(data: data, encoding: .utf8) ?? ""
        let events = Self.extractEvents(fromJsonString: jsonStr)
        var text = ""
        var calls: [CloudAiFunctionCall] = []
        var sawThinking = false
        for event in events {
            switch event {
            case .thinking:
                sawThinking = true
            case .textDelta(let delta):
                text += delta
            case .functionCall(let call):
                calls.append(call)
            }
        }
        return CloudAiGenerateResult(text: text, functionCalls: calls, sawThinking: sawThinking)
    }

    public func testConnection(
        apiKey: String,
        language: AppLanguage = .ru,
        modelId: String? = nil
    ) async -> Result<String, CloudAiError> {
        let selectedModel = CloudGoogleAiModel.fromKey(modelId ?? defaultModelId)
        do {
            _ = try await generateContent(
                apiKey: apiKey,
                systemPrompt: "Reply with OK.",
                history: [],
                userMessage: "ping",
                thinkingLevel: "low",
                language: language,
                modelId: selectedModel.modelId
            )
            let okText: String
            switch language {
            case .kk: okText = "\(selectedModel.fullDisplayName) сәтті қосылды"
            case .en: okText = "\(selectedModel.fullDisplayName) connected successfully"
            case .ru: okText = "\(selectedModel.fullDisplayName) успешно подключён"
            }
            return .success(okText)
        } catch let err as CloudAiError {
            return .failure(err)
        } catch {
            return .failure(.networkError(Self.formatNetworkError(error, language: language)))
        }
    }

    // MARK: - Raw Byte-Level SSE Parser (Does NOT Skip Empty Lines)

    /// Parses raw SSE byte stream splitting strictly on `0x0A` (`\n`) so empty `\n\n` delimiters are preserved.
    public static func parseSseByteSequence<S: AsyncSequence>(
        _ sequence: S
    ) -> AsyncThrowingStream<CloudAiStreamEvent, Error> where S.Element == UInt8 {
        AsyncThrowingStream { continuation in
            let task = Task {
                var currentLineBytes: [UInt8] = []
                var dataBuffer = ""

                func flushDataBuffer() {
                    let trimmed = dataBuffer.trimmingCharacters(in: .whitespacesAndNewlines)
                    dataBuffer = ""
                    guard !trimmed.isEmpty, trimmed != "[DONE]" else { return }
                    for event in extractEvents(fromJsonString: trimmed) {
                        continuation.yield(event)
                    }
                }

                func processLine(_ line: String) {
                    let cleanLine = line.hasSuffix("\r") ? String(line.dropLast()) : line
                    if cleanLine.hasPrefix("data:") {
                        let payload = String(cleanLine.dropFirst(5)).trimmingCharacters(in: .whitespaces)
                        if !dataBuffer.isEmpty, isCompleteJsonObject(dataBuffer) {
                            flushDataBuffer()
                        }
                        if dataBuffer.isEmpty {
                            dataBuffer = payload
                        } else {
                            dataBuffer += "\n" + payload
                        }
                    } else if cleanLine.trimmingCharacters(in: .whitespaces).isEmpty {
                        if !dataBuffer.isEmpty {
                            flushDataBuffer()
                        }
                    }
                }

                do {
                    for try await byte in sequence {
                        try Task.checkCancellation()
                        if byte == 0x0A {
                            let line = String(bytes: currentLineBytes, encoding: .utf8) ?? ""
                            currentLineBytes.removeAll(keepingCapacity: true)
                            processLine(line)
                        } else {
                            currentLineBytes.append(byte)
                        }
                    }
                    if !currentLineBytes.isEmpty {
                        let line = String(bytes: currentLineBytes, encoding: .utf8) ?? ""
                        processLine(line)
                    }
                    if !dataBuffer.isEmpty {
                        flushDataBuffer()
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

    /// Synchronous helper for deterministic SSE chunk tests.
    public static func parseSseData(_ data: Data) -> [CloudAiStreamEvent] {
        var events: [CloudAiStreamEvent] = []
        var currentLineBytes: [UInt8] = []
        var dataBuffer = ""

        func flushDataBuffer() {
            let trimmed = dataBuffer.trimmingCharacters(in: .whitespacesAndNewlines)
            dataBuffer = ""
            guard !trimmed.isEmpty, trimmed != "[DONE]" else { return }
            events.append(contentsOf: extractEvents(fromJsonString: trimmed))
        }

        func processLine(_ line: String) {
            let cleanLine = line.hasSuffix("\r") ? String(line.dropLast()) : line
            if cleanLine.hasPrefix("data:") {
                let payload = String(cleanLine.dropFirst(5)).trimmingCharacters(in: .whitespaces)
                if !dataBuffer.isEmpty, isCompleteJsonObject(dataBuffer) {
                    flushDataBuffer()
                }
                if dataBuffer.isEmpty {
                    dataBuffer = payload
                } else {
                    dataBuffer += "\n" + payload
                }
            } else if cleanLine.trimmingCharacters(in: .whitespaces).isEmpty {
                if !dataBuffer.isEmpty {
                    flushDataBuffer()
                }
            }
        }

        for byte in data {
            if byte == 0x0A {
                let line = String(bytes: currentLineBytes, encoding: .utf8) ?? ""
                currentLineBytes.removeAll(keepingCapacity: true)
                processLine(line)
            } else {
                currentLineBytes.append(byte)
            }
        }
        if !currentLineBytes.isEmpty {
            let line = String(bytes: currentLineBytes, encoding: .utf8) ?? ""
            processLine(line)
        }
        if !dataBuffer.isEmpty {
            flushDataBuffer()
        }
        return events
    }

    /// Extracts text deltas (excluding `"thought": true` parts) and function calls from a Gemini candidate JSON chunk.
    public static func extractEvents(fromJsonString rawJson: String) -> [CloudAiStreamEvent] {
        guard let data = rawJson.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let candidates = root["candidates"] as? [[String: Any]],
              let firstCandidate = candidates.first,
              let content = firstCandidate["content"] as? [String: Any],
              let parts = content["parts"] as? [[String: Any]] else {
            return []
        }

        var results: [CloudAiStreamEvent] = []
        var textAccumulator = ""

        for part in parts {
            if let isThought = part["thought"] as? Bool, isThought {
                if !textAccumulator.isEmpty {
                    results.append(.textDelta(textAccumulator))
                    textAccumulator = ""
                }
                results.append(.thinking)
                continue
            }

            if let fnCall = part["functionCall"] as? [String: Any],
               let name = fnCall["name"] as? String,
               !name.isEmpty {
                if !textAccumulator.isEmpty {
                    results.append(.textDelta(textAccumulator))
                    textAccumulator = ""
                }
                let argsObj = fnCall["args"] as? [String: Any] ?? [:]
                let argsJson: String
                if let argsData = try? JSONSerialization.data(withJSONObject: argsObj, options: [.sortedKeys]),
                   let str = String(data: argsData, encoding: .utf8) {
                    argsJson = str
                } else {
                    argsJson = "{}"
                }
                results.append(.functionCall(CloudAiFunctionCall(name: name, argumentsJson: argsJson)))
                continue
            }

            if let text = part["text"] as? String, !text.isEmpty {
                textAccumulator += text
            }
        }

        if !textAccumulator.isEmpty {
            results.append(.textDelta(textAccumulator))
        }
        return results
    }

    private static func isCompleteJsonObject(_ candidate: String) -> Bool {
        guard let data = candidate.data(using: .utf8) else { return false }
        return (try? JSONSerialization.jsonObject(with: data)) != nil
    }

    // MARK: - Localized Error Helpers

    public static func formatHttpError(
        code: Int,
        rawBody: String,
        language: AppLanguage,
        modelDisplayName: String = CloudGoogleAiModel.hydrogen.fullDisplayName
    ) -> String {
        let apiMessage: String = {
            guard let data = rawBody.data(using: .utf8),
                  let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let errObj = json["error"] as? [String: Any],
                  let msg = errObj["message"] as? String else {
                return ""
            }
            return msg.trimmingCharacters(in: .whitespacesAndNewlines)
        }()

        switch code {
        case 401, 403:
            switch language {
            case .kk: return "\(modelDisplayName) API кілті жарамсыз (HTTP \(code)). Баптаулардан тексеріңіз."
            case .en: return "Invalid \(modelDisplayName) API key (HTTP \(code)). Check your key in Settings."
            case .ru: return "Неверный API-ключ \(modelDisplayName) (HTTP \(code)). Проверьте ключ в Настройках."
            }
        case 429:
            switch language {
            case .kk: return "\(modelDisplayName) сұраныс шегі асты (HTTP 429). Сәлден кейін қайталаңыз."
            case .en: return "\(modelDisplayName) rate limit reached (HTTP 429). Please try again shortly."
            case .ru: return "Превышен лимит запросов \(modelDisplayName) (HTTP 429). Попробуйте чуть позже."
            }
        default:
            if !apiMessage.isEmpty {
                return "\(modelDisplayName) (HTTP \(code)): \(apiMessage)"
            }
            switch language {
            case .kk: return "\(modelDisplayName) қатесі (HTTP \(code))."
            case .en: return "\(modelDisplayName) error (HTTP \(code))."
            case .ru: return "Ошибка \(modelDisplayName) (HTTP \(code))."
            }
        }
    }

    public static func missingApiKeyError(
        language: AppLanguage,
        modelDisplayName: String = CloudGoogleAiModel.hydrogen.fullDisplayName
    ) -> String {
        switch language {
        case .kk: return "\(modelDisplayName) үшін Баптауларда Google AI Studio API кілтін енгізіңіз."
        case .en: return "Enter your Google AI Studio API key in Settings to use \(modelDisplayName)."
        case .ru: return "Для работы \(modelDisplayName) укажите API-ключ Google AI Studio в Настройках."
        }
    }

    private static func formatNetworkError(_ error: Error, language: AppLanguage) -> String {
        let desc = error.localizedDescription
        switch language {
        case .kk: return "Желі қатесі: \(desc)"
        case .en: return "Network error: \(desc)"
        case .ru: return "Ошибка сети: \(desc)"
        }
    }
}
