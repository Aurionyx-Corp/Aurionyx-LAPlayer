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


## Release gate refresh — 2026-12-22 (latest repository state)

This section supersedes earlier branch-count and PR-state observations above where they differ.

- Current integration branch: `feature/al-keyboard-whisper-expressive`, head `2e01ebf4b008d9d13175617376f619ee274648d1`.
- The integration branch is **272 commits ahead of `main` and 0 behind**. This is a broad product integration (Android, Windows, shared UI, persistence, security, build workflows, and release documentation), not a small release patch. A clean fast-forward is technically possible, but a direct merge to `main` is not approved by release evidence yet.
- `main` remains unchanged at `abc414b27f89ea51ac8a00760c87bf99995fbdfb`.
- PR #9 (durable equalizer presets) is merged into the integration branch; its exact-head Android PR and push workflows completed successfully.
- PR #13 (notification branding) is merged into the integration branch. Its Android workflow was still reported in progress at the latest status check; do not count this as a passing CI result until the exact-head workflow completes successfully.
- PR #14 (remove synthetic default profile identity) is open on the current integration base; Android workflow is in progress.
- PR #15 (guard profile import when the local account is missing and propagate cancellation) is open on the current integration base; Android workflow is in progress. This is a narrow guard, **not** atomic rollback across Room, DataStore, and media repositories.
- Older PR #8 and #11 were closed as superseded by #14 and #15 respectively; their replacement changes were recreated on the current integration base with backup branches.
- Current workflow runs for the integration head include Android and Windows builds; at the latest poll they were still in progress. Do not infer success from an active run or from an older commit's green check.
- The current VLC bundle remains a licensing blocker: the staged runtime is a full 584-file / 187.93 MiB VLC distribution with GPL-licensed modules among the plugins. Do not distribute the existing Windows package until the licensing route is resolved and reviewed.
- The Android FFmpegKit native/transitive inventory and exact shipped notices remain incomplete. The Whisper Tiny model hash is pinned, but attribution/notices still need to be included and verified against the final package.
- No public release, tag, or binary publication has been created. This checklist refresh is documentation only.
- The user has authorized safe merges when evidence supports them. That does not waive release gates: do not merge the 272-commit integration branch into `main` until exact-head Android and Windows CI is green, critical licensing/security checks are resolved, and install/upgrade acceptance is recorded.

