# Third-party licensing audit — LAPlayer 5 NEXT

This is a release-blocking audit note, not a substitute for the final notices shipped with the installers.

## Android: FFmpegKit Audio

The project pins `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.7` in `gradle/libs.versions.toml`.

- Maven Central metadata identifies this artifact as GNU LGPL v3.0.
- Before distribution, include the exact license text and applicable notices from the pinned artifact/source release.
- Verify the final APK contains only the expected LGPL audio build and its transitive native components; do not infer the license of every transitive component from the top-level POM alone.

Reference: https://central.sonatype.com/artifact/dev.ffmpegkit-maintained/ffmpeg-kit-audio/8.1.7

## Android: Whisper Tiny model

The default Whisper Tiny model is sourced from the LiteRT Community Hugging Face repository at immutable revision `d92f0ee`.

- The model repository identifies the model as Apache-2.0 licensed.
- The published SHA-256 for `whisper_tiny_30s_f32.tflite` is `0c8f0e2a1855909a0c027b4ac3c586fdd299e2b47bf1a4fdab51191bca1e0e89`.
- LAPlayer now pins the download URL to that revision and rejects a downloaded model whose SHA-256 does not match.
- Include the Apache-2.0 license and applicable model attribution/notices with the distributed app if the model is bundled or otherwise redistributed. If downloaded by users, make the license/attribution available in-app and in the project notices.

Reference: https://huggingface.co/litert-community/whisper-tiny/blob/d92f0ee/whisper_tiny_30s_f32.tflite

## Windows: VLC runtime

The Windows workflow downloads and stages the VLC 3.0.24 win64 ZIP into the application resources.

- VideoLAN states that VLC is GPLv2-or-later, while libVLC is LGPLv2-or-later.
- VideoLAN also warns that some modules are GPL-licensed; embedding those modules can affect the license obligations of the combined application.
- The generated manifest from Windows CI run `50906972987` records **584 files totaling 187.93 MiB** in the staged runtime. It includes `vlc.exe`, `axvlc.dll`, `libvlc.dll`, `libvlccore.dll`, `COPYING.txt`, 362 plugin DLLs (138.6 MiB), 104 locale files (41.9 MiB), 94 Lua files, skins, and MSI support files. This is the full VLC distribution, not a minimal libVLC-only bundle.
- The inventory includes codec and module binaries such as `libavcodec_plugin.dll`, `libx264_plugin.dll`, `libx26410b_plugin.dll`, `libx265_plugin.dll`, `libaom_plugin.dll`, `libdav1d_plugin.dll`, plus SRT/RIST, VNC, Blu-ray, Qt, and other plugins. The manifest contains file paths, sizes, and hashes but does not map each module to its license.
- VideoLAN explicitly distinguishes GPLv2-or-later VLC from LGPLv2-or-later libVLC and warns that some modules are GPL-licensed. The presence of the full player executable and plugin set means the current bundle must not be treated as an LGPL-only embedded library.
- Decide whether LAPlayer will comply with the GPL obligations applicable to the full VLC bundle or replace it with a deliberately reduced, reviewed LGPL-compatible runtime. Do not assume the current package is compatible with a closed-source distribution.
- The inventory has `COPYING.txt`, but no separate `COPYING.LIB` entry. Verify the exact license texts, corresponding source availability/offer, copyright notices, and any relinking/replacement materials for the precise binaries shipped.
- Confirm codec/patent obligations for the jurisdictions where installers will be distributed. VideoLAN's legal FAQ specifically warns that some codecs may be patented and require royalties.

References:
- https://github.com/videolan/vlc
- https://docs.videolan.me/vlc-user/desktop/3.0/en/support/faq/legalconcerns.html

## Release gate

- [ ] Review the generated Android `releaseRuntimeClasspath` dependency inventory artifact from CI.
- [x] Review the generated Windows VLC runtime manifest (relative path, size, SHA-256) from CI run `50906972987`: 584 files / 187.93 MiB reviewed at package-inventory level; per-module license mapping is still open.
- [ ] Generate a complete dependency and native-binary inventory for Android and Windows.
- [ ] Collect the exact license texts and notices for all shipped components.
- [ ] Resolve the full-VLC licensing decision: GPL compliance for the current 584-file bundle, or replace it with a separately audited LGPL-compatible runtime. Do not distribute the current bundle under an assumption that libVLC's LGPL covers every included module.
- [ ] Confirm source-code availability/offer and relinking requirements with a qualified licensing reviewer.
- [ ] Include final third-party notices with each public installer and on the release page.

Do not publish public binaries until this audit is completed for the exact artifacts being shipped.
