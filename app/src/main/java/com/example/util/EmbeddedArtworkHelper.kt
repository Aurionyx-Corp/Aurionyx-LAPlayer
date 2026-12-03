package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream

/**
 * High-performance helper to check whether an audio file contains embedded artwork tags
 * (ID3 APIC, MP4/M4A covr, FLAC picture block, or OGG METADATA_BLOCK_PICTURE)
 * before calling MediaMetadataRetriever.embeddedPicture.
 *
 * This prevents Android's native C++ MediaMetadataRetrieverJNI from logging:
 * "E/MediaMetadataRetrieverJNI: getEmbeddedPicture: Call to getEmbeddedPicture failed."
 * whenever an audio file has no embedded picture.
 */
object EmbeddedArtworkHelper {

    // Common embedded artwork tag signatures in audio headers
    private val APIC_BYTES = byteArrayOf('A'.code.toByte(), 'P'.code.toByte(), 'I'.code.toByte(), 'C'.code.toByte())
    private val PIC_BYTES = byteArrayOf('P'.code.toByte(), 'I'.code.toByte(), 'C'.code.toByte(), ' '.code.toByte())
    private val COVR_BYTES = byteArrayOf('c'.code.toByte(), 'o'.code.toByte(), 'v'.code.toByte(), 'r'.code.toByte())
    private val VORBIS_PIC_BYTES = "METADATA_BLOCK_PICTURE".toByteArray(Charsets.US_ASCII)
    private val IMAGE_JPEG_BYTES = "image/jp".toByteArray(Charsets.US_ASCII)
    private val IMAGE_PNG_BYTES = "image/pn".toByteArray(Charsets.US_ASCII)

    fun hasEmbeddedArtwork(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return try {
            openStream(context, uriString)?.use { stream ->
                inspectStreamForArtwork(stream)
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun openStream(context: Context, uriString: String): InputStream? {
        return try {
            if (uriString.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(uriString))
            } else if (uriString.startsWith("file://")) {
                val path = Uri.parse(uriString).path ?: return null
                val file = File(path)
                if (file.exists() && file.canRead()) file.inputStream() else null
            } else {
                val file = File(uriString)
                if (file.exists() && file.canRead()) file.inputStream() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun inspectStreamForArtwork(stream: InputStream): Boolean {
        // Read the first 96 KB of header metadata
        val buffer = ByteArray(96 * 1024)
        var totalRead = 0
        while (totalRead < buffer.size) {
            val bytesRead = stream.read(buffer, totalRead, buffer.size - totalRead)
            if (bytesRead <= 0) break
            totalRead += bytesRead
        }
        if (totalRead < 4) return false

        // 1. Check ID3v2 header (starts with "ID3")
        if (buffer[0] == 'I'.code.toByte() && buffer[1] == 'D'.code.toByte() && buffer[2] == '3'.code.toByte()) {
            return containsBytes(buffer, totalRead, APIC_BYTES) ||
                   containsBytes(buffer, totalRead, PIC_BYTES) ||
                   containsBytes(buffer, totalRead, IMAGE_JPEG_BYTES) ||
                   containsBytes(buffer, totalRead, IMAGE_PNG_BYTES)
        }

        // 2. Check FLAC header (starts with "fLaC")
        if (buffer[0] == 'f'.code.toByte() && buffer[1] == 'L'.code.toByte() && buffer[2] == 'a'.code.toByte() && buffer[3] == 'C'.code.toByte()) {
            return checkFlacPictureBlock(buffer, totalRead) ||
                   containsBytes(buffer, totalRead, IMAGE_JPEG_BYTES) ||
                   containsBytes(buffer, totalRead, IMAGE_PNG_BYTES)
        }

        // 3. Check M4A / MP4 / AAC (check for 'covr' atom or 'ftyp' container)
        if (containsBytes(buffer, totalRead, COVR_BYTES)) {
            return true
        }

        // 4. Check OGG / Vorbis comments (METADATA_BLOCK_PICTURE or image MIME)
        if (containsBytes(buffer, totalRead, VORBIS_PIC_BYTES) ||
            containsBytes(buffer, totalRead, IMAGE_JPEG_BYTES) ||
            containsBytes(buffer, totalRead, IMAGE_PNG_BYTES)) {
            return true
        }

        return false
    }

    private fun checkFlacPictureBlock(buffer: ByteArray, length: Int): Boolean {
        var offset = 4 // skip "fLaC"
        while (offset + 4 <= length) {
            val headerByte = buffer[offset].toInt() and 0xFF
            val isLast = (headerByte and 0x80) != 0
            val blockType = headerByte and 0x7F

            if (blockType == 6) { // Block type 6 = PICTURE in FLAC specification
                return true
            }

            val blockSize = ((buffer[offset + 1].toInt() and 0xFF) shl 16) or
                    ((buffer[offset + 2].toInt() and 0xFF) shl 8) or
                    (buffer[offset + 3].toInt() and 0xFF)

            offset += 4 + blockSize
            if (isLast || blockSize <= 0) break
        }
        return false
    }

    private fun containsBytes(source: ByteArray, length: Int, target: ByteArray): Boolean {
        if (target.isEmpty() || length < target.size) return false
        val maxI = length - target.size
        for (i in 0..maxI) {
            if (source[i] == target[0]) {
                var match = true
                for (j in 1 until target.size) {
                    if (source[i + j] != target[j]) {
                        match = false
                        break
                    }
                }
                if (match) return true
            }
        }
        return false
    }
}
