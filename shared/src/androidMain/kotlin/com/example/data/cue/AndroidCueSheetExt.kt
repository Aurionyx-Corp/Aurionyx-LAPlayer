package com.example.data.cue

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

fun CueSheetParser.parse(inputStream: InputStream): ParsedCueSheet {
    return BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
        parseLines(reader.lineSequence())
    }
}
