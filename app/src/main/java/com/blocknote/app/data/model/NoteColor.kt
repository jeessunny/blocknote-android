package com.blocknote.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class NoteColor(val key: String, val label: String) {
    BUTTER("butter", "Butter"),
    MINT("mint", "Mint"),
    CORAL("coral", "Coral"),
    SKY("sky", "Sky"),
    WHITE("white", "Paper");

    companion object {
        fun fromKey(key: String?): NoteColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: BUTTER
    }
}
