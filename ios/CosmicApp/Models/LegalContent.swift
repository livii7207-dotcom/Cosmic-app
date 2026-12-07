import Foundation

// MARK: - Legal text for Cosmic, in plain English.
//
// This is a plain-English summary, not legal advice, and it is not
// lawyer-reviewed. Liv should have a lawyer review it before public release.
//
// Rules this text follows:
// - No promise key programming will work, and no invented key coverage.
// - Pay-per-key is $19.99 for one programming attempt (one credit), no
//   subscription — as implemented in PayPerKeyManager. No billing SDK is
//   connected yet, so the app cannot charge a card, and no refund or
//   billing terms are invented here.
// - Data stays on the device unless the user shares a report; AI chat
//   sends vehicle context to the AI service; no data is sold.

// MARK: - One section of the legal text

struct LegalSection: Identifiable {
    let id: String
    let title: String
    let short: String
    let body: String
}

// MARK: - The text itself

enum LegalContent {
    /// Bump this when the legal text changes — users who accepted an older
    /// version will see the first-run screen again.
    static let currentVersion = "1"

    /// The short version shown first, everywhere. One line per point.
    static let summary: [String] = [
        "Diagnostics, the health score, cost estimates and AI answers are information only. They are not a mechanic's advice. Estimates are rough and can be wrong.",
        "Only program a key on a car you own or are allowed to work on. It can fail, and in rare cases it can affect starting or the immobilizer. Some cars need a locksmith or dealer. There is no promise a key will program.",
        "The app comes as-is, with no warranty. If something goes wrong from using it, our liability is limited as far as the law allows. You accept the risk of using it.",
        "Your VIN, scan results, key photos, trips and location stay on your phone unless you share a report. AI chat sends car info to the AI service so it can answer. We do not sell your data.",
        "One key costs $19.99 for one programming attempt (one credit). No subscription. Billing is not connected yet, so the app cannot charge a card right now.",
        "This is a plain-English summary, not legal advice. Have a lawyer review it before the app goes public.",
    ]

    static let sections: [LegalSection] = [
        LegalSection(
            id: "terms",
            title: "Terms of Use",
            short: "The short version: use the app honestly, on cars you are allowed to work on, and understand what it can and cannot do.",
            body: """
            Cosmic helps you read your car's diagnostics, check its health, and program keys where the car allows it.

            Use the app only on a vehicle you own, or that you are allowed to work on. Do not use it to get into, start, or program keys for a car that is not yours or that you have no permission to work on.

            Key programming works on some cars and not others. Many newer cars (often 2020 and up) need a locksmith or a dealer, and the app will say so instead of promising a result it cannot give. A programming attempt can fail, and in rare cases it can change the starting or immobilizer state of the car, so only try it when you accept that risk.

            One key costs $19.99 for one programming attempt (one credit). There is no subscription. Billing is not connected in the app yet, so the app cannot charge a card right now.

            Do not drive while looking at the app. Pull over or have a passenger use it. Follow your local laws and your car's own manual — if they disagree with the app, the law and the manual win.
            """
        ),
        LegalSection(
            id: "privacy",
            title: "Privacy Policy",
            short: "The short version: your car data stays on your phone unless you share a report. AI chat sends car info to the AI service to answer. We do not sell your data.",
            body: """
            Your VIN, scan results, key photos, saved cars, trips and gas logs are stored on your phone only. We do not upload them, and we do not sell your data to anyone.

            Two things leave your phone, and only when you use them:
            • Sharing a report. If you share a scan or pre-purchase report, that report goes wherever you send it — messages, email, or a file. That is your choice.
            • AI chat. When you ask ORION a question, the app sends the car details needed to answer (such as fault codes and readings) to the AI service. Do not send anything in chat that you would not want shared with that service.

            Location is used only to find repair shops near you when you ask for that. It is not stored or sent anywhere else.

            If you delete the app, the data stored on your phone goes with it.
            """
        ),
        LegalSection(
            id: "liability",
            title: "Liability Disclaimer",
            short: "The short version: the app is provided as-is, with no warranty. Diagnostics and estimates are information only, and you accept the risk of using the app.",
            body: """
            The app is provided as-is, with no warranty of any kind. We do not promise it will work without errors, that it will work on your car, or that its results are correct.

            Diagnostics, the health score, repair-cost estimates and AI answers are informational only. They are not a substitute for a qualified mechanic. Estimates are rough and can be wrong — a real repair can cost more, less, or be something else entirely. If a fault code points to a safety problem (brakes, steering, airbags, fuel), have a qualified mechanic look at the car before driving it.

            Key programming and immobilizer work carry real risk. An attempt can fail, and in rare cases it can affect whether the car starts. There is no guarantee a key will program. If you are not comfortable with that risk, use a locksmith or dealer instead.

            To the maximum extent permitted by law, our liability for anything that goes wrong from using the app is limited. You accept the risk of using it.

            This is a plain-English summary, not legal advice. It has not been reviewed by a lawyer. Have a lawyer review it before the app is released to the public.
            """
        ),
    ]
}
