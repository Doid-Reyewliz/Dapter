//
//  GoogleHydrogenClientTests.swift
//  DapterTests
//
//  XCTest suite for CloudGoogleAiModel, GoogleHydrogenClient (endpoints, request payload,
//  raw UInt8 SSE streaming, thought filtering, function calls, error JSON), and
//  LocalOpenAiEndpointClient (URL validation, request body, SSE parsing, <think> stripping).
//

import XCTest
@testable import Dapter

// MARK: - Deterministic Byte Stream Helper
private struct ChunkedByteSequence: AsyncSequence {
    typealias Element = UInt8

    let chunks: [Data]

    struct AsyncIterator: AsyncIteratorProtocol {
        let chunks: [Data]
        var chunkIndex = 0
        var byteIndex = 0

        mutating func next() async throws -> UInt8? {
            try Task.checkCancellation()
            while chunkIndex < chunks.count {
                let current = chunks[chunkIndex]
                if byteIndex < current.count {
                    let byte = current[current.index(current.startIndex, offsetBy: byteIndex)]
                    byteIndex += 1
                    return byte
                }
                chunkIndex += 1
                byteIndex = 0
            }
            return nil
        }
    }

    func makeAsyncIterator() -> AsyncIterator {
        AsyncIterator(chunks: chunks)
    }
}

// MARK: - Mock URLProtocol for Network-Free HTTP / SSE Verification
private final class MockAiURLProtocol: URLProtocol {
    private static let lock = NSLock()
    private static var requestHandler: ((URLRequest) throws -> (HTTPURLResponse, Data))?
    private static var streamHandler: ((URLRequest, URLProtocol, URLProtocolClient) -> Void)?

    static func setHandler(_ handler: ((URLRequest) throws -> (HTTPURLResponse, Data))?) {
        lock.lock()
        requestHandler = handler
        streamHandler = nil
        lock.unlock()
    }

    static func setStreamHandler(_ handler: ((URLRequest, URLProtocol, URLProtocolClient) -> Void)?) {
        lock.lock()
        requestHandler = nil
        streamHandler = handler
        lock.unlock()
    }

    private let stateLock = NSLock()
    private var isStopped = false

    override class func canInit(with request: URLRequest) -> Bool {
        true
    }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest {
        request
    }

    override func startLoading() {
        Self.lock.lock()
        let handler = Self.requestHandler
        let sHandler = Self.streamHandler
        Self.lock.unlock()

        if let sHandler, let client {
            sHandler(request, self, client)
            return
        }

        guard let handler else {
            client?.urlProtocol(self, didFailWithError: URLError(.badServerResponse))
            return
        }

        do {
            let (response, data) = try handler(request)
            client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
            if !data.isEmpty {
                client?.urlProtocol(self, didLoad: data)
            }
            client?.urlProtocolDidFinishLoading(self)
        } catch {
            client?.urlProtocol(self, didFailWithError: error)
        }
    }

    override func stopLoading() {
        stateLock.lock()
        let alreadyStopped = isStopped
        isStopped = true
        stateLock.unlock()
        if !alreadyStopped {
            client?.urlProtocol(self, didFailWithError: URLError(.cancelled))
        }
    }
}

final class GoogleHydrogenClientTests: XCTestCase {

    override func tearDown() {
        MockAiURLProtocol.setHandler(nil)
        super.tearDown()
    }

