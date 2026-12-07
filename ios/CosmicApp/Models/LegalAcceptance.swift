import Combine
import Foundation

// MARK: - First-run acceptance, stored on this phone only.
//
// Tracks whether the user has accepted the current legal text.
// Stored in UserDefaults; returning users who already accepted are never
// shown the first-run screen again unless the text version changes
// (see LegalContent.currentVersion).
//
// Lives in its own file because ObservableObject comes from Combine, which
// does not exist on Linux — LegalContent.swift stays Foundation-only so it
// can be typechecked there.

@MainActor
final class LegalAcceptance: ObservableObject {
    static let shared = LegalAcceptance()

    private let acceptedVersionKey = "cosmic.legalAcceptedVersion.v1"

    @Published private(set) var hasAccepted: Bool

    private init() {
        hasAccepted = UserDefaults.standard.string(forKey: acceptedVersionKey)
            == LegalContent.currentVersion
    }

    func accept() {
        UserDefaults.standard.set(LegalContent.currentVersion, forKey: acceptedVersionKey)
        hasAccepted = true
    }
}
