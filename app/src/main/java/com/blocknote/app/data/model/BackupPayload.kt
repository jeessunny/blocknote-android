package com.blocknote.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "2.4.0",
    val notes: List<Note> = emptyList(),
    val customTags: List<String> = emptyList(),
)
