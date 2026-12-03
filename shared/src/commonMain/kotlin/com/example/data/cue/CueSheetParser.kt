package com.example.data.cue

import com.example.domain.model.CueTrack

data class ParsedCueSheet(
    val albumTitle: String,
    val albumPerformer: String,
    val audioFileName: String,
    val tracks: List<CueTrack>
)

object CueSheetParser {

    fun parseText(cueContent: String): ParsedCueSheet {
        return parseLines(cueContent.lineSequence())
    }

    fun parseLines(lines: Sequence<String>): ParsedCueSheet {
        var albumTitle = "Unknown Album"
        var albumPerformer = "Unknown Artist"
        var audioFileName = ""

        val cueTracks = mutableListOf<CueTrack>()
        var currentTrackNumber = 1
        var currentTrackTitle = ""
        var currentTrackPerformer = ""
        var currentTrackStartMs = 0L

        lines.forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("PERFORMER", ignoreCase = true) -> {
                    val value = extractQuotedOrRest(trimmed.substring(9).trim())
                    if (cueTracks.isEmpty()) {
                        albumPerformer = value
                    } else {
                        currentTrackPerformer = value
                    }
                }
                trimmed.startsWith("TITLE", ignoreCase = true) -> {
                    val value = extractQuotedOrRest(trimmed.substring(5).trim())
                    if (cueTracks.isEmpty()) {
                        albumTitle = value
                    } else {
                        currentTrackTitle = value
                    }
                }
                trimmed.startsWith("FILE", ignoreCase = true) -> {
                    audioFileName = extractQuotedOrRest(trimmed.substring(4).trim())
                }
                trimmed.startsWith("TRACK", ignoreCase = true) -> {
                    if (currentTrackTitle.isNotEmpty()) {
                        cueTracks.add(
                            CueTrack(
                                trackNumber = currentTrackNumber,
                                title = currentTrackTitle,
                                performer = if (currentTrackPerformer.isNotEmpty()) currentTrackPerformer else albumPerformer,
                                startOffsetMs = currentTrackStartMs
                            )
                        )
                    }
                    val parts = trimmed.split("\\s+".toRegex())
                    currentTrackNumber = parts.getOrNull(1)?.toIntOrNull() ?: (cueTracks.size + 1)
                    currentTrackTitle = ""
                    currentTrackPerformer = ""
                    currentTrackStartMs = 0L
                }
                trimmed.startsWith("INDEX 01", ignoreCase = true) -> {
                    val timeStr = trimmed.substring(8).trim()
                    currentTrackStartMs = parseCueTimestamp(timeStr)
                }
            }
        }

        if (currentTrackTitle.isNotEmpty()) {
            cueTracks.add(
                CueTrack(
                    trackNumber = currentTrackNumber,
                    title = currentTrackTitle,
                    performer = if (currentTrackPerformer.isNotEmpty()) currentTrackPerformer else albumPerformer,
                    startOffsetMs = currentTrackStartMs
                )
            )
        }

        val finalTracks = cueTracks.mapIndexed { index, track ->
            val nextTrack = cueTracks.getOrNull(index + 1)
            track.copy(endOffsetMs = nextTrack?.startOffsetMs)
        }

        return ParsedCueSheet(
            albumTitle = albumTitle,
            albumPerformer = albumPerformer,
            audioFileName = audioFileName,
            tracks = finalTracks
        )
    }

    private fun extractQuotedOrRest(text: String): String {
        if (text.startsWith("\"") && text.indexOf("\"", startIndex = 1) != -1) {
            val endIdx = text.indexOf("\"", startIndex = 1)
            return text.substring(1, endIdx)
        }
        return text.split("\\s+".toRegex()).firstOrNull() ?: text
    }

    private fun parseCueTimestamp(timeStr: String): Long {
        val parts = timeStr.split(":")
        if (parts.size >= 2) {
            val minutes = parts[0].toLongOrNull() ?: 0L
            val seconds = parts[1].toLongOrNull() ?: 0L
            val frames = if (parts.size >= 3) parts[2].toLongOrNull() ?: 0L else 0L
            return (minutes * 60 * 1000L) + (seconds * 1000L) + (frames * 1000L / 75L)
        }
        return 0L
    }
}
