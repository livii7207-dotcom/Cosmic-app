import Foundation

// MARK: - Last-crash capture
//
// iOS port of Android's CrashCapture: records the most recent
// uncaught NSException (date, name, reason, call-stack symbols) to a
// file in Documents, then chains to the previous handler so system
// crash behaviour is unchanged. Settings shows the record with
// copy/clear so a crash is diagnosable from a screenshot.
//
// No PII is recorded: no VIN, no vehicle or account data — only the
// exception's own name/reason and symbol names. Nothing leaves the
// phone; there is no external crash service.
//
// Honest limit: NSSetUncaughtExceptionHandler only sees uncaught
// Objective-C exceptions. Hard crashes (bad memory access, watchdog
// or memory kills by iOS) cannot be recorded this way, so "no crash
// recorded" does not prove the app never crashed.

enum CrashCapture {
    private static var installed = false
    private static var previousHandler: NSUncaughtExceptionHandler?

    private static var crashFileURL: URL? {
        FileManager.default
            .urls(for: .documentDirectory, in: .userDomainMask)
            .first?
            .appendingPathComponent("last-crash.txt")
    }

    /// Install once, as early as possible (CosmicApp init).
    static func install() {
        guard !installed else { return }
        installed = true
        previousHandler = NSGetUncaughtExceptionHandler()
        NSSetUncaughtExceptionHandler { exception in
            // C-function-pointer handler: no captured state, only
            // statics. Keep this minimal — the process is dying.
            CrashCapture.record(exception)
            CrashCapture.previousHandler?(exception)
        }
    }

    private static func record(_ exception: NSException) {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        formatter.locale = Locale(identifier: "en_US_POSIX")

        var lines: [String] = []
        lines.append("Cosmic crash \(formatter.string(from: Date()))")
        lines.append("Exception: \(exception.name.rawValue)")
        if let reason = exception.reason, !reason.isEmpty {
            lines.append("Reason: \(String(reason.prefix(500)))")
        }
        let symbols = exception.callStackSymbols.prefix(40)
        if !symbols.isEmpty {
            lines.append("Call stack:")
            lines.append(contentsOf: symbols)
        }
        let text = String(lines.joined(separator: "\n").prefix(12_000))

        guard let url = crashFileURL else { return }
        // Synchronous write: the process is about to die, so nothing
        // async or queued can be trusted to land.
        try? Data(text.utf8).write(to: url, options: [.atomic])
    }

    static func lastCrash() -> String? {
        guard let url = crashFileURL,
              let text = try? String(contentsOf: url, encoding: .utf8),
              !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return nil
        }
        return text
    }

    static func clear() {
        guard let url = crashFileURL else { return }
        try? FileManager.default.removeItem(at: url)
    }
}
