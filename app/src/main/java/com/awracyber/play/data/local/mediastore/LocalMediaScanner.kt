package com.awracyber.play.data.local.mediastore

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.util.TimeFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalMediaScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: UserPreferencesDataStore
) {
    private val supportedAudioExts = setOf("mp3", "aac", "wav", "flac", "m4a", "ogg")
    private val supportedVideoExts = setOf("mp4", "mkv", "webm", "3gp")

    suspend fun scanAudio(): List<MediaItem> = withContext(Dispatchers.IO) {
        val selectedFolders = prefs.settingsFlow.first().selectedMusicFolderUris
        if (selectedFolders.isNotEmpty()) {
            val manualItems = mutableListOf<MediaItem>()
            for (uriStr in selectedFolders) {
                runCatching {
                    manualItems.addAll(scanSafTreeFolder(Uri.parse(uriStr)))
                }
            }
            if (manualItems.isNotEmpty()) return@withContext manualItems
        }

        val items = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 1000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val path = cursor.getString(dataCol)
                    val ext = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
                    if (ext.isNotEmpty() && ext !in supportedAudioExts) continue

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumId = cursor.getLong(albumIdCol)
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val folder = path?.let { File(it).parentFile?.name } ?: "Audio"

                    items.add(
                        MediaItem(
                            id = "local_audio_$id",
                            title = cursor.getString(titleCol) ?: "Unknown Track",
                            artistOrChannel = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Unknown Artist",
                            durationMs = durationMs,
                            durationText = TimeFormatters.formatDuration(durationMs),
                            thumbnailUrl = albumArtUri,
                            mediaUri = contentUri.toString(),
                            isVideo = false,
                            isRemote = false,
                            sizeBytes = cursor.getLong(sizeCol),
                            folderName = folder,
                            filePath = path,
                            mimeType = cursor.getString(mimeCol),
                            dateAddedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        }
        items
    }

    private fun scanSafTreeFolder(treeUri: Uri): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val folderDisplay = treeDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder Lagu" }

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

            while (cursor.moveToNext()) {
                val docId = cursor.getString(idCol)
                val name = cursor.getString(nameCol) ?: continue
                val mime = cursor.getString(mimeCol).orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase()
                if (!mime.startsWith("audio/") && ext !in supportedAudioExts) continue

                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                var title = name.substringBeforeLast('.')
                var artist = folderDisplay
                var durationMs = 0L

                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(context, docUri)
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                    durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    mmr.release()
                }

                result.add(
                    MediaItem(
                        id = "saf_${docUri.toString().hashCode()}",
                        title = title,
                        artistOrChannel = artist,
                        durationMs = durationMs,
                        durationText = TimeFormatters.formatDuration(durationMs),
                        thumbnailUrl = null,
                        mediaUri = docUri.toString(),
                        isVideo = false,
                        isRemote = false,
                        sizeBytes = cursor.getLong(sizeCol),
                        folderName = folderDisplay,
                        mimeType = mime
                    )
                )
            }
        }
        return result
    }

    suspend fun scanVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val path = cursor.getString(dataCol)
                    val ext = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
                    if (ext.isNotEmpty() && ext !in supportedVideoExts) continue

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val folder = path?.let { File(it).parentFile?.name } ?: "Videos"
                    val subtitleUri = findSidecarSubtitle(path)

                    items.add(
                        MediaItem(
                            id = "local_video_$id",
                            title = cursor.getString(titleCol) ?: "Video",
                            artistOrChannel = folder,
                            durationMs = durationMs,
                            durationText = TimeFormatters.formatDuration(durationMs),
                            thumbnailUrl = contentUri.toString(),
                            mediaUri = contentUri.toString(),
                            isVideo = true,
                            isRemote = false,
                            sizeBytes = cursor.getLong(sizeCol),
                            folderName = folder,
                            filePath = path,
                            subtitleUri = subtitleUri,
                            mimeType = cursor.getString(mimeCol),
                            dateAddedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        }
        items
    }

    private fun findSidecarSubtitle(videoPath: String?): String? {
        if (videoPath.isNullOrBlank()) return null
        val videoFile = File(videoPath)
        val baseName = videoFile.nameWithoutExtension
        val parent = videoFile.parentFile ?: return null
        val candidates = listOf("$baseName.srt", "$baseName.vtt")
        for (name in candidates) {
            val subFile = File(parent, name)
            if (subFile.exists() && subFile.canRead()) {
                return Uri.fromFile(subFile).toString()
            }
        }
        return null
    }
}
