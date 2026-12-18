package com.example.audio

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.ResonanciaRepository
import com.example.data.ScanScope
import com.example.data.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ScanResult(
    val addedCount: Int,
    val removedCount: Int,
    val totalFound: Int
)

class MediaScanner(
    private val context: Context,
    private val repository: ResonanciaRepository
) {
    private val coverDir: File by lazy {
        File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
    }

    suspend fun scanDeviceLibrary(scope: ScanScope): ScanResult = withContext(Dispatchers.IO) {
        val existingTracks = repository.getAllTracksOnce()
        val existingByUri = existingTracks.associateBy { it.uriString }
        val foundUris = mutableSetOf<String>()
        var addedCount = 0

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Audio.Media.DATA)
        }

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("15000")

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val duration = cursor.getLong(durationCol)
                    val size = cursor.getLong(sizeCol)
                    val relPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val lowerPath = "$relPath/$displayName".lowercase()

                    if (size < 180_000L || duration < 15_000L) continue
                    if (isExcludedSystemAudio(lowerPath)) continue
                    if (scope == ScanScope.MUSIC_DOWNLOADS && !isMusicOrDownloadPath(lowerPath)) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val uriStr = contentUri.toString()
                    foundUris.add(uriStr)

                    val existing = existingByUri[uriStr]
                    if (existing != null) continue

                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val title = rawTitle.ifEmpty {
                        displayName.substringBeforeLast(".").ifEmpty { "Pista sin título" }
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val artist = if (rawArtist.isEmpty() || rawArtist.equals("<unknown>", true)) {
                        "Artista desconocido"
                    } else rawArtist
                    val mime = cursor.getString(mimeCol).orEmpty().ifEmpty { "audio/*" }

                    val coverPath = extractEmbeddedCover(contentUri, "ms_$mediaId")
                    val inserted = repository.insertTrackIgnore(
                        TrackEntity(
                            uriString = uriStr,
                            title = title,
                            artist = artist,
                            durationMs = duration,
                            sizeBytes = size,
                            mimeType = mime,
                            embeddedCoverPath = coverPath,
                            isManualImport = false,
                            sourcePath = relPath
                        )
                    )
                    if (inserted > 0L) addedCount++
                }
            }
        }

        // Remove stale MediaStore records that no longer exist on disk
        var removedCount = 0
        existingTracks.filter { !it.isManualImport && !it.isHidden }.forEach { track ->
            if (track.uriString !in foundUris) {
                val stillAccessible = runCatching {
                    context.contentResolver.openAssetFileDescriptor(Uri.parse(track.uriString), "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (!stillAccessible) {
                    repository.deleteTrackRecord(track.id)
                    removedCount++
                }
            }
        }

        ScanResult(addedCount = addedCount, removedCount = removedCount, totalFound = foundUris.size)
    }

    suspend fun importDocumentUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            val existing = repository.getTrackByUri(uriStr)
            if (existing != null) {
                if (existing.isHidden) {
                    repository.updateTrack(existing.copy(isHidden = false))
                    count++
                }
                return@forEach
            }

            val fallbackName = queryDisplayName(uri) ?: "Audio importado"
            val fallbackSize = querySize(uri)
            val mime = context.contentResolver.getType(uri) ?: "audio/*"

            var title = fallbackName.substringBeforeLast(".").ifBlank { "Audio importado" }
            var artist = "Artista desconocido"
            var durationMs = 0L
            var embeddedCover: String? = null

            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotEmpty() }?.let { title = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", true) }
                    ?.let { artist = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { durationMs = it }
                val artBytes = mmr.embeddedPicture
                if (artBytes != null && artBytes.isNotEmpty()) {
                    embeddedCover = saveCoverBytes(artBytes, "imp_${uriStr.hashCode()}")
                }
            } catch (_: Exception) {
                // Keep fallback metadata
            } finally {
                runCatching { mmr.release() }
            }

            val id = repository.insertTrackIgnore(
                TrackEntity(
                    uriString = uriStr,
                    title = title,
                    artist = artist,
                    durationMs = durationMs,
                    sizeBytes = fallbackSize,
                    mimeType = mime,
                    embeddedCoverPath = embeddedCover,
                    isManualImport = true,
                    sourcePath = fallbackName
                )
            )
            if (id > 0L) count++
        }
        count
    }

    suspend fun importCustomCover(trackId: Long, imageUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(imageUri) ?: return@withContext null
            val bytes = input.use { it.readBytes() }
            val path = saveCoverBytes(bytes, "custom_$trackId", maxSize = 900)
            if (path != null) {
                repository.updateCustomCover(trackId, path)
            }
            path
        }.getOrNull()
    }

    fun copyCoverForTrack(sourcePath: String?, newKey: String): String? {
        if (sourcePath.isNullOrBlank()) return null
        val src = File(sourcePath)
        if (!src.exists()) return null
        return runCatching {
            val dest = File(coverDir, "$newKey.jpg")
            src.copyTo(dest, overwrite = true)
            dest.absolutePath
        }.getOrNull()
    }

    suspend fun extractEmbeddedCover(uri: Uri, key: String): String? = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val bytes = mmr.embeddedPicture ?: return@withContext null
            saveCoverBytes(bytes, key)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun saveCoverBytes(bytes: ByteArray, key: String, maxSize: Int = 640): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            val outFile = File(coverDir, "${key.replace(Regex("[^a-zA-Z0-9_]"), "_")}.jpg")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun querySize(uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    private fun isExcludedSystemAudio(lowerPath: String): Boolean {
        val blocked = listOf(
            "/ringtones", "/notifications", "/alarms", "/recordings",
            "whatsapp audio", "whatsapp voice", "/voicerecorder",
            "/call recordings", "/soundrecorder", "telegram audio/ptt"
        )
        return blocked.any { lowerPath.contains(it) }
    }

    private fun isMusicOrDownloadPath(lowerPath: String): Boolean {
        return lowerPath.contains("music") ||
            lowerPath.contains("música") ||
            lowerPath.contains("download") ||
            lowerPath.contains("descargas") ||
            lowerPath.contains("resonancia")
    }
}
