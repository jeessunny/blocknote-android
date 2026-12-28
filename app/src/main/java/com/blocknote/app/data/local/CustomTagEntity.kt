package com.blocknote.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_tags")
data class CustomTagEntity(
    @PrimaryKey val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)
