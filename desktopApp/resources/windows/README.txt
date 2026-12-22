LAPlayer Windows Native Runtime
================================

The Windows build workflow downloads the official VideoLAN VLC 3.0.24 x64 ZIP,
verifies its SHA-256 checksum, and stages the complete runtime in this directory
before creating the EXE and MSI installers.

Expected packaged layout:
  app/resources/windows/vlc/
      libvlc.dll
      libvlccore.dll
      plugins/
      (remaining files from the official VLC archive, including notices)

DesktopNativeLocator searches this bundled location automatically. If VLC
cannot initialize, LAPlayer keeps the Java Sound fallback available.

VLC is free and open-source software. The bundled distribution includes the
original VideoLAN files and accompanying notices/license documents. VLC contains
components under their respective LGPL/GPL licenses; review those notices and
source-availability obligations before redistributing installers publicly.

FFmpeg is not bundled by this workflow. Audio conversion remains available
only when a compatible FFmpeg executable is separately configured.
