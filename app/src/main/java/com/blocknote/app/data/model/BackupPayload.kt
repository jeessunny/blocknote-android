package com.blocknote.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "0.1.4",
    val notes: List<Note> = emptyList(),
    val customTags: List<String> = emptyList(),
)
