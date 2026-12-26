package com.typewriter.notes.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class,
        CategoryEntity::class,
        LabelEntity::class,
        NoteLabelCrossRef::class
    ],
    version = 1,
    exportSchema = true
)
abstract class TypecraftDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao
    abstract fun categoryDao(): CategoryDao
    abstract fun labelDao(): LabelDao

    companion object {
        private const val DATABASE_NAME = "typecraft_notes.db"

        @Volatile
        private var instance: TypecraftDatabase? = null

        fun getInstance(context: Context): TypecraftDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TypecraftDatabase::class.java,
                    DATABASE_NAME
                ).build().also { db ->
                    instance = db
                }
            }
        }
    }
}
