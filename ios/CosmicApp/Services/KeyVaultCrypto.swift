import Foundation
import CryptoKit
import Security

// MARK: - Key vault encryption at rest (iOS equivalent of Android VaultCrypto)
//
// AES-256-GCM (CryptoKit) with a random key stored in the iOS
// Keychain, accessible only when the device is unlocked, bound to
// this device (kSecAttrAccessibleWhenUnlockedThisDeviceOnly) and
// never synchronised to iCloud. Files also get complete iOS Data
// Protection, so vault data copied off the phone is unreadable.
//
// File/text form: magic "CSMENC1" + AES-GCM sealed box combined
// (nonce || ciphertext || tag). Legacy plaintext is migrated by
// the caller (KeyVaultStore) on first read.

enum KeyVaultCrypto {
    private static let magic = Data("CSMENC1".utf8)
    private static let keychainService = "com.ais.cosmicapp.keyvault"
    private static let keychainAccount = "cosmic_key_vault"

    enum CryptoError: Error {
        case keychain(OSStatus)
        case malformed
    }

    // MARK: Key management

    private static func loadOrCreateKey() throws -> SymmetricKey {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: keychainAccount,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        if status == errSecSuccess, let data = item as? Data, data.count == 32 {
            return SymmetricKey(data: data)
        }
        guard status == errSecItemNotFound else { throw CryptoError.keychain(status) }

        let key = SymmetricKey(size: .bits256)
        let keyData = key.withUnsafeBytes { Data($0) }
        let add: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: keychainAccount,
            kSecValueData as String: keyData,
            kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            kSecAttrSynchronizable as String: false,
        ]
        let addStatus = SecItemAdd(add as CFDictionary, nil)
        if addStatus == errSecDuplicateItem {
            // Lost a race with ourselves — read the stored key back.
            return try loadOrCreateKey()
        }
        guard addStatus == errSecSuccess else { throw CryptoError.keychain(addStatus) }
        return key
    }

    // MARK: Data

    static func isEncrypted(_ data: Data) -> Bool {
        data.count > magic.count && data.prefix(magic.count) == magic
    }

    static func encrypt(_ plain: Data) throws -> Data {
        let sealed = try AES.GCM.seal(plain, using: try loadOrCreateKey())
        guard let combined = sealed.combined else { throw CryptoError.malformed }
        return magic + combined
    }

    /// Nil when the value isn't ours or can't be decrypted (key gone).
    static func decrypt(_ data: Data) -> Data? {
        guard isEncrypted(data),
              let key = try? loadOrCreateKey(),
              let box = try? AES.GCM.SealedBox(combined: data.dropFirst(magic.count)),
              let plain = try? AES.GCM.open(box, using: key) else { return nil }
        return plain
    }

    // MARK: Files

    /// Encrypts a photo file in place. Already-encrypted files are
    /// left alone. Written with complete file protection.
    static func encryptFileInPlace(_ url: URL) throws {
        let plain = try Data(contentsOf: url)
        if isEncrypted(plain) { return }
        try encrypt(plain).write(to: url, options: [.atomic, .completeFileProtection])
    }

    /// Decrypted photo bytes. A legacy plaintext photo is returned
    /// as-is and encrypted in place for next time.
    static func readFileDecrypted(_ url: URL) -> Data? {
        guard let raw = try? Data(contentsOf: url) else { return nil }
        if !isEncrypted(raw) {
            try? encryptFileInPlace(url)
            return raw
        }
        return decrypt(raw)
    }

    static func writeEncrypted(_ data: Data, to url: URL) throws {
        try encrypt(data).write(to: url, options: [.atomic, .completeFileProtection])
    }
}
