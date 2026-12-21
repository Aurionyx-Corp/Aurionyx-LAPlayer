# Third-party licensing audit — LAPlayer 5 NEXT

This is a release-blocking audit note, not a substitute for the final notices shipped with the installers.

## Android: FFmpegKit Audio

The project pins `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.7` in `gradle/libs.versions.toml`.

- Maven Central metadata identifies this artifact as GNU LGPL v3.0.
- Before distribution, include the exact license text and applicable notices from the pinned artifact/source release.
- Verify the final APK contains only the expected LGPL audio build and its transitive native components; do not infer the license of every transitive component from the top-level POM alone.

Reference: https://central.sonatype.com/artifact/dev.ffmpegkit-maintained/ffmpeg-kit-audio/8.1.7

## Windows: VLC runtime

The Windows workflow downloads and stages the VLC 3.0.24 win64 ZIP into the application resources.

- VideoLAN states that VLC is GPLv2-or-later, while libVLC is LGPLv2-or-later.
- VideoLAN also warns that some modules are GPL-licensed; embedding those modules can affect the license obligations of the combined application.
- The currently staged full VLC runtime must be inventoried by plugin/module before public distribution. Do not assume that the whole staged runtime is covered only by the libVLC LGPL.
- Confirm the exact source-code offer, license texts, copyright notices, and any required relinking/replacement materials for the precise binaries shipped.
- Confirm codec/patent obligations for the jurisdictions where installers will be distributed.

References:
- https://github.com/videolan/vlc
- https://docs.videolan.me/vlc-user/desktop/3.0/en/support/faq/legalconcerns.html

## Release gate

- [ ] Generate a complete dependency and native-binary inventory for Android and Windows.
- [ ] Collect the exact license texts and notices for all shipped components.
- [ ] Review whether the bundled Windows VLC modules impose GPL obligations on LAPlayer or whether the runtime can be reduced to a compliant LGPL-only set.
- [ ] Confirm source-code availability/offer and relinking requirements with a qualified licensing reviewer.
- [ ] Include final third-party notices with each public installer and on the release page.

Do not publish public binaries until this audit is completed for the exact artifacts being shipped.
