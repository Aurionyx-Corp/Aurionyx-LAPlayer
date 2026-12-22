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


## Evidence refresh — 2026-12-22

This section records the concrete artifacts and upstream metadata reviewed during the release-preparation pass. It is an engineering inventory, not a legal opinion or a declaration that redistribution is cleared.

### Android dependency graph

- Reviewed CI artifact `LAPlayer-Android-release-dependency-inventory` from workflow run `50922086730`, source commit `a5dd76e2a93aae731c4f5c711975ef980ac790a3`.
- The captured `releaseRuntimeClasspath` report contains 1,196 dependency edges and 228 distinct selected module/version coordinates when parsed from the Gradle dependency tree. This count is a graph inventory, not a count of unique binary files in the APK and not a license/SBOM report.
- The report includes AndroidX/Jetpack, Kotlin, Compose, Media3, Retrofit/OkHttp/Moshi, Room/SQLite, Google Play Services/Firebase/ML Kit, LiteRT, FFmpegKit and their transitive dependencies.
- A Gradle dependency tree does not reveal every native library embedded inside AAR/JNI payloads. A final APK/AAR/native-binary inventory and per-component license attribution remain required.
- The inventory artifact is from the previous successful workflow commit, not the final release candidate. Regenerate it on the exact candidate commit before publication.

### Android: FFmpegKit Audio 8.1.7

- Maven Central POM metadata identifies `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.7` as GNU LGPL v3.0.
- The maintainer's project documentation describes this audio package as including LAME, libilbc, libvorbis, OpenCORE-AMR, Opus, Shine, Soxr, Speex, TwoLAME and vo-amrwbenc. Each bundled component's exact license and notice must be checked against the exact 8.1.7 AAR, rather than assuming the wrapper's top-level license covers every bundled component.
- The maintainer states that third-party notices are bundled in the AAR and that corresponding source/rebuild information is provided in its source documentation. These files have not yet been extracted and matched to the exact downloaded 8.1.7 binary.
- Required next evidence: archive listing and hashes for the exact AAR, extracted `THIRD-PARTY-NOTICES.txt`, exact LGPL text, version-matched corresponding-source reference, and native ABI/library inventory from the AAR and final APK.

References:
- https://central.sonatype.com/artifact/dev.ffmpegkit-maintained/ffmpeg-kit-audio/8.1.7
- https://github.com/ffmpegkit-maintained/ffmpeg
- https://github.com/ffmpegkit-maintained/ffmpeg/blob/main/docs/CORRESPONDING-SOURCE.md

### Android: LiteRT runtime and Whisper model

- The upstream LiteRT repository identifies the runtime as Apache-2.0 licensed. The Gradle graph contains `com.google.ai.edge.litert:litert:2.3.0` and `litert-gpu:2.3.0`; their exact packaged native payloads and third-party notices still need to be checked.
- The Whisper model repository identifies `litert-community/whisper-tiny` as Apache-2.0. The selected `whisper_tiny_30s_f32.tflite` is pinned to revision `d92f0ee`; its published SHA-256 is `0c8f0e2a1855909a0c027b4ac3c586fdd299e2b47bf1a4fdab51191bca1e0e89`.
- Include the full Apache-2.0 license and required attribution/notices if the model is redistributed. Keep the immutable revision and checksum in the release evidence.

References:
- https://github.com/google-ai-edge/LiteRT/blob/main/LICENSE
- https://huggingface.co/litert-community/whisper-tiny/blob/d92f0ee/whisper_tiny_30s_f32.tflite

### Windows: VLC runtime and vlcj binding

