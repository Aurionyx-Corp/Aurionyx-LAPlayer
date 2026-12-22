# Ocean Glass — visual direction and Android/Windows parity

Status: approved product direction; implementation and parity verification pending.
Target: LAPlayer 5 NEXT.

## Product direction

Replace the space/cosmic visual emphasis with an ocean-inspired interpretation of the existing HarmonyOS 7 / Liquid Glass language. This is a visual identity change, not a separate theme that fragments the product.

### Visual tokens

- Abyss background: deep navy-blue, with layered gradients rather than a flat blue fill.
- Ocean surfaces: translucent blue/cyan glass with restrained edge highlights.
- Aqua accent: turquoise/cyan reserved for active states, playback progress, and important actions.
- Light behavior: soft caustics/refraction and subtle underwater light shafts; avoid busy particle fields.
- Artwork remains the focal point. Album art must retain legibility and should not be buried under overlays.
- Motion: slow, fluid transitions; reduced-motion and low-performance paths must remain available.
- Contrast: text, controls, focus indicators, and disabled states must meet accessible contrast expectations in both light and dark modes.

## Cross-platform design contract

Android and Windows share:
- the same Ocean Glass color tokens, typography, icon language, component shapes, active/selected states, and animation timing principles;
- the same navigation concepts and feature names;
- the same playback, library, queue, equalizer, favorites, playlists, profile, backup, and settings semantics wherever the host platform permits;
- shared validation and domain logic where feasible, with platform adapters for filesystem, audio, notifications, microphone, and system integration.

Windows should use a desktop-appropriate layout (navigation rail, resizable panes, keyboard shortcuts, context menus) rather than copying a phone layout pixel-for-pixel. This is responsive adaptation, not feature reduction.

## Initial parity audit from current source tree

Android has dedicated screens and services for:
- audio library and full player;
- video library/player;
- radio and station selection;
- profiles, PIN lock, profile export/import and backup;
- equalizer and audio effects;
- audio pins/bookmarks and folder scanning;
- Whisper speech recognition and offline speech settings;
- ALKeyboard/IME integration;
- sleep timer, lyrics/queue and playback controls;
- media notification/service and Android system integrations.

The current Windows desktop entry points are narrower:
- library and now-playing panes;
- converter pane;
- studio equalizer pane;
- settings pane;
- in-app keyboard dock and native VLC/FFmpeg runtime setup;
- desktop audio controller for scan, playback, seek, volume, EQ, and batch conversion.

This is a source-tree inventory, not proof that every listed Android feature is complete or that a Windows equivalent is absent from every secondary class. The next audit must trace each feature to working UI, persistence, and tests before marking parity.

## Required parity matrix

For every Android feature, record:
1. Android implementation and user-visible entry point.
2. Windows implementation or platform-specific equivalent.
3. Persistence/data compatibility.
4. Permission and hardware differences.
5. Automated test coverage.
6. Manual acceptance test on the target OS.

No feature is marked "parity complete" based only on a shared label or placeholder UI.

## Implementation sequence

1. Extract/confirm shared Ocean Glass tokens in the common Compose theme; make Ocean the default product appearance without deleting user-selectable themes.
2. Apply the shared theme consistently to Android and Windows surfaces; replace space-specific shader/decoration motifs with ocean lighting and restrained caustics.
3. Build a feature-by-feature parity matrix from Android screens, ViewModel actions, repositories, and Windows controller/panes.
4. Prioritize missing Windows capabilities by user value and platform feasibility; implement real functionality, persistence, and tests.
5. Add screenshot/UI regression checks and verify low-performance behavior.
6. Run Android and Windows CI, then perform device acceptance tests.

## Release guardrails

- Keep changes on the existing draft PR feature branch.
- Preserve a backup branch before major edits.
- Do not merge, tag, publish binaries, or create a public release without explicit approval.
- Do not claim full feature parity until each row has implementation and test evidence.


## Implementation progress — 2026-12-22

