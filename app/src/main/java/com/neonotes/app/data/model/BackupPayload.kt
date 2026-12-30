package com.neonotes.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "0.2.0",
    val notes: List<Note> = emptyList(),
    val customTags: List<String> = emptyList(),
)
