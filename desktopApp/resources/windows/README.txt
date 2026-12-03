Self-Contained Windows Native Runtime Staging Directory (Zero Manual PATH Required)
====================================================================================

Place Windows x64 runtime binaries here before running `:desktopApp:packageExe` or
`:desktopApp:packageMsi`:

  desktopApp/resources/windows/vlc/
      libvlc.dll
      libvlccore.dll
      plugins/          (VLC audio_output, audio_filter, codec, access, demux plugins)

  desktopApp/resources/windows/ffmpeg/
      ffmpeg.exe        (Static Windows build for desktop batch audio conversion)

Compose Desktop (`appResourcesRootDir`) bundles everything under `resources/windows/`
into `<InstallDir>/app/resources/` in `.exe` and `.msi` installers automatically.
At runtime `DesktopNativeLocator` injects the resolved VLC path via JNA before
creating `MediaPlayerFactory` and invokes `ffmpeg.exe` by absolute path.
If neither bundled nor system binaries are present, LAPlayer safely falls back to
the built-in JVM Java Sound engine and displays an interactive in-app setup guide.
