package com.example.data.cue

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path

fun CueSheetParser.parse(inputStream: InputStream): ParsedCueSheet {
    return BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
        parseLines(reader.lineSequence())
    }
}

fun CueSheetParser.parseFile(path: Path): ParsedCueSheet {
    return Files.newBufferedReader(path, Charsets.UTF_8).use { reader ->
        parseLines(reader.lineSequence())
    }
}
