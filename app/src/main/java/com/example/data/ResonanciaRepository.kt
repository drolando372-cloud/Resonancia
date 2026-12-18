package com.example.data

import kotlinx.coroutines.flow.Flow

class ResonanciaRepository(private val db: ResonanciaDatabase) {
    private val trackDao = db.trackDao()
    private val playlistDao = db.playlistDao()
    private val audioLabDao = db.audioLabDao()
    private val lyricsAndLogDao = db.lyricsAndLogDao()

    val visibleTracks: Flow<List<TrackEntity>> = trackDao.observeVisibleTracks()
    val hiddenTracks: Flow<List<TrackEntity>> = trackDao.observeHiddenTracks()
    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observePlaylists()
    val playlistRefs: Flow<List<PlaylistTrackCrossRef>> = playlistDao.observeAllRefs()
    val eqProfiles: Flow<List<EqProfileEntity>> = audioLabDao.observeEqProfiles()
    val songEqs: Flow<List<SongEqEntity>> = audioLabDao.observeAllSongEq()
    val normalizations: Flow<List<NormalizationEntity>> = audioLabDao.observeNormalizations()
    val errorLogs: Flow<List<ErrorLogEntity>> = lyricsAndLogDao.observeErrorLogs()

    suspend fun getAllTracksOnce(): List<TrackEntity> = trackDao.getAllTracksOnce()
    suspend fun getTrackById(id: Long): TrackEntity? = trackDao.getTrackById(id)
    suspend fun getTrackByUri(uri: String): TrackEntity? = trackDao.getTrackByUri(uri)

    suspend fun insertTrackIgnore(track: TrackEntity): Long = trackDao.insertIgnore(track)
    suspend fun updateTrack(track: TrackEntity) = trackDao.update(track)
    suspend fun setFavorite(id: Long, fav: Boolean) = trackDao.setFavorite(id, fav)
    suspend fun updateMetadata(id: Long, title: String, artist: String) = trackDao.updateMetadata(id, title, artist)
    suspend fun updateCustomCover(id: Long, path: String?) = trackDao.updateCustomCover(id, path)
    suspend fun updateEmbeddedCover(id: Long, path: String?) = trackDao.updateEmbeddedCover(id, path)
    suspend fun recordPlay(id: Long) = trackDao.recordPlay(id, System.currentTimeMillis())
    suspend fun updateSavedPosition(id: Long, posMs: Long) = trackDao.updateSavedPosition(id, posMs)

    suspend fun hideTracks(ids: List<Long>) {
        if (ids.isEmpty()) return
        trackDao.hideTracks(ids)
        playlistDao.removeTracksEverywhere(ids)
    }

    suspend fun deleteTrackRecord(id: Long) {
        trackDao.deleteById(id)
        playlistDao.removeTracksEverywhere(listOf(id))
        audioLabDao.deleteSongEq(id)
        audioLabDao.deleteNormalization(id)
        lyricsAndLogDao.deleteLyrics(id)
    }

    suspend fun restoreAllHidden() = trackDao.restoreAllHidden()

    suspend fun createPlaylist(name: String): Long = playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    suspend fun deletePlaylist(id: Long) {
        playlistDao.clearPlaylistRefs(id)
        playlistDao.deletePlaylist(id)
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        trackIds.forEachIndexed { idx, trackId ->
            playlistDao.addTrackToPlaylist(
                PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = idx)
            )
        }
    }

    suspend fun removeTracksFromPlaylist(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        playlistDao.removeTracksFromPlaylist(playlistId, trackIds)
    }

    suspend fun saveEqProfile(name: String, levels: List<Int>, bassBoost: Int): Long =
        audioLabDao.insertEqProfile(
            EqProfileEntity(
                name = name.trim(),
                bandLevelsJson = levels.joinToString(","),
                bassBoostStrength = bassBoost
            )
        )

    suspend fun deleteEqProfile(id: Long) = audioLabDao.deleteEqProfile(id)

    suspend fun getSongEq(trackId: Long): SongEqEntity? = audioLabDao.getSongEq(trackId)
    suspend fun saveSongEq(trackId: Long, enabled: Boolean, levels: List<Int>, bassBoost: Int) {
        audioLabDao.upsertSongEq(
            SongEqEntity(
                trackId = trackId,
                enabled = enabled,
                bandLevelsJson = levels.joinToString(","),
                bassBoostStrength = bassBoost
            )
        )
    }

    suspend fun removeSongEq(trackId: Long) = audioLabDao.deleteSongEq(trackId)

    suspend fun getNormalization(trackId: Long): NormalizationEntity? = audioLabDao.getNormalization(trackId)
    suspend fun saveNormalization(entity: NormalizationEntity) = audioLabDao.upsertNormalization(entity)

    fun observeLyrics(trackId: Long): Flow<LyricEntity?> = lyricsAndLogDao.observeLyrics(trackId)
    suspend fun getLyrics(trackId: Long): LyricEntity? = lyricsAndLogDao.getLyrics(trackId)
    suspend fun saveLyrics(trackId: Long, rawText: String) {
        lyricsAndLogDao.upsertLyrics(LyricEntity(trackId = trackId, rawText = rawText))
    }

    suspend fun logError(trackTitle: String, uriString: String, message: String) {
        lyricsAndLogDao.insertErrorLog(
            ErrorLogEntity(
                trackTitle = trackTitle,
                uriString = uriString,
                message = message
            )
        )
    }

    suspend fun clearErrorLogs() = lyricsAndLogDao.clearErrorLogs()
}
