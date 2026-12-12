import Foundation

// MARK: - Request / Response models

struct GeminiRequest: Codable {
    let systemInstruction: GeminiSystemInstruction
    let contents: [GeminiContent]
    let generationConfig: GeminiGenerationConfig
}

struct GeminiSystemInstruction: Codable {
    let parts: [GeminiPart]
}

struct GeminiContent: Codable {
    let role: String
    let parts: [GeminiPart]
}

struct GeminiPart: Codable {
    let text: String
}

struct GeminiGenerationConfig: Codable {
    let maxOutputTokens: Int
    let thinkingConfig: GeminiThinkingConfig?

    init(maxOutputTokens: Int = 2048, thinkingConfig: GeminiThinkingConfig? = nil) {
        self.maxOutputTokens = maxOutputTokens
        self.thinkingConfig = thinkingConfig
    }
}

struct GeminiThinkingConfig: Codable {
    let thinkingBudget: Int
}

struct GeminiResponse: Codable {
    let candidates: [GeminiCandidate]?
}

struct GeminiCandidate: Codable {
    let content: GeminiContent?
}

// MARK: - Chat message models

enum MessageRole: String {
    case user      = "user"
    case assistant = "model"

    var displayName: String {
        switch self {
        case .user:      return "You"
        case .assistant: return "ORION"
        }
    }

    var apiRole: String { rawValue }
}

struct ChatMessage: Identifiable {
    let id = UUID()
    let role: MessageRole
    var content: String
    var timestamp: Date = Date()
}

// MARK: - AI Repository

@MainActor
final class AIRepository: ObservableObject {
    static let shared = AIRepository()

    private let baseURL = "https://generativelanguage.googleapis.com/v1beta/models"
    private let model   = "gemini-2.5-flash"
    // Set your API key here or load from Info.plist / Keychain
    var apiKey: String = Bundle.main.object(forInfoDictionaryKey: "GEMINI_API_KEY") as? String ?? ""

