package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long = 0L,
    val mimeType: String = "audio/*",
    val customCoverPath: String? = null,
    val embeddedCoverPath: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val savedPositionMs: Long = 0L,
    val isHidden: Boolean = false,
    val isManualImport: Boolean = false,
    val sourcePath: String = ""
) {
    val displayCoverPath: String?
        get() = customCoverPath ?: embeddedCoverPath
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int = 0
)

@Entity(tableName = "eq_profiles")
data class EqProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bandLevelsJson: String,
    val bassBoostStrength: Int = 0
)

@Entity(tableName = "song_eq")
data class SongEqEntity(
    @PrimaryKey val trackId: Long,
    val enabled: Boolean = true,
    val bandLevelsJson: String,
    val bassBoostStrength: Int = 0
)

@Entity(tableName = "normalization_cache")
data class NormalizationEntity(
    @PrimaryKey val trackId: Long,
    val rmsDbfs: Float,
    val peakDbfs: Float,
    val gainDb: Float,
    val analyzedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lyrics")
data class LyricEntity(
    @PrimaryKey val trackId: Long,
    val rawText: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "error_logs")
data class ErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val trackTitle: String,
    val uriString: String,
    val message: String
)

enum class SortOrder(val label: String) {
    NAME("Nombre"),
    ARTIST("Artista"),
    DURATION("Duración"),
    MOST_PLAYED("Más escuchadas"),
    RECENT("Recientes")
}

enum class ScanScope(val label: String, val description: String) {
    MUSIC_DOWNLOADS(
        "Música y Descargas",
        "Examina las carpetas habituales de Música y Descargas."
    ),
    ALL_AUDIO(
        "Todo el audio",
        "Incluye otros audios del dispositivo, excluyendo tonos, notificaciones, grabaciones y archivos pequeños."
    )
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Desactivar", null),
    MIN_15("15 minutos", 15),
    MIN_30("30 minutos", 30),
    MIN_60("60 minutos", 60),
    END_OF_TRACK("Al terminar la canción", -1)
}