- Updated the shared `DEEP_OCEAN` theme tokens to the Ocean Glass palette: abyss navy surfaces, ocean blue glass, aqua interaction accents, and higher-contrast cool text.
- Updated the shared procedural liquid shader palette for the same theme to use restrained turquoise light and lower overall intensity, keeping the visual motion calmer.
- Renamed the theme's user-facing label to `Ocean Glass` while preserving the stable `deep_ocean` ID so existing saved settings remain compatible.
- Changed fresh-install defaults and missing/invalid-theme fallbacks to Ocean Glass on Android and Windows. Existing users' explicitly saved theme IDs are preserved.
- Android and Windows both consume the shared Compose theme and shared liquid shader, so these token changes are common to both platforms. This is the first visual foundation pass, not a completed screen-by-screen redesign.
- Backup branch: `backup/pre-ocean-glass-2026-12-22`.
- Remaining visual work: inspect/replace any space-specific decorative assets and verify all screens, dialogs, navigation, playback overlays, and low-performance rendering on both platforms.
- Feature parity remains a separate release blocker. The current desktop navigation exposes library, equalizer, converter, and settings; Android has additional radio, video, profile, backup, and speech/keyboard capabilities. Each needs an implementation/equivalent and tests before parity can be claimed.


## Desktop source audit — verified entry points

The desktop controller currently declares only four top-level tabs: `LIBRARY`, `EQUALIZER`, `CONVERTER`, and `SETTINGS`. Its exposed controller actions cover folder scanning, audio playback/seek/volume, equalizer, theme/language, the in-app keyboard dock, and batch conversion.

Android's current screen tree additionally contains dedicated `RadioScreen`, `VideoScreen`, `AuthScreen`, `UserProfileDialog`, `ProfileExportDialog`, and `PinLockScreen` entry points. There is no corresponding dedicated radio/video/profile screen in the desktop screen tree at this audit point. Therefore Windows radio, video, and profile/backup workflows are confirmed parity gaps at the UI entry-point level; do not mark them complete until desktop services, persistence, and tests exist.

## Verification added

- Added an Android unit test asserting Ocean Glass keeps the stable `deep_ocean` identifier, uses the new user-facing label, and exposes the expected abyss background, glass surface, readable foreground, and aqua accent tokens.
- Existing saved theme selections are intentionally not rewritten. Ocean Glass is only the default for new installations and missing/invalid theme IDs.
- The test has been committed to the feature branch; CI execution is pending.

## CI queue observation

The latest Android and Windows workflow runs for the Ocean Glass change were still queued when checked. Several intermediate runs were cancelled by workflow concurrency as newer commits superseded them. No passing CI result for the current Ocean Glass head is claimed.


## Product-facing branding consistency

- Replaced the all-caps legacy brand in the Windows desktop header with `Aurionyx Corporation` and title-case product wording.
- Updated Android support diagnostics so generated support reports identify the publisher as `Aurionyx Corporation`.
- Android application ID remains unchanged by design to preserve upgrade compatibility; this is a technical package identifier, not user-facing branding.


## Windows preference regression coverage

Added `DesktopOceanGlassPreferencesTest` with three desktop-side regression checks:

- Fresh desktop settings resolve to Ocean Glass and retain the stable `deep_ocean` identifier.
- Legacy settings files without a theme ID migrate to Ocean Glass without losing unrelated saved language, volume, or library-folder preferences.
- Unknown theme IDs fall back safely to Ocean Glass, while a valid explicitly selected legacy theme remains preserved after save/load.

These tests are committed to the feature branch and await Windows CI execution.


## Windows library resilience pass — 2026-12-22

- Hardened the desktop library scan path: scan failures are caught, the last successfully loaded track list remains visible, and the loading state is always cleared in a `finally` block.
- Added an observable scan-error state to the desktop controller and surfaced it in the library header using the error color, rather than leaving the user with a permanently stuck loading indicator or silently emptying the library.
- This is a reliability improvement, not a claim of Windows feature parity. Folder permission, removable-drive, and inaccessible-network-path cases still require Windows acceptance testing.
