package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        EqProfileEntity::class,
        SongEqEntity::class,
        NormalizationEntity::class,
        LyricEntity::class,
        ErrorLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ResonanciaDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun audioLabDao(): AudioLabDao
    abstract fun lyricsAndLogDao(): LyricsAndLogDao

    companion object {
        @Volatile
        private var instance: ResonanciaDatabase? = null

        fun getInstance(context: Context): ResonanciaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ResonanciaDatabase::class.java,
                    "resonancia.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
