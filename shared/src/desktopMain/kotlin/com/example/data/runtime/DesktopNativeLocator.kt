package com.example.data.runtime

import com.sun.jna.NativeLibrary
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

data class VlcProbeResult(
    val available: Boolean,
    val libraryDirectory: String?,
    val pluginsDirectory: String?,
    val sourceDetail: String
)

data class FfmpegProbeResult(
    val available: Boolean,
    val executablePath: String?,
    val sourceDetail: String
)

object DesktopNativeLocator {

    fun isWindowsOs(osName: String = System.getProperty("os.name").orEmpty()): Boolean {
        return osName.lowercase().contains("win")
    }

    fun bundledResourcesRoots(): List<Path> {
        val candidates = mutableListOf<Path>()
        System.getProperty("compose.application.resources.dir")
            ?.takeIf { it.isNotBlank() }
            ?.let { candidates.add(Paths.get(it)) }
        return candidates.filter { Files.exists(it) }
    }

    fun probeVlc(
        customDir: String? = null,
        extraRoots: List<Path> = emptyList(),
        windowsOs: Boolean = isWindowsOs(),
        pathEnv: String? = System.getenv("PATH")
    ): VlcProbeResult {
        val orderedCandidates = linkedSetOf<Path>()

        (bundledResourcesRoots() + extraRoots).forEach { root ->
            orderedCandidates.add(root.resolve("vlc"))
            orderedCandidates.add(root.resolve("windows").resolve("vlc"))
            orderedCandidates.add(root)
        }

        customDir?.takeIf { it.isNotBlank() }?.let { raw ->
            val p = Paths.get(raw)
            orderedCandidates.add(p)
            orderedCandidates.add(p.resolve("vlc"))
        }

        if (windowsOs) {
            listOf(
                """C:\Program Files\VideoLAN\VLC""",
                """C:\Program Files (x86)\VideoLAN\VLC"""
            ).forEach { orderedCandidates.add(Paths.get(it)) }
        } else {
            listOf(
                "/usr/lib/x86_64-linux-gnu",
                "/usr/lib64",
                "/usr/lib",
                "/usr/local/lib",
                "/Applications/VLC.app/Contents/MacOS/lib"
            ).forEach { orderedCandidates.add(Paths.get(it)) }
        }

        pathEnv.orEmpty()
            .split(File.pathSeparatorChar)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { orderedCandidates.add(Paths.get(it)) }

        for (candidate in orderedCandidates) {
            val validated = validateVlcDirectory(candidate, windowsOs)
            if (validated != null) {
                return validated
            }
        }

        return VlcProbeResult(
            available = false,
            libraryDirectory = null,
            pluginsDirectory = null,
            sourceDetail = if (windowsOs) "libvlc.dll not found" else "libvlc shared library not found"
        )
    }

    fun validateVlcDirectory(directory: Path, windowsOs: Boolean = isWindowsOs()): VlcProbeResult? {
        if (!Files.exists(directory) || !Files.isDirectory(directory)) return null

        if (windowsOs) {
            val libVlc = directory.resolve("libvlc.dll")
            val pluginsDir = directory.resolve("plugins")
            val hasDll = Files.isRegularFile(libVlc)
            val hasPlugins = Files.isDirectory(pluginsDir)
            if (!hasDll) return null
            return VlcProbeResult(
                available = true,
                libraryDirectory = directory.toAbsolutePath().toString(),
                pluginsDirectory = if (hasPlugins) pluginsDir.toAbsolutePath().toString() else null,
                sourceDetail = "Found libvlc.dll in ${directory.toAbsolutePath()}"
            )
        }

        val unixLibNames = listOf("libvlc.so", "libvlc.so.5", "libvlc.dylib")
        val foundLib = unixLibNames.firstOrNull { Files.exists(directory.resolve(it)) } ?: return null
        val candidatePlugins = listOf(
            directory.resolve("plugins"),
            directory.resolve("vlc/plugins")
        ).firstOrNull { Files.isDirectory(it) }

        return VlcProbeResult(
            available = true,
            libraryDirectory = directory.toAbsolutePath().toString(),
            pluginsDirectory = candidatePlugins?.toAbsolutePath()?.toString(),
            sourceDetail = "Found $foundLib in ${directory.toAbsolutePath()}"
        )
    }

    fun injectVlcSearchPath(libraryDirectory: String?) {
        val clean = libraryDirectory?.trim()?.takeIf { it.isNotEmpty() } ?: return
        runCatching {
            NativeLibrary.addSearchPath("libvlc", clean)
            NativeLibrary.addSearchPath("libvlccore", clean)
        }
    }

    fun probeFfmpeg(
        customPathOrDir: String? = null,
        extraRoots: List<Path> = emptyList(),
        windowsOs: Boolean = isWindowsOs(),
        pathEnv: String? = System.getenv("PATH")
    ): FfmpegProbeResult {
        val exeName = if (windowsOs) "ffmpeg.exe" else "ffmpeg"
        val orderedCandidates = linkedSetOf<Path>()

        (bundledResourcesRoots() + extraRoots).forEach { root ->
            orderedCandidates.add(root.resolve("ffmpeg").resolve(exeName))
            orderedCandidates.add(root.resolve("windows").resolve("ffmpeg").resolve(exeName))
            orderedCandidates.add(root.resolve(exeName))
        }

        customPathOrDir?.takeIf { it.isNotBlank() }?.let { raw ->
            val p = Paths.get(raw)
            orderedCandidates.add(p)
            orderedCandidates.add(p.resolve(exeName))
            orderedCandidates.add(p.resolve("bin").resolve(exeName))
        }

        if (windowsOs) {
            listOf(
                """C:\ffmpeg\bin\$exeName""",
                """C:\Program Files\ffmpeg\bin\$exeName"""
            ).forEach { orderedCandidates.add(Paths.get(it)) }
        } else {
            listOf(
                "/usr/bin/$exeName",
                "/usr/local/bin/$exeName",
                "/opt/homebrew/bin/$exeName"
            ).forEach { orderedCandidates.add(Paths.get(it)) }
        }

        pathEnv.orEmpty()
            .split(File.pathSeparatorChar)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { orderedCandidates.add(Paths.get(it).resolve(exeName)) }

        for (candidate in orderedCandidates) {
            if (Files.isRegularFile(candidate)) {
                val abs = candidate.toAbsolutePath().toString()
                return FfmpegProbeResult(
                    available = true,
                    executablePath = abs,
                    sourceDetail = "Found $exeName at $abs"
                )
            }
        }

        return FfmpegProbeResult(
            available = false,
            executablePath = null,
            sourceDetail = "$exeName not found"
        )
    }
}
