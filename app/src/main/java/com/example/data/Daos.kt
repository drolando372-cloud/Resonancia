package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isHidden = 0 ORDER BY LOWER(title) ASC")
    fun observeVisibleTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isHidden = 1 ORDER BY LOWER(title) ASC")
    fun observeHiddenTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE uriString = :uri LIMIT 1")
    suspend fun getTrackByUri(uri: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(track: TrackEntity): Long

    @Update
    suspend fun update(track: TrackEntity)

    @Query("UPDATE tracks SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Query("UPDATE tracks SET title = :title, artist = :artist WHERE id = :id")
    suspend fun updateMetadata(id: Long, title: String, artist: String)

    @Query("UPDATE tracks SET customCoverPath = :path WHERE id = :id")
    suspend fun updateCustomCover(id: Long, path: String?)

    @Query("UPDATE tracks SET embeddedCoverPath = :path WHERE id = :id")
    suspend fun updateEmbeddedCover(id: Long, path: String?)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :now WHERE id = :id")
    suspend fun recordPlay(id: Long, now: Long)

    @Query("UPDATE tracks SET savedPositionMs = :pos WHERE id = :id")
    suspend fun updateSavedPosition(id: Long, pos: Long)

    @Query("UPDATE tracks SET isHidden = 1 WHERE id IN (:ids)")
    suspend fun hideTracks(ids: List<Long>)

    @Query("UPDATE tracks SET isHidden = 0")
    suspend fun restoreAllHidden()

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY position ASC")
    fun observeAllRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id")
    suspend fun clearPlaylistRefs(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId IN (:trackIds)")
    suspend fun removeTracksFromPlaylist(playlistId: Long, trackIds: List<Long>)

    @Query("DELETE FROM playlist_tracks WHERE trackId IN (:trackIds)")
    suspend fun removeTracksEverywhere(trackIds: List<Long>)
}

@Dao
interface AudioLabDao {
    @Query("SELECT * FROM eq_profiles ORDER BY id ASC")
    fun observeEqProfiles(): Flow<List<EqProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEqProfile(profile: EqProfileEntity): Long

    @Query("DELETE FROM eq_profiles WHERE id = :id")
    suspend fun deleteEqProfile(id: Long)

    @Query("SELECT * FROM song_eq")
    fun observeAllSongEq(): Flow<List<SongEqEntity>>

    @Query("SELECT * FROM song_eq WHERE trackId = :trackId LIMIT 1")
    suspend fun getSongEq(trackId: Long): SongEqEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongEq(songEq: SongEqEntity)

    @Query("DELETE FROM song_eq WHERE trackId = :trackId")
    suspend fun deleteSongEq(trackId: Long)

    @Query("SELECT * FROM normalization_cache")
    fun observeNormalizations(): Flow<List<NormalizationEntity>>

    @Query("SELECT * FROM normalization_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getNormalization(trackId: Long): NormalizationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNormalization(entity: NormalizationEntity)

    @Query("DELETE FROM normalization_cache WHERE trackId = :trackId")
    suspend fun deleteNormalization(trackId: Long)
}

@Dao
interface LyricsAndLogDao {
    @Query("SELECT * FROM lyrics WHERE trackId = :trackId LIMIT 1")
    fun observeLyrics(trackId: Long): Flow<LyricEntity?>

    @Query("SELECT * FROM lyrics WHERE trackId = :trackId LIMIT 1")
    suspend fun getLyrics(trackId: Long): LyricEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyric: LyricEntity)

    @Query("DELETE FROM lyrics WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: Long)

    @Query("SELECT * FROM error_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeErrorLogs(): Flow<List<ErrorLogEntity>>

    @Insert
    suspend fun insertErrorLog(log: ErrorLogEntity)

    @Query("DELETE FROM error_logs")
    suspend fun clearErrorLogs()
}
