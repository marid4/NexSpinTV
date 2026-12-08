package com.awracyber.play.domain.model

data class MediaItem(
    val id: String,
    val title: String,
    val artistOrChannel: String,
    val durationMs: Long,
    val durationText: String,
    val thumbnailUrl: String?,
    val mediaUri: String,
    val isVideo: Boolean,
    val isRemote: Boolean,
    val videoId: String? = null,
    val viewCountText: String? = null,
    val category: String? = null,
    val sizeBytes: Long = 0L,
    val folderName: String? = null,
    val filePath: String? = null,
    val subtitleUri: String? = null,
    val mimeType: String? = null,
    val dateAddedSec: Long = 0L
)