- The current Windows CI artifact `LAPlayer-VLC-3.0.24-runtime-inventory` from run `51001722499` contains 584 files totaling 197,063,123 bytes (about 187.93 MiB): 362 plugin DLLs, 104 locale files, 94 Lua files, 6 MSI-support files, 6 skin files and 11 root/HRTF files. The manifest records relative path, size and SHA-256; it does not identify each plugin's license.
- The staged bundle includes the full VLC player/runtime rather than a deliberately reduced libVLC-only set. Its root includes `vlc.exe`, `axvlc.dll`, `libvlc.dll`, `libvlccore.dll`, `COPYING.txt`, `AUTHORS.txt`, and codec/plugin binaries including AOM, dav1d, avcodec, x264 and x265.
- The Windows Gradle graph also uses `uk.co.caprica:vlcj:4.12.1`. Maven Central's published POM identifies vlcj as GPL v3, and Caprica's official project page states that vlcj is distributed under GPL; it describes a commercial license as an alternative for proprietary distribution. This is a separate release gate from the VLC plugin mix.
- The repository root currently has no `LICENSE` file. Therefore the project has not documented a GPL-compatible project license in the checked tree. Do not infer permission to redistribute a GPL-linked desktop product from the fact that its source repository is public.
- Product-owner decision (2026-12-22): pursue a closed-source/proprietary LAPlayer distribution. Preferred Windows route: obtain and retain an appropriate commercial license for vlcj, then separately resolve the VLC runtime/plugin redistribution terms. Do not switch the product to GPLv3 as the default route. If commercial terms are unavailable or unsuitable, evaluate replacing the GPL-licensed binding/runtime architecture with components compatible with the proprietary product model. A reduced VLC plugin set alone does not solve the vlcj GPL dependency.
- Do not ship the current Windows bundle until the route is selected, exact component licenses are mapped, and the required source/notice package is reviewed by a qualified licensing professional.

References:
- https://central.sonatype.com/artifact/uk.co.caprica/vlcj/4.12.1
- https://www.capricasoftware.co.uk/projects/vlcj
- https://videolan.net/legal.html
- https://github.com/videolan/vlc

### Current audit conclusion

- Android FFmpegKit is a potentially compatible LGPL component, but the exact AAR, transitive native contents and corresponding-source/notice bundle remain unverified.
- LiteRT and the selected Whisper model have Apache-2.0 declarations; required notices still need to be packaged and the exact model binary hash retained.
- Windows has a confirmed GPLv3 vlcj dependency and a full VLC runtime with unresolved module-level licensing. The product-level route is selected as proprietary; commercial vlcj terms and separate VLC/plugin permissions remain unconfirmed. VideoLAN distinguishes the VLC application (GPLv2-or-later, potentially effectively GPLv3 on platforms due to dependencies) from libVLC (LGPLv2-or-later), but this does not clear the actual 584-file Windows bundle without mapping the exact shipped binaries and plugins.
- The public release remains blocked. No license was changed and no public binary was published.


### Product licensing decision — 2026-12-22

- The product owner selected a proprietary/closed-source distribution model for LAPlayer 5 NEXT under Aurionyx Corporation.
- The preferred Windows path is to request and evaluate a commercial vlcj license. This decision is a direction, not proof that a license has been purchased, granted, or covers every use case.
- VLC itself and every redistributed runtime/plugin component remain a separate audit. Do not assume a commercial vlcj license grants rights to VLC binaries or third-party plugins.
- If vlcj commercial terms cannot be obtained or do not fit, evaluate replacing the binding/runtime architecture rather than silently switching the application to GPLv3.
- Keep Windows public distribution blocked until written license terms, VLC/plugin obligations, exact component notices, and any corresponding-source requirements are reviewed and recorded.
- Android remains on its independent dependency audit track; this product-level decision does not clear FFmpegKit, LiteRT, Whisper, or other Android components.


### Updated commercial licensing research — 2026-12-22

- Caprica's current commercial licensing page describes a single-product license. For the general commercial route, the license remains valid while the subscription is maintained. It separately describes a one-time perpetual license for freelancers and other small businesses with gross annual income under GBP 500,000. Caprica states commercial license sales are business-to-business; an individual may qualify for a free license at Caprica's discretion. Eligibility and the correct route for Aurionyx Corporation have not been established.
- The older downloadable “Standard Offer” PDF describes a one-time license and should not be treated as the current universal pricing/terms page. Use the current licensing page and obtain written terms for the named product before relying on any offer.
- A commercial vlcj license is only for vlcj as described in the agreement. It must not be assumed to grant rights to redistribute VLC, libVLC, plugins, codecs, or other bundled components.
- VideoLAN's current VLC repository README states VLC is GPLv2-or-later (and may be effectively GPLv3 on some platforms due to dependencies), while libVLC is LGPLv2-or-later and can be embedded in differently licensed applications subject to the LGPL and the actual dependency licenses. The exact packaged Windows runtime still needs per-file/module review; do not infer the whole bundle is cleared merely because libVLC is LGPL.
- Next step: an authorized representative for the legal entity should review the current commercial terms and, if appropriate, request a written quote/license agreement. No contact or purchase has been initiated from this repository workflow.

Current references:
- https://capricasoftware.co.uk/buy
- https://www.capricasoftware.co.uk/projects/vlcj
- https://github.com/videolan/vlc#license
