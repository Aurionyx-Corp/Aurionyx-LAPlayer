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

- Automated test and package jobs have been triggered on the release-preparation branch, but GitHub Actions has left repeated Android and Windows runs in `queued` state; no green result is available yet. Investigate runner availability/queueing before treating CI as verified.
- Physical-device and Windows installation/upgrade validation have not yet been recorded.
- Automatic database deletion and Room destructive-migration fallbacks have been removed from startup; migration SQL errors now fail visibly instead of being swallowed. The 4→5→6 migration chain was corrected so `noiseSuppressorEnabled` is added only once. This is safer for existing data, but only migrations 4→5→6 are currently defined; older supported schemas must be identified and tested before release.
- Profile restore still applies Room, preferences, presets, and audio pins sequentially and is not atomic. It remains a release blocker until staged validation/rollback and failure-injection tests cover every restore stage.
- The PR branch still diverges from `main`; reconcile the remaining three commits and resolve GitHub's mergeability conflict before merge.
- Whisper download authenticity is now pinned to the published SHA-256 for LiteRT Community revision `d92f0ee`; real-device inference and offline behavior still require testing.
- VLC and FFmpeg redistribution/license obligations must be checked against the exact binaries packaged.
- Do not publish until all release-gate items above are completed.
