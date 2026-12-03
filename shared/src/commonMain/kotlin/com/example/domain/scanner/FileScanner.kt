package com.example.domain.scanner

import com.example.domain.model.Track

interface FileScanner {
    suspend fun scanLibrary(roots: List<String> = emptyList()): List<Track>
    suspend fun scanFolder(folderLocation: String): List<Track>
    suspend fun verifyTrackExists(uriOrPath: String): Boolean
}
