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
- [ ] Complete failure-safe profile restore. Import now awaits profile persistence and applies all portable player settings in one DataStore transaction; live engine/UI state is applied after that transaction. However, profile persistence (preferences + Room) and media data (Room) are still separate stages, with no snapshot/rollback. Some legacy preference helpers still swallow errors. A later-stage failure can still leave partial state. `updateUserProfile` remains asynchronous for ordinary UI edits, but import no longer calls it.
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
- Profile restore was partially hardened on 2026-12-21: the import path awaits profile writes; all portable settings now persist in one DataStore transaction through `applyImportedSettings`; the empty-active-profile-key fallback is fixed; and live engine/UI state is applied only after persistence. The backup description and completion summary disclose merge semantics in all eight supported languages. Cross-store rollback is still missing: profile preferences, profile Room row, playlists/favorites, pins, and in-memory custom presets do not share one transaction. Presets remain in a ViewModel StateFlow and are not durable across process death. Failure-injection/rollback tests remain mandatory.
- Added `PlayerPreferencesImportTest` to verify imported settings round-trip through DataStore with range validation, and `AppDatabaseMigrationSqlTest` to exercise the 4→5 and 5→6 migration SQL against in-memory SQLite while checking profile-row preservation and Audio Pins columns. These tests still need a successful CI run; they do not replace Room's generated-schema validation.
- The feature branch was synchronized with `main` on 2026-12-21 using a merge commit after reviewing file-level differences; backup `backup/pre-main-sync-2026-12-21` preserves the pre-sync head. The branch was reported 209 commits ahead and 0 behind, and PR #4 was mergeable but still draft/open/unmerged at the last check. Re-check current PR state before any merge decision.
- Whisper download authenticity is now pinned to the published SHA-256 for LiteRT Community revision `d92f0ee`; real-device inference and offline behavior still require testing.
- VLC and FFmpeg redistribution/license obligations must be checked against the exact binaries packaged.
- Do not publish until all release-gate items above are completed.


## Evidence refresh — 2026-12-22

- Android dependency evidence: CI artifact from run `50922086730` contains the `releaseRuntimeClasspath` graph (1,196 dependency edges / 228 distinct selected module-version coordinates parsed). This is not an SBOM and does not enumerate native payloads embedded inside AARs. Re-capture on the exact release candidate and produce a component-level license/native inventory.
- Windows runtime evidence: latest reviewed VLC manifest from run `51001722499` contains 584 files / 197,063,123 bytes. Per-plugin license mapping is still absent.
- Windows licensing blocker is stronger than the VLC plugin mix alone: `uk.co.caprica:vlcj:4.12.1` is declared GPLv3 by its published POM and Caprica's official project page. The product owner has selected the proprietary route. The remaining preferred path is a suitable written commercial vlcj license, followed by a separate exact-binary/plugin license review for the VLC runtime; otherwise evaluate replacing the binding/runtime architecture. The repository root still has no `LICENSE` file, so do not infer a project-wide license from dependency choices.
- FFmpegKit Audio 8.1.7 is declared LGPLv3 by Maven Central. Exact AAR contents, third-party notices, ABI libraries and corresponding-source mapping remain to be extracted and checked.
- LiteRT 2.3.0 and the pinned Whisper model declare Apache-2.0; final notices/attribution must still be included with the release.
- Android signed-build verification hardening is proposed in PR #18. It adds apksigner verification, compares the APK signer SHA-256 with the configured upload certificate, checks the preserved application ID and LAPlayer 5 NEXT version metadata, and creates a SHA-256 sidecar. The PR and trusted push build must pass before this gate can be marked complete.
- No release tag or public artifact was created. Physical device and installer upgrade tests remain assigned to the owner; automated CI does not replace them.


## Product licensing decision — 2026-12-22

- [x] Product owner selected a proprietary/closed-source distribution model for LAPlayer 5 NEXT.
- [ ] Have an authorized representative of the legal entity review Caprica's current single-product commercial licensing terms and, if appropriate, request a written quote/agreement for LAPlayer. Current page: https://capricasoftware.co.uk/buy. General commercial licenses are subscription-based; a separate one-time perpetual route is described for freelancers/small businesses under GBP 500k gross annual income. Eligibility for Aurionyx Corporation is not established.
- [ ] Independently map and clear the exact VLC runtime and every bundled plugin/codec license. VideoLAN identifies libVLC as LGPLv2-or-later but the VLC application as GPLv2-or-later (potentially effectively GPLv3 on some platforms); the current 584-file bundle must be assessed file-by-file. A vlcj commercial license does not automatically clear VLC or third-party components.
- [ ] If commercial vlcj terms are unavailable or unsuitable, evaluate replacing the binding/runtime architecture. Do not switch the product to GPLv3 without a separate explicit decision.
- [ ] Record written license grant/terms and have the exact Windows distribution package reviewed before publication.
- [ ] Complete Android FFmpegKit/LiteRT/Whisper/native dependency and notice audit independently.

The proprietary-model decision does not itself grant redistribution rights. Windows public distribution remains blocked until the required written permissions and component-level obligations are verified.


### Licensing research note — 2026-12-22

Caprica's current commercial licensing page supersedes assumptions based on older one-time-offer material: the general commercial route is per-product and subscription-based; a one-time perpetual route is separately described for qualifying freelancers/small businesses under GBP 500k gross annual income. Commercial sales are B2B, and individual eligibility is discretionary. No eligibility determination, quote request, or purchase has been made. An authorized legal-entity representative should review the terms. VideoLAN's README distinguishes GPL VLC from LGPL libVLC; the exact bundled Windows runtime and plugins still require a component-level review.
