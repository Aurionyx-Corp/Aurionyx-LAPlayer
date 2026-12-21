# LAPlayer 5 NEXT — public release checklist

This checklist is the release gate for Android and Windows. CI preview artifacts are not public releases.

## Automated verification

- [ ] Android unit tests pass on the exact release commit.
- [ ] Android release lint completes with errors treated as build failures.
- [ ] Signed Android release APK is produced with the persistent upload key.
- [ ] APK signature verification succeeds; certificate fingerprint is recorded.
- [ ] SHA-256 checksum is generated and published beside the APK.
- [ ] Windows desktop tests pass on the exact release commit.
- [ ] Windows EXE and MSI installers build and install successfully.
- [ ] SHA-256 checksums are generated and published beside each Windows installer.
- [ ] VLC runtime redistribution terms and required notices are reviewed and included.
- [ ] Windows Authenticode signing is configured, or the unsigned-installer warning is clearly disclosed.

## Device and upgrade validation

- [ ] Install the signed APK on a clean Android 7.0+ device.
- [ ] Upgrade over the previous signed LAPlayer installation without uninstalling; verify the package ID and signing certificate match.
- [ ] Verify playback, pause/resume, seek, queue, background playback, notification controls, and media permissions.
- [ ] Verify profile creation, login, PIN/biometric lock, encrypted export, import, and recovery from an invalid backup.
- [ ] Verify Room database upgrade from every supported previous schema without data loss; the current code only defines migrations 4→5→6, so confirm the minimum supported on-disk schema and add tested paths for any older supported version.
- [ ] Make profile restore atomic or implement verified rollback across profile, preferences, presets, playlists/favorites, and audio pins; test injected failures at each restore stage.
- [ ] Complete failure-safe profile restore. The import path now directly awaits profile and settings persistence calls instead of invoking fire-and-forget UI setters, and applies live engine/UI state only after those calls return. However, persistence is still split across DataStore and Room, there is no snapshot/rollback, and some preference helpers internally swallow errors; a later-stage failure can still leave partial state. `updateUserProfile` remains asynchronous for ordinary UI edits, but the import no longer calls it.
- [ ] Decide and enforce restore semantics. Current playlist/favorite/pin/preset/folder paths are mostly additive/merge operations; empty backup collections do not clear existing data, and existing playlist tracks are not replaced. The UI must not claim a full restore until this behavior is explicit and tested.
- [ ] Verify ALKeyboard and Whisper with the exact packaged model and real microphone input; confirm model download/import and offline behavior.
- [ ] Verify cover lookup, translation, and all network-dependent features with cleartext traffic disabled.
- [ ] Verify Windows playback, seek, audio fallback, installer upgrade, shortcuts, and uninstall.

## Release metadata and distribution

- [ ] Confirm product version is LAPlayer 5 NEXT on Android, Windows, README, and in-app About.
- [ ] Confirm Android application ID remains `com.aistudio.liquidaudio.aurionyx` for upgrade compatibility.
- [ ] Review privacy wording, permissions, data handling, and third-party notices.
- [ ] Publish release notes, supported OS requirements, known limitations, checksums, and installation guidance.
- [ ] Attach only validated, persistently signed release binaries to the public GitHub Release.

## Current status

- Android workflow now captures the `releaseRuntimeClasspath` dependency tree as a 90-day artifact; Windows workflow now generates a per-file VLC runtime manifest with SHA-256 and uploads it for 90 days. These audit artifacts are not yet available because GitHub Actions jobs remain queued.
- CI logs confirmed the Foojay convention plugin resolution failure before tests began. The plugin was removed from `settings.gradle.kts` because both CI workflows explicitly install JDK 17 and the project does not declare a Gradle Java toolchain.
- On 2026-12-21, the synchronized feature-branch push run `50907291452` passed setup, signing-secret validation, dependency inventory capture, and upload-certificate alias/fingerprint verification; Android unit tests were still running at the last check. Windows run `50906972987` passed setup, official VLC staging, VLC inventory generation, and desktop tests; Windows installer packaging was still running. Neither workflow had a final successful conclusion at that check. Older duplicate runs are not release evidence; validate the latest exact-head run before release.
- Physical-device and Windows installation/upgrade validation have not yet been recorded.
- Automatic database deletion and Room destructive-migration fallbacks have been removed from startup; migration SQL errors now fail visibly instead of being swallowed. Migration SQL was aligned with Room entity columns: 4→5 creates the v5 profile table without SQLite defaults, and 5→6 rebuilds the profile table while preserving rows and adding `noiseSuppressorEnabled`, then creates `audio_pins`. These changes still require an actual Room migration/schema-validation test before release. Only migrations 4→5→6 are defined; older supported schemas must be identified and tested.
- Profile restore was partially hardened on 2026-12-21: the import path now awaits profile and settings persistence directly, fixes the empty-active-profile-key fallback, and applies live engine/UI state only after awaited calls return. It no longer invokes fire-and-forget `updateUserProfile` or setting setters. This is not atomic: DataStore and Room are separate stores, there is no snapshot/rollback, and a few preference helpers swallow write errors. Presets are only merged into a ViewModel StateFlow (not durable); playlists/favorites/pins use additive merge semantics and empty backup collections do not clear local state. The UI still needs explicit merge wording, and failure-injection/rollback tests remain mandatory.
- The feature branch was synchronized with `main` on 2026-12-21 using a merge commit after reviewing file-level differences; backup `backup/pre-main-sync-2026-12-21` preserves the pre-sync head. The branch was reported 209 commits ahead and 0 behind, and PR #4 was mergeable but still draft/open/unmerged at the last check. Re-check current PR state before any merge decision.
- Whisper download authenticity is now pinned to the published SHA-256 for LiteRT Community revision `d92f0ee`; real-device inference and offline behavior still require testing.
- VLC and FFmpeg redistribution/license obligations must be checked against the exact binaries packaged.
- Do not publish until all release-gate items above are completed.
