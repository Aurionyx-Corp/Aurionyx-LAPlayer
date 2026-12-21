package com.example.data.repository

import com.example.data.local.dao.AudioPinDao
import com.example.data.local.entity.AudioPinEntity
import com.example.domain.model.AudioPin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository managing Audio Pins (timestamp bookmarks) and linked LDock PDF documents.
 */
class AudioPinRepository(private val audioPinDao: AudioPinDao) {

    fun getAllPins(): Flow<List<AudioPin>> =
        audioPinDao.getAllPins()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)

    fun getPinsForTrack(trackId: String): Flow<List<AudioPin>> =
        audioPinDao.getPinsForTrack(trackId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)

    fun getLinkedDocumentPins(): Flow<List<AudioPin>> =
        audioPinDao.getLinkedDocumentPins()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)

    suspend fun insertPin(pin: AudioPin): Long = withContext(Dispatchers.IO) {
        audioPinDao.insertPin(AudioPinEntity.fromDomain(pin))
    }

    suspend fun updatePin(pin: AudioPin) = withContext(Dispatchers.IO) {
        audioPinDao.updatePin(AudioPinEntity.fromDomain(pin))
    }

    suspend fun deletePin(pinId: Long) = withContext(Dispatchers.IO) {
        audioPinDao.deletePin(pinId)
    }

    suspend fun getAllPinsDirect(): List<AudioPin> = withContext(Dispatchers.IO) {
        audioPinDao.getAllPinsList().map { it.toDomain() }
    }

    suspend fun restorePins(pins: List<AudioPin>): Int = withContext(Dispatchers.IO) {
        if (pins.isEmpty()) return@withContext 0
        // Include both persisted pins and pins inserted earlier in this same import.
        // Without updating this collection, duplicate entries inside one backup are
        // each compared only with the pre-import database snapshot and can be inserted.
        val seen = audioPinDao.getAllPinsList().toMutableList()
        var insertedCount = 0
        for (pin in pins) {
            val duplicate = seen.any {
                it.trackId == pin.trackId &&
                    kotlin.math.abs(it.timestampMs - pin.timestampMs) < 1000L &&
                    (it.ldockDocUri ?: "") == (pin.ldockDocUri ?: "")
            }
            if (!duplicate) {
                val entity = AudioPinEntity.fromDomain(pin.copy(id = 0))
                audioPinDao.insertPin(entity)
                seen.add(entity)
                insertedCount++
            }
        }
        insertedCount
    }
}
