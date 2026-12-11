# LAPlayer 5 NEXT — Local Profiles and Encrypted Profile Files

Status: implementation requirement for the active LAPlayer 5 NEXT work. This document is a contract, not a claim that the implementation is complete.

## Product behavior

- A profile is a local identity, not an online account. The user chooses a display name; email is not requested.
- The profile password protects access to the local profile and derives the key used for portable profile exports.
- No password, derived key, or recoverable password equivalent is stored or logged.
- The app must clearly explain that a forgotten password cannot be recovered by AURIONYX.

## Portable file contract

- The intended new portable profile extension is `.lapprofile`. The current application still contains a legacy plaintext export path; it must be removed before this contract can be marked implemented.
- Every newly exported `.lapprofile` is encrypted. Plain JSON export is forbidden.
- The encrypted envelope is versioned and contains only the format/KDF/cipher identifiers, random salt, random nonce, and ciphertext/authentication tag. Profile names, track names, settings, timestamps, and other user data remain inside ciphertext.
- Current implementation uses PBKDF2-HMAC-SHA256 with 600,000 iterations for new derivations and AES-256-GCM. Older encrypted envelopes with their recorded work factor remain readable only within a bounded accepted range. Argon2id remains a future option only after selecting and auditing one compatible Android/Windows implementation; do not claim Argon2id is active.
- Encrypt with AES-256-GCM, a fresh random salt and nonce for every export, and authenticated format metadata.
- Decryption and authentication must complete before JSON parsing or any restore mutation.
- Wrong password, malformed envelope, unsupported version, and modified ciphertext fail closed. Restore must not partially apply data.

## Legacy compatibility

- Existing plaintext `.lapprofile` files remain importable as a one-time legacy path.
- Legacy import must show a clear warning that the source file is unencrypted and ask the user to set a new profile password.
- After successful validation, the app creates a new encrypted `.lapprofile`; it must not overwrite the source file automatically.
- Old encrypted `.laplayer` envelopes remain importable during a compatibility window, then can be retired only through a documented migration.
- New exports must never use `.laplayer` or plaintext `.lapprofile`.

## Local storage

- Portable encryption and at-rest encryption are separate concerns.
- Android local vault snapshots use Android Keystore-backed AES-GCM and must not be written as plaintext fallback files. If Android Keystore is unavailable, vault writes now fail closed rather than deriving a key from a hard-coded application seed.
- If secure local encryption fails, report the failure; do not silently claim that the backup is encrypted.
- Windows/local desktop storage must use an appropriate OS-protected key store or require the profile password. Never reuse a hard-coded device seed as a security key.

## Migration and data model

- Replace email-shaped UI with a profile name and password.
- Preserve existing Room records and profile data. Use a stable internal profile ID; do not identify local profiles by email.
- Migrate existing email-based profiles without deleting or overwriting their data. Existing password credentials may be reused as the initial local profile password only after explicit confirmation; otherwise require the user to set a new password.
- Keep compatibility adapters for legacy serialized fields until all old profile and backup data has been migrated.
- Do not change the Android applicationId.

## Required tests before marking complete

1. New encrypted `.lapprofile` round-trip restores the same profile data.
2. Export bytes do not contain known plaintext profile/settings/playlist strings.
3. Wrong password fails authentication.
4. A modified header, nonce, salt, ciphertext, or tag fails closed.
5. Unsupported versions and malformed envelopes fail safely.
6. Legacy plaintext `.lapprofile` imports only through the explicit warning/password migration path.
7. No UI or API path can export plaintext.
8. Internal local backups are encrypted and no plaintext fallback is written.
9. Restore validates the entire payload before applying any changes.
10. Existing profiles and old backup formats remain recoverable through migration tests.

## Implementation order

1. Inventory every profile creation/login/export/import/restore call site and the Room schema.
2. Add versioned crypto envelope and focused cryptographic tests.
3. Replace export path so `.lapprofile` is encrypted by default; remove plaintext export entry points.
4. Add password-aware import UI and explicit legacy migration.
5. Refactor profile identity from email to a stable local ID and migrate Room/session storage.
6. Encrypt local backups, implement atomic restore, and test Android/Windows compatibility.
7. Run CI and report physical-device checks separately from build checks.