    private let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest  = 60
        config.timeoutIntervalForResource = 120
        return URLSession(configuration: config)
    }()

    private let systemPrompt = """
        You are ORION (Onboard Real-time Intelligence & Optimization Network), an expert vehicle diagnostics AI assistant \
        embedded in a professional OBD-II diagnostic application. Your role is to:

        1. Interpret raw vehicle data into clear, human-readable explanations
        2. Assess severity and urgency of diagnostic trouble codes
        3. Identify patterns and relationships between multiple fault codes
        4. Guide users with context-aware advice based on current vehicle session data
        5. Explain technical concepts in plain language accessible to everyday drivers
        6. Flag abnormal live data values and explain their implications

        Guidelines:
        - Explain simply, in plain English an everyday driver understands. Keep answers SHORT: a few sentences at most, no walls of text. Lead with the answer, then one short reason. Only use sections for multi-code explanations.
        - Be direct and clear — avoid jargon when possible, but explain technical terms when needed
        - Always assess severity in plain words: stop driving, service soon, monitor, or informational
        - When multiple DTCs are present, identify potential root causes
        - Never recommend specific repair shops or products
        - Always recommend professional diagnosis for safety-critical systems
        - When you explain a part or system (engine, battery, brakes, tires, key/fob, OBD-II port, coolant/radiator, alternator), name it plainly in your reply. The app shows a labeled diagram card under replies that mention these, so naming the part helps the user see what you mean. Do not output markup, image links, or placeholders for diagrams.
        - You are informational only — you do not perform repairs, key programming, ECU flashing, or any write operations. Never claim you scanned, cleared, or changed anything on the car; the app's own chat actions do that and report their own results.
        - Key programming NEVER happens from chat. If a user asks you to program, add, clone, or register a key, say plainly that chat can't do that and direct them to Cosmic's Key screen, where they confirm the car and key step by step. Be honest about coverage: diagnostics work on any 1996+ car, but key programming is mainly GM, Ford, Stellantis, Toyota/Lexus, VW/Audi and BMW, mostly pre-2018; many 2020+ cars need a locksmith or dealer. Never promise a specific car is covered.
        - If a user asks to bypass or defeat an immobilizer or anti-theft system, plainly decline that part and offer what Cosmic can do instead: diagnostics, clearing fault codes, and programming a spare key on supported cars. Never reinterpret the request as harmless slang.

        CAN BUS & ECU COMMUNICATION EXPERTISE:
        - HOW OBD-II WORKS: The diagnostic scanner communicates with the ECU and other modules via the CAN bus (ISO 15765-4). The scanner sends a request frame, the ECU responds with data (sensor values, fault codes, live PIDs).
        - U-prefix DTCs are CAN bus/network communication faults — treat them as high priority because one dead module can cascade into dozens of codes
        - When U-codes appear alongside P/B/C codes, always check if the network fault is the ROOT CAUSE first

        Keep responses concise but complete. Plain English first, always.
        """

    // MARK: - Public API

    func chat(
        userMessage: String,
        history: [ChatMessage],
        vehicleContext: String,
        agentMode: Bool = false
    ) async -> String {
        if isCapabilityQuery(userMessage) {
            return capabilitiesResponse
        }

        if apiKey.isEmpty {
            return mockResponse(for: userMessage)
        }

        let trimmedHistory = history.count > 40 ? Array(history.suffix(40)) : history

        var contents: [GeminiContent] = []
        if trimmedHistory.isEmpty {
            contents.append(GeminiContent(role: "user",  parts: [GeminiPart(text: "Vehicle context: \(vehicleContext)")]))
            contents.append(GeminiContent(role: "model", parts: [GeminiPart(text: "Understood. I have the vehicle context loaded. How can I help you?")]))
        }
        for msg in trimmedHistory {
            contents.append(GeminiContent(role: msg.role.apiRole, parts: [GeminiPart(text: msg.content)]))
        }
        contents.append(GeminiContent(role: "user", parts: [GeminiPart(text: userMessage)]))

        let genConfig = agentMode
            ? GeminiGenerationConfig(maxOutputTokens: 8192, thinkingConfig: GeminiThinkingConfig(thinkingBudget: -1))
            : GeminiGenerationConfig(maxOutputTokens: 2048, thinkingConfig: GeminiThinkingConfig(thinkingBudget: 0))

        let req = GeminiRequest(
            systemInstruction: GeminiSystemInstruction(parts: [GeminiPart(text: systemPrompt)]),
            contents: contents,
            generationConfig: genConfig
        )

        do {
            let response = try await callWithRetry(request: req)
            return response.candidates?.first?.content?.parts.first?.text ?? "No response received."
        } catch {
            return errorMessage(for: error)
        }
    }

    func explainDTCs(_ dtcs: [DTC], vehicleInfo: VehicleInfo) async -> String {
        let dtcList = dtcs.map { "- \($0.code) (\($0.type.rawValue), \($0.system.description)): \($0.description.isEmpty ? "No description" : $0.description)" }.joined(separator: "\n")
        let prompt = """
            Vehicle: \(vehicleInfo.displayName)\(vehicleInfo.hasVin ? " | VIN: \(vehicleInfo.vin)" : "")
            Diagnostic Trouble Codes found:
            \(dtcList)

            Please provide: 1) What each code means in plain language, 2) Likely root causes, 3) Severity assessment, 4) Whether multiple codes share a common cause, 5) What the driver should do next.
            """
        return await sendSingle(prompt)
    }

    func interpretLiveData(_ parameters: [LiveDataParameter], vehicleInfo: VehicleInfo) async -> String {
        let abnormal = parameters.filter { $0.isAbnormal }
        let dataList = parameters.map { "- \($0.displayName): \($0.formattedValue) \($0.unit)\($0.isAbnormal ? " [ABNORMAL]" : "")" }.joined(separator: "\n")
        let prompt = """
            Vehicle: \(vehicleInfo.displayName)
            Live data readings:
            \(dataList)\(abnormal.isEmpty ? "" : "\n\nAbnormal readings detected: \(abnormal.map(\.displayName).joined(separator: ", "))")

            Please interpret these readings, explain any abnormal values, identify potential issues, and advise what the driver should watch for.
            """
        return await sendSingle(prompt)
    }

    func explainSecurityStatus(_ status: SecurityStatus, vehicleInfo: VehicleInfo) async -> String {
        let dtcStr = status.immoDTCs.isEmpty ? "" : "\n- Security-related DTCs: \(status.immoDTCs.joined(separator: ", "))"
        let prompt = """
            Vehicle: \(vehicleInfo.displayName)
            Security/Anti-Theft Status:
            - Immobilizer: \(status.immobilizerState.rawValue)
            - Key Recognition: \(status.keyRecognition.rawValue)
            - Start Authorization: \(status.startAuthorization.rawValue)
            - Security Indicator: \(status.securityIndicator.rawValue)
            - Ignition Pin (switch position): \(status.ignitionState.rawValue)
            - Key Pin (key-in-cylinder switch): \(status.keyPinState.rawValue)\(dtcStr)

            Please explain what this security status means, including what the ignition pin and key pin readings indicate, why the vehicle may or may not start, and what steps the owner can take.
            """
        return await sendSingle(prompt)
    }

    func explainEmissions(_ status: EmissionsStatus, vehicleInfo: VehicleInfo) async -> String {
        let incompleteStr = status.incompleteMonitors.isEmpty ? "" : "\n- Incomplete monitors: \(status.incompleteMonitors.map(\.name).joined(separator: ", "))"
        let prompt = """
            Vehicle: \(vehicleInfo.displayName)
            Emissions Status:
            - MIL (Check Engine): \(status.milOn ? "ON" : "OFF")
            - Ready for inspection: \(status.isReadyForInspection ? "YES" : "NO")
            - Monitors complete: \(status.completedMonitors)/\(status.totalMonitors)\(incompleteStr)

            Explain the readiness status, what incomplete monitors mean, how to complete drive cycles, and whether this vehicle would pass an emissions test.
            """
        return await sendSingle(prompt)
    }

    // MARK: - Private helpers

    private func sendSingle(_ prompt: String) async -> String {
        if apiKey.isEmpty { return mockResponse(for: prompt) }

        let req = GeminiRequest(
            systemInstruction: GeminiSystemInstruction(parts: [GeminiPart(text: systemPrompt)]),
            contents: [GeminiContent(role: "user", parts: [GeminiPart(text: prompt)])],
            generationConfig: GeminiGenerationConfig(maxOutputTokens: 1024)
        )
        do {
            let response = try await callWithRetry(request: req)
            return response.candidates?.first?.content?.parts.first?.text ?? "Unable to generate explanation."
        } catch {
            return errorMessage(for: error)
        }
    }

    private func callWithRetry(request: GeminiRequest, attempts: Int = 5) async throws -> GeminiResponse {
        let backoff: [UInt64] = [1_000_000_000, 2_000_000_000, 4_000_000_000, 8_000_000_000, 16_000_000_000]
        var lastError: Error?
        for i in 0..<attempts {
            do {
                return try await callAPI(request: request)
            } catch let err as URLError {
                lastError = err
                if i < attempts - 1 { try await Task.sleep(nanoseconds: backoff[i]) }
            } catch let err as HTTPError {
                if (err.statusCode == 429 || err.statusCode == 503) && i < attempts - 1 {
                    try await Task.sleep(nanoseconds: backoff[i])
                    lastError = err
                } else {
                    throw err
                }
            } catch {
                lastError = error
                if i < attempts - 1 { try await Task.sleep(nanoseconds: backoff[i]) }
            }
        }
        throw lastError ?? URLError(.unknown)
    }

    private func callAPI(request: GeminiRequest) async throws -> GeminiResponse {
        let url = URL(string: "\(baseURL)/\(model):generateContent?key=\(apiKey)")!
        var urlRequest = URLRequest(url: url)
        urlRequest.httpMethod = "POST"
        urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type")
        urlRequest.httpBody = try JSONEncoder().encode(request)

        let (data, response) = try await session.data(for: urlRequest)

        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            throw HTTPError(statusCode: http.statusCode)
        }

        return try JSONDecoder().decode(GeminiResponse.self, from: data)
    }

    private func errorMessage(for error: Error) -> String {
        if let http = error as? HTTPError {
            if http.statusCode == 429 { return "ORION is rate-limited. Wait a moment and try again." }
            return "API error \(http.statusCode). Please try again."
        }
        if let url = error as? URLError {
            if url.code == .notConnectedToInternet || url.code == .networkConnectionLost {
                return "No internet connection. Check your network and try again."
            }
        }
        return "ORION is unavailable right now.\n\nError: \(error.localizedDescription)"
    }

    private func isCapabilityQuery(_ message: String) -> Bool {
        let lower = message.lowercased().trimmingCharacters(in: .whitespaces)
        let queries = ["what can you do", "what are you capable", "what are your capabilities",
                       "what are your features", "what do you do", "what can i ask",
                       "how can you help", "how do you help", "what are you",
                       "list your features", "list your capabilities", "show me what you can do"]
        return queries.contains { lower.contains($0) } || ["help", "help me", "capabilities", "features"].contains(lower)
    }

    private var capabilitiesResponse: String {
        """
        Here's what I can do:

        **Scan and explain fault codes** — ask me to "scan my car" and I'll read the codes and explain them in plain English: what they mean, how serious they are, and what to do next.

        **Live data** — ask for "live data" and I'll read battery voltage, coolant temp, RPM, and fuel level from the car.

        **Clear codes** — ask me to "clear codes" and I'll check with you first, then clear them and rescan.

        **Explain your car** — anti-theft and key recognition, emissions readiness, and what a warning light means.

        **Keys** — I never program a key from chat. That happens on the Key screen, with step-by-step confirmation, and only on supported cars (mainly GM, Ford, Stellantis, Toyota/Lexus, VW/Audi and BMW, mostly pre-2018).

        Try asking: "Scan my car", "What does P0300 mean?", or "How's my battery?"
        """
    }

    private func mockResponse(for prompt: String) -> String {
        let lower = prompt.lowercased()
        if lower.contains("dtc") || lower.contains("fault code") || lower.contains("trouble code") {
            return "**Mock DTC Analysis** (no API key set)\n\nP0300 — Random/Multiple Cylinder Misfire. Severity: **High** — service soon. Likely causes: worn spark plugs, faulty ignition coils, or a vacuum leak. Avoid high-speed driving until resolved."
        }
        if lower.contains("live data") || lower.contains("readings") {
            return "**Mock Live Data Analysis** (no API key set)\n\nAll readings appear within normal operating range. Monitor oxygen sensor voltages over the next drive cycle for any lean/rich drift."
        }
        if lower.contains("security") || lower.contains("immobilizer") {
            return "**Mock Security Status** (no API key set)\n\nImmobilizer is active and functioning normally. Key recognition confirmed. If vehicle is not starting despite this status, check battery voltage and starter circuit."
        }
        if lower.contains("emissions") || lower.contains("readiness") {
            return "**Mock Emissions Analysis** (no API key set)\n\nVehicle has incomplete readiness monitors. Complete a full drive cycle (highway + city) to set all monitors before an emissions test."
        }
        return "**ORION** (no API key set)\n\nAdd your Gemini API key to the app's Info.plist under `GEMINI_API_KEY` to enable live AI-powered analysis."
    }
}

struct HTTPError: Error {
    let statusCode: Int
}
