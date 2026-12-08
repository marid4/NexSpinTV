package com.awracyber.play.data.mapper

import com.awracyber.play.data.local.db.entity.FavoriteEntity
import com.awracyber.play.data.local.db.entity.PlaylistItemEntity
import com.awracyber.play.data.local.db.entity.RecentPlayEntity
import com.awracyber.play.data.local.db.entity.YouTubeCacheEntity
import com.awracyber.play.data.remote.youtube.dto.YouTubeVideoDto
import com.awracyber.play.domain.model.MediaItem

fun YouTubeVideoDto.toDomain(): MediaItem {
    val isPlaylist = videoId.startsWith("pl_")
    val cleanId = videoId.removePrefix("pl_")
    return MediaItem(
        id = "yt_$videoId",
        title = title,
        artistOrChannel = channelName,
        durationMs = durationMs,
        durationText = durationText,
        thumbnailUrl = thumbnailUrl,
        mediaUri = if (isPlaylist) {
            "https://music.youtube.com/playlist?list=${cleanId.removePrefix("VL")}"
        } else {
            "https://www.youtube.com/watch?v=$videoId"
        },
        isVideo = !isPlaylist,
        isRemote = true,
        videoId = if (isPlaylist) null else videoId,
        viewCountText = viewCountText,
        category = category
    )
}

fun MediaItem.toCacheEntity(cacheKey: String, nowMs: Long): YouTubeCacheEntity = YouTubeCacheEntity(
    cacheKey = cacheKey,
    videoId = videoId ?: id,
    title = title,
    channelName = artistOrChannel,
    durationText = durationText,
    durationMs = durationMs,
    thumbnailUrl = thumbnailUrl.orEmpty(),
    viewCountText = viewCountText.orEmpty(),
    watchUrl = mediaUri,
    category = category ?: cacheKey,
    cachedAtMs = nowMs
)

fun YouTubeCacheEntity.toDomain(): MediaItem = MediaItem(
    id = "yt_$videoId",
    title = title,
    artistOrChannel = channelName,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl.ifBlank { null },
    mediaUri = watchUrl,
    isVideo = true,
    isRemote = true,
    videoId = videoId,
    viewCountText = viewCountText.ifBlank { null },
    category = category
)

fun MediaItem.toFavoriteEntity(nowMs: Long): FavoriteEntity = FavoriteEntity(
    mediaId = id,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId,
    addedAtMs = nowMs
)

fun FavoriteEntity.toDomain(): MediaItem = MediaItem(
    id = mediaId,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId
)

fun MediaItem.toRecentEntity(nowMs: Long): RecentPlayEntity = RecentPlayEntity(
    mediaId = id,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId,
    playedAtMs = nowMs
)

fun RecentPlayEntity.toDomain(): MediaItem = MediaItem(
    id = mediaId,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId
)

fun MediaItem.toPlaylistItemEntity(playlistId: Long, nowMs: Long): PlaylistItemEntity = PlaylistItemEntity(
    playlistId = playlistId,
    mediaId = id,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId,
    addedAtMs = nowMs
)

fun PlaylistItemEntity.toDomain(): MediaItem = MediaItem(
    id = mediaId,
    title = title,
    artistOrChannel = artistOrChannel,
    durationMs = durationMs,
    durationText = durationText,
    thumbnailUrl = thumbnailUrl,
    mediaUri = mediaUri,
    isVideo = isVideo,
    isRemote = isRemote,
    videoId = videoId
)