    private func makeMockSession() -> URLSession {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockAiURLProtocol.self]
        return URLSession(configuration: config)
    }

    // MARK: - CloudGoogleAiModel & Endpoints

    func testCloudGoogleAiModelIdsSanitizationAndEndpoints() throws {
        XCTAssertEqual(CloudGoogleAiModel.hydrogen.modelId, "gemini-4-hydrogen")
        XCTAssertEqual(CloudGoogleAiModel.neon.modelId, "gemini-4-neon")
        XCTAssertEqual(CloudGoogleAiModel.helium.modelId, "gemini-4-helium")

        XCTAssertEqual(CloudGoogleAiModel.hydrogen.fullDisplayName, "Google Hydrogen")
        XCTAssertEqual(CloudGoogleAiModel.neon.fullDisplayName, "Google Neon")
        XCTAssertEqual(CloudGoogleAiModel.helium.fullDisplayName, "Google Helium")

        XCTAssertEqual(CloudGoogleAiModel.hydrogen.maxOutputTokens, 2048)
        XCTAssertEqual(CloudGoogleAiModel.neon.maxOutputTokens, 4096)
        XCTAssertEqual(CloudGoogleAiModel.helium.maxOutputTokens, 4096)
        XCTAssertTrue(CloudGoogleAiModel.allCases.allSatisfy(\.supportsThinking))

        XCTAssertEqual(CloudGoogleAiModel.sanitizedModelId("gemini-4-hydrogen"), "gemini-4-hydrogen")
        XCTAssertEqual(CloudGoogleAiModel.sanitizedModelId("  GEMINI-4-NEON "), "gemini-4-neon")
        XCTAssertEqual(CloudGoogleAiModel.sanitizedModelId("gemini-4-helium"), "gemini-4-helium")
        XCTAssertEqual(CloudGoogleAiModel.sanitizedModelId("gpt-4o"), "gemini-4-hydrogen")
        XCTAssertEqual(CloudGoogleAiModel.sanitizedModelId(""), "gemini-4-hydrogen")

        let client = GoogleHydrogenClient(baseUrl: "https://generativelanguage.googleapis.com///")
        XCTAssertEqual(
            try client.streamEndpoint(modelId: CloudGoogleAiModel.hydrogen.modelId).absoluteString,
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:streamGenerateContent?alt=sse"
        )
        XCTAssertEqual(
            try client.generateEndpoint(modelId: CloudGoogleAiModel.neon.modelId).absoluteString,
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-neon:generateContent"
        )
        XCTAssertEqual(
            try client.streamEndpoint(modelId: "invalid-model").absoluteString,
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:streamGenerateContent?alt=sse"
        )
    }

    // MARK: - Request Payload Construction

    func testBuildRequestPayloadThinkingLevelsNoLegacyKeysVisionAndTools() throws {
        let client = GoogleHydrogenClient()

        for level in ["low", "medium", "high", "xhigh"] {
            let payload = client.buildRequestPayload(
                systemPrompt: "You are Dapy.",
                history: [],
                userMessage: "How much did I spend?",
                thinkingLevel: level
            )
            let genConfig = try XCTUnwrap(payload["generationConfig"] as? [String: Any])
            let thinkingConfig = try XCTUnwrap(genConfig["thinkingConfig"] as? [String: Any])
            XCTAssertEqual(thinkingConfig["thinkingLevel"] as? String, level)

            XCTAssertNil(thinkingConfig["thinkingBudget"], "Deprecated thinkingBudget must not be emitted")
            XCTAssertNil(genConfig["thinkingBudget"], "Deprecated thinkingBudget must not be emitted")
            XCTAssertNil(genConfig["temperature"], "Legacy temperature must not be emitted")
            XCTAssertNil(genConfig["maxOutputTokens"], "Legacy maxOutputTokens must not be emitted")
        }

        // Invalid thinkingLevel falls back to default "medium"
        let fallbackPayload = client.buildRequestPayload(
            systemPrompt: "   ",
            history: [],
            userMessage: "Ping",
            thinkingLevel: "ultra"
        )
        XCTAssertNil(fallbackPayload["systemInstruction"], "Blank system prompt should be omitted")
        let fallbackGen = try XCTUnwrap(fallbackPayload["generationConfig"] as? [String: Any])
        let fallbackThinking = try XCTUnwrap(fallbackGen["thinkingConfig"] as? [String: Any])
        XCTAssertEqual(fallbackThinking["thinkingLevel"] as? String, "medium")
        XCTAssertNil(fallbackPayload["tools"])

        // Vision inlineData + history + functionDeclarations
        let receiptBytes = Data([0xFF, 0xD8, 0xFF, 0xE0, 0x01, 0x02])
        let expectedBase64 = receiptBytes.base64EncodedString()
        let fnDecl = CloudAiFunctionDeclaration(
            name: "getAccountBalances",
            description: "Returns account balances",
            parametersSchemaJson: #"{"type":"object","properties":{"currency":{"type":"string"}}}"#
        )
        let historyTurn = CloudAiChatTurn(
            role: .user,
            text: "Previous receipt",
            attachments: [CloudAiInlineData(mimeType: "image/png", dataBase64: "AAAA")]
        )

        let fullPayload = client.buildRequestPayload(
            systemPrompt: "Finance assistant",
            history: [historyTurn],
            userMessage: "Parse this receipt",
            attachments: [CloudAiInlineData(mimeType: "image/jpeg", data: receiptBytes)],
            thinkingLevel: "high",
            functionDeclarations: [fnDecl]
        )

        let systemInstruction = try XCTUnwrap(fullPayload["systemInstruction"] as? [String: Any])
        let systemParts = try XCTUnwrap(systemInstruction["parts"] as? [[String: Any]])
        XCTAssertEqual(systemParts.first?["text"] as? String, "Finance assistant")

        let contents = try XCTUnwrap(fullPayload["contents"] as? [[String: Any]])
        XCTAssertEqual(contents.count, 2)

        let userTurn = contents[1]
        XCTAssertEqual(userTurn["role"] as? String, "user")
        let userParts = try XCTUnwrap(userTurn["parts"] as? [[String: Any]])
        XCTAssertEqual(userParts.count, 2)
        XCTAssertEqual(userParts[0]["text"] as? String, "Parse this receipt")
        let inlineData = try XCTUnwrap(userParts[1]["inlineData"] as? [String: Any])
        XCTAssertEqual(inlineData["mimeType"] as? String, "image/jpeg")
        XCTAssertEqual(inlineData["data"] as? String, expectedBase64)

        let tools = try XCTUnwrap(fullPayload["tools"] as? [[String: Any]])
        let declarations = try XCTUnwrap(tools.first?["functionDeclarations"] as? [[String: Any]])
        XCTAssertEqual(declarations.count, 1)
        XCTAssertEqual(declarations[0]["name"] as? String, "getAccountBalances")
        XCTAssertEqual(declarations[0]["description"] as? String, "Returns account balances")
        let params = try XCTUnwrap(declarations[0]["parameters"] as? [String: Any])
        XCTAssertEqual(params["type"] as? String, "object")

        // Verify JSON serialization succeeds and request headers are set
        let bodyData = try client.buildRequestData(
            systemPrompt: "Finance assistant",
            history: [historyTurn],
            userMessage: "Parse this receipt",
            attachments: [CloudAiInlineData(mimeType: "image/jpeg", data: receiptBytes)],
            thinkingLevel: "high",
            functionDeclarations: [fnDecl]
        )
        let url = try client.streamEndpoint()
        let request = client.makeURLRequest(url: url, apiKey: " test-key ", bodyData: bodyData, acceptEventStream: true)
        XCTAssertEqual(request.value(forHTTPHeaderField: "x-goog-api-key"), "test-key")
        XCTAssertEqual(request.value(forHTTPHeaderField: "Accept"), "text/event-stream")
        XCTAssertTrue(request.value(forHTTPHeaderField: "Content-Type")?.contains("application/json") == true)
    }

    func testBuildRequestPayloadMultiFunctionCallsAndResponsesTurn() throws {
        let client = GoogleHydrogenClient()

        let modelCallsTurn = CloudAiChatTurn(
            role: .assistant,
            text: "",
            functionCalls: [
                CloudAiFunctionCall(name: "getAccountBalances", argumentsJson: "{}"),
                CloudAiFunctionCall(name: "querySpending", argumentsJson: #"{"query":"Magnum","daysBack":30}"#)
            ]
        )
        let userResponsesTurn = CloudAiChatTurn(
            role: .user,
            text: "",
            functionResponses: [
                CloudAiFunctionResponse(name: "getAccountBalances", responseJson: #"{"totalBalanceKzt":600000}"#),
                CloudAiFunctionResponse(name: "querySpending", responseJson: #"{"totalKzt":45000,"matchCount":2}"#)
            ]
        )

        let payload = client.buildRequestPayload(
            systemPrompt: "Finance helper",
            history: [modelCallsTurn, userResponsesTurn],
            userMessage: ""
        )
        let contents = try XCTUnwrap(payload["contents"] as? [[String: Any]])
        XCTAssertEqual(contents.count, 2)

        // Turn 0: model with 2 functionCall parts
        XCTAssertEqual(contents[0]["role"] as? String, "model")
        let callParts = try XCTUnwrap(contents[0]["parts"] as? [[String: Any]])
        XCTAssertEqual(callParts.count, 2)
        let fc0 = try XCTUnwrap(callParts[0]["functionCall"] as? [String: Any])
        let fc1 = try XCTUnwrap(callParts[1]["functionCall"] as? [String: Any])
        XCTAssertEqual(fc0["name"] as? String, "getAccountBalances")
        XCTAssertEqual(fc1["name"] as? String, "querySpending")
        let fc1Args = try XCTUnwrap(fc1["args"] as? [String: Any])
        XCTAssertEqual(fc1Args["query"] as? String, "Magnum")
        XCTAssertEqual(fc1Args["daysBack"] as? Int, 30)

        // Turn 1: user with 2 functionResponse parts
        XCTAssertEqual(contents[1]["role"] as? String, "user")
        let respParts = try XCTUnwrap(contents[1]["parts"] as? [[String: Any]])
        XCTAssertEqual(respParts.count, 2)
        let fr0 = try XCTUnwrap(respParts[0]["functionResponse"] as? [String: Any])
        let fr1 = try XCTUnwrap(respParts[1]["functionResponse"] as? [String: Any])
        XCTAssertEqual(fr0["name"] as? String, "getAccountBalances")
        XCTAssertEqual(fr1["name"] as? String, "querySpending")
        let fr0Resp = try XCTUnwrap(fr0["response"] as? [String: Any])
        XCTAssertEqual(fr0Resp["totalBalanceKzt"] as? Int, 600_000)
    }

    // MARK: - SSE Byte Sequence & Data Parsing

    func testParseSseByteSequenceArbitrarySplitsBlankLinesThoughtFilteringFunctionCallsAndDone() async throws {
        // Includes:
        // - heartbeat / blank lines (\n\n) and CRLF (\r\n\r\n)
        // - thought:true part that MUST NEVER leak into .textDelta
        // - visible UTF-8 text deltas ("Привет, ", "траты 14 500 ₸")
        // - functionCall part
        // - [DONE] termination + trailing noise ignored after [DONE]
        let sseString =
            ": keepalive\n" +
            "\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"Internal chain of thought secret\"}]}}]}\r\n" +
            "\r\n" +
            "data:   \n\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"More reasoning\"},{\"text\":\"Привет, \"}]}}]}\n" +
            "\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"траты 14 500 ₸\"}]}}]}\n" +
            "\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"functionCall\":{\"name\":\"querySpending\",\"args\":{\"daysBack\":7,\"query\":\"Magnum\"}}}]}}]}\n" +
            "\n" +
            "data: [DONE]\n\n"

        let rawData = Data(sseString.utf8)

        // Split across arbitrary small chunk sizes (including mid-UTF8 & mid-newline boundaries)
        var chunks: [Data] = []
        var cursor = 0
        let stepSizes = [1, 3, 2, 7, 5, 11, 4, 13]
        var stepIdx = 0
        while cursor < rawData.count {
            let size = stepSizes[stepIdx % stepSizes.count]
            let end = min(cursor + size, rawData.count)
            chunks.append(rawData.subdata(in: cursor..<end))
            cursor = end
            stepIdx += 1
        }

        var streamedEvents: [CloudAiStreamEvent] = []
        for try await event in GoogleHydrogenClient.parseSseByteSequence(ChunkedByteSequence(chunks: chunks)) {
            streamedEvents.append(event)
        }

        // Synchronous parseSseData must match identically
        let syncEvents = GoogleHydrogenClient.parseSseData(rawData)
        XCTAssertEqual(streamedEvents, syncEvents)

        let textOutput = streamedEvents.compactMap { event -> String? in
            if case .textDelta(let delta) = event { return delta }
            return nil
        }.joined()

        XCTAssertEqual(textOutput, "Привет, траты 14 500 ₸")
        XCTAssertFalse(textOutput.contains("Internal chain of thought"))
        XCTAssertFalse(textOutput.contains("More reasoning"))

        let thinkingCount = streamedEvents.filter { $0 == .thinking }.count
        XCTAssertEqual(thinkingCount, 2)

        let fnCalls = streamedEvents.compactMap { event -> CloudAiFunctionCall? in
            if case .functionCall(let call) = event { return call }
            return nil
        }
        XCTAssertEqual(fnCalls.count, 1)
        XCTAssertEqual(fnCalls[0].name, "querySpending")
        XCTAssertEqual(fnCalls[0].argumentsDictionary["daysBack"] as? Int, 7)
        XCTAssertEqual(fnCalls[0].argumentsDictionary["query"] as? String, "Magnum")
    }

    func testParseSseHandlesBackToBackDataEventsWithoutBlankLine() {
        let sse =
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"First\"}]}}]}\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Second\"}]}}]}\n" +
            "data: [DONE]\n"

        let events = GoogleHydrogenClient.parseSseData(Data(sse.utf8))
        XCTAssertEqual(events, [.textDelta("First"), .textDelta("Second")])
    }

    // MARK: - Error JSON Parsing & HTTP Stream/Generate Integration

    func testErrorJsonParsingAndHttpResponses() async {
        // Direct formatter checks
        let errJson = #"{"error":{"code":400,"message":"Invalid thinkingLevel for model"}}"#
        let formatted400 = GoogleHydrogenClient.formatHttpError(
            code: 400,
            rawBody: errJson,
            language: .en,
            modelDisplayName: "Google Hydrogen"
        )
        XCTAssertTrue(formatted400.contains("400"))
        XCTAssertTrue(formatted400.contains("Invalid thinkingLevel for model"))

        let formatted401 = GoogleHydrogenClient.formatHttpError(code: 401, rawBody: errJson, language: .ru)
        XCTAssertTrue(formatted401.contains("401"))
        let formatted429 = GoogleHydrogenClient.formatHttpError(code: 429, rawBody: errJson, language: .kk)
        XCTAssertTrue(formatted429.contains("429"))

        let client = GoogleHydrogenClient(session: makeMockSession())

        // Missing API key throws CloudAiError.missingApiKey
        do {
            _ = try await client.generateContent(
                apiKey: "   ",
                systemPrompt: "",
                userMessage: "Hello",
                language: .en
            )
            XCTFail("Expected missingApiKey error")
        } catch let err as CloudAiError {
            guard case .missingApiKey = err else {
                XCTFail("Expected missingApiKey, got \(err)")
                return
            }
        } catch {
            XCTFail("Unexpected error: \(error)")
        }

        // Mocked HTTP 400 error JSON via generateContent
        MockAiURLProtocol.setHandler { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 400,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json"]
            )!
            return (response, Data(#"{"error":{"message":"Quota exhausted in sandbox"}}"#.utf8))
        }

        do {
            _ = try await client.generateContent(
                apiKey: "valid-key",
                systemPrompt: "",
                userMessage: "Hello",
                language: .en
            )
            XCTFail("Expected httpError")
        } catch let err as CloudAiError {
            guard case .httpError(let code, let message) = err else {
                XCTFail("Expected httpError, got \(err)")
                return
            }
            XCTAssertEqual(code, 400)
            XCTAssertTrue(message.contains("Quota exhausted in sandbox"))
        } catch {
            XCTFail("Unexpected error: \(error)")
        }

        // Mocked HTTP 403 error JSON via streamResponse
        MockAiURLProtocol.setHandler { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 403,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json"]
            )!
            return (response, Data(#"{"error":{"message":"API key expired"}}"#.utf8))
        }

        do {
            for try await _ in client.streamResponse(
                apiKey: "expired-key",
                systemPrompt: "",
                userMessage: "Hello",
                language: .en
            ) {}
            XCTFail("Expected httpError on streamResponse")
        } catch let err as CloudAiError {
            guard case .httpError(let code, _) = err else {
                XCTFail("Expected httpError, got \(err)")
                return
            }
            XCTAssertEqual(code, 403)
        } catch {
            XCTFail("Unexpected error: \(error)")
        }
    }

    // MARK: - LocalOpenAiEndpointClient

    func testLocalOpenAiEndpointValidationAndBodyBuilder() throws {
        XCTAssertEqual(
            try LocalOpenAiEndpointClient.chatCompletionsEndpoint(baseUrl: "http://localhost:11434/").absoluteString,
            "http://localhost:11434/v1/chat/completions"
        )
        XCTAssertEqual(
            try LocalOpenAiEndpointClient.chatCompletionsEndpoint(baseUrl: "http://127.0.0.1:8080/v1").absoluteString,
            "http://127.0.0.1:8080/v1/chat/completions"
        )
        XCTAssertEqual(
            try LocalOpenAiEndpointClient.modelsEndpoint(baseUrl: "https://mlx.local:8000/v1/").absoluteString,
            "https://mlx.local:8000/v1/models"
        )

        for badUrl in ["", "   ", "ftp://localhost:11434", "not a url", "http://"] {
            XCTAssertThrowsError(try LocalOpenAiEndpointClient.validateAndNormalizeBaseUrl(badUrl)) { err in
                guard case CloudAiError.invalidEndpoint = err else {
                    XCTFail("Expected invalidEndpoint for '\(badUrl)', got \(err)")
                    return
                }
            }
        }

        let client = LocalOpenAiEndpointClient()
        let bodyData = try client.buildChatCompletionBody(
            model: "qwen3-1.7b",
            systemPrompt: "Be concise.",
            history: [CloudAiChatTurn(role: .assistant, text: "Ready.")],
            userMessage: "Check balance",
            stream: true
        )
        let json = try XCTUnwrap(try JSONSerialization.jsonObject(with: bodyData) as? [String: Any])
        XCTAssertEqual(json["model"] as? String, "qwen3-1.7b")
        XCTAssertEqual(json["stream"] as? Bool, true)
        let messages = try XCTUnwrap(json["messages"] as? [[String: Any]])
        XCTAssertEqual(messages.count, 3)
        XCTAssertEqual(messages[0]["role"] as? String, "system")
        XCTAssertEqual(messages[1]["role"] as? String, "assistant")
        XCTAssertEqual(messages[2]["role"] as? String, "user")
    }

    func testLocalOpenAiSseByteSequenceAndStripThinkBlocks() async throws {
        // 1. Static stripThinkBlocks
        XCTAssertEqual(
            LocalOpenAiEndpointClient.stripThinkBlocks(from: "<think>step 1\nstep 2</think>\nFinal answer: 5 000 ₸"),
            "Final answer: 5 000 ₸"
        )
        XCTAssertEqual(
            LocalOpenAiEndpointClient.stripThinkBlocks(from: "Prefix <THINK>secret</THINK> Suffix"),
            "Prefix  Suffix"
        )
        XCTAssertEqual(
            LocalOpenAiEndpointClient.stripThinkBlocks(from: "Visible <think>unclosed reasoning"),
            "Visible"
        )

        // 2. Raw UInt8 SSE parsing (delta.content + [DONE] + blank lines)
        let openAiSse =
            "data: {\"choices\":[{\"delta\":{\"content\":\"<thi\"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\"nk>hidden reasoning</think>\"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\"Total: \"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\"12 500 ₸\"}}]}\n\n" +
            "data: [DONE]\n\n"

        let rawData = Data(openAiSse.utf8)
        let chunks = stride(from: 0, to: rawData.count, by: 5).map { start in
            rawData.subdata(in: start..<min(start + 5, rawData.count))
        }

        var rawDeltas: [String] = []
        for try await delta in LocalOpenAiEndpointClient.parseSseByteSequence(ChunkedByteSequence(chunks: chunks)) {
            rawDeltas.append(delta)
        }
        XCTAssertEqual(rawDeltas.joined(), "<think>hidden reasoning</think>Total: 12 500 ₸")

        // parseOpenAiSseData strips <think> blocks across chunk boundaries
        let visibleChunks = LocalOpenAiEndpointClient.parseOpenAiSseData(rawData)
        XCTAssertEqual(visibleChunks.joined(), "Total: 12 500 ₸")

        // Mocked streamChatCompletion end-to-end strips <think> and delivers visible deltas
        let mockClient = LocalOpenAiEndpointClient(session: makeMockSession())
        MockAiURLProtocol.setHandler { request in
            XCTAssertEqual(request.value(forHTTPHeaderField: "Authorization"), "Bearer local-secret")
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 200,
                httpVersion: nil,
                headerFields: ["Content-Type": "text/event-stream"]
            )!
            return (response, rawData)
        }

        var received = ""
        for try await piece in mockClient.streamChatCompletion(
            baseUrl: "http://localhost:11434",
            model: "qwen3",
            bearerToken: "local-secret",
            systemPrompt: "Helper",
            userMessage: "Total?"
        ) {
            received += piece
        }
        XCTAssertEqual(received, "Total: 12 500 ₸")
    }

    func testGoogleHydrogenStreamTaskCancellationThrowsCloudAiCancelled() async {
        let client = GoogleHydrogenClient(session: makeMockSession())

        let firstChunkExpectation = expectation(description: "Received first SSE chunk")

        MockAiURLProtocol.setStreamHandler { request, proto, urlClient in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 200,
                httpVersion: nil,
                headerFields: ["Content-Type": "text/event-stream"]
            )!
            urlClient.urlProtocol(proto, didReceive: response, cacheStoragePolicy: .notAllowed)
            let chunk = Data("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"First chunk\"}]}}]}\n\n".utf8)
            urlClient.urlProtocol(proto, didLoad: chunk)
        }

        let streamTask = Task<Void, Error> {
            var fulfilled = false
            for try await event in client.streamResponse(
                apiKey: "valid-key",
                systemPrompt: "Helper",
                userMessage: "Stream test",
                language: .en
            ) {
                if case .textDelta = event, !fulfilled {
                    fulfilled = true
                    firstChunkExpectation.fulfill()
                }
            }
        }

        await fulfillment(of: [firstChunkExpectation], timeout: 3.0)
        streamTask.cancel()

        do {
            try await streamTask.value
            XCTFail("Expected CloudAiError.cancelled")
        } catch let err as CloudAiError {
            XCTAssertEqual(err, .cancelled)
        } catch is CancellationError {
            // Also acceptable if cancellation surfaces directly at await site
        } catch {
            XCTFail("Expected CloudAiError.cancelled, got \(error)")
        }

        // Also verify pre-cancelled Task yields CloudAiError.cancelled inside streamResponse
        let preCancelledTask = Task<Void, Error> {
            try await Task.sleep(nanoseconds: 10_000_000)
            for try await _ in client.streamResponse(
                apiKey: "valid-key",
                systemPrompt: "Helper",
                userMessage: "Cancelled before start",
                language: .en
            ) {}
        }
        preCancelledTask.cancel()
        do {
            try await preCancelledTask.value
        } catch let err as CloudAiError {
            XCTAssertEqual(err, .cancelled)
        } catch is CancellationError {
            // Acceptable
        } catch {
            XCTFail("Unexpected error for pre-cancelled task: \(error)")
        }
    }

    func testLocalOpenAiTestConnectionAndNonStreamingJsonFallback() async throws {
        let mockClient = LocalOpenAiEndpointClient(session: makeMockSession())

        // 1. /v1/models success
        MockAiURLProtocol.setHandler { request in
            XCTAssertEqual(request.httpMethod, "GET")
            XCTAssertEqual(request.url?.path, "/v1/models")
            XCTAssertEqual(request.value(forHTTPHeaderField: "Authorization"), "Bearer token-123")
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 200,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json"]
            )!
            let body = Data(#"{"object":"list","data":[{"id":"qwen3-1.7b"},{"id":"gemma-4-e2b"}]}"#.utf8)
            return (response, body)
        }

        let okResult = await mockClient.testConnection(baseUrl: "http://localhost:11434", bearerToken: "token-123", language: .en)
        switch okResult {
        case .success(let models):
            XCTAssertEqual(models, ["qwen3-1.7b", "gemma-4-e2b"])
        case .failure(let err):
            XCTFail("Expected success, got \(err)")
        }

        // 2. /v1/models HTTP 401 failure
        MockAiURLProtocol.setHandler { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 401,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json"]
            )!
            return (response, Data(#"{"error":{"message":"Unauthorized token"}}"#.utf8))
        }
        let failResult = await mockClient.testConnection(baseUrl: "http://localhost:11434", bearerToken: "bad", language: .en)
        switch failResult {
        case .success:
            XCTFail("Expected httpError(401)")
        case .failure(let err):
            guard case .httpError(let code, _) = err else {
                XCTFail("Expected httpError, got \(err)")
                return
            }
            XCTAssertEqual(code, 401)
        }

        // 3. Non-streaming application/json fallback in streamChatCompletion (strips <think>)
        MockAiURLProtocol.setHandler { request in
            XCTAssertEqual(request.httpMethod, "POST")
            XCTAssertEqual(request.url?.path, "/v1/chat/completions")
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 200,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json; charset=utf-8"]
            )!
            let body = Data(#"{"choices":[{"message":{"role":"assistant","content":"<think>private check</think>Net balance is 450 000 ₸"}}]}"#.utf8)
            return (response, body)
        }

        var chunks: [String] = []
        for try await piece in mockClient.streamChatCompletion(
            baseUrl: "http://localhost:11434",
            model: "qwen3-1.7b",
            systemPrompt: "Be concise.",
            userMessage: "Balance?"
        ) {
            chunks.append(piece)
        }
        XCTAssertEqual(chunks.joined(), "Net balance is 450 000 ₸")
    }
}
