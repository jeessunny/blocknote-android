package com.blocknote.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NoteEntity::class, CustomTagEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class BlockNoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        private const val DB_NAME = "blocknote.db"

        @Volatile
        private var instance: BlockNoteDatabase? = null

        fun getInstance(context: Context): BlockNoteDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BlockNoteDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
