package com.awracyber.play.data.remote.youtube

import com.awracyber.play.domain.model.MediaItem

object YouTubeMockData {
    val trendingItems: List<MediaItem> = listOf(
        MediaItem(
            id = "yt_jfKfPfyJRdk",
            title = "Lagu Santai Indonesia & Lofi Beats - Malam Minggu",
            artistOrChannel = "Lofi Girl",
            durationMs = 0L,
            durationText = "LIVE",
            thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
            mediaUri = "https://www.youtube.com/watch?v=jfKfPfyJRdk",
            isVideo = true,
            isRemote = true,
            videoId = "jfKfPfyJRdk",
            viewCountText = "32K menonton",
            category = "Trending ID"
        ),
        MediaItem(
            id = "yt_4xDzrJKXOOY",
            title = "Synthwave Indonesia Mix - Berkendara Malam",
            artistOrChannel = "Lofi Girl Synthwave",
            durationMs = 0L,
            durationText = "LIVE",
            thumbnailUrl = "https://i.ytimg.com/vi/4xDzrJKXOOY/hqdefault.jpg",
            mediaUri = "https://www.youtube.com/watch?v=4xDzrJKXOOY",
            isVideo = true,
            isRemote = true,
            videoId = "4xDzrJKXOOY",
            viewCountText = "11K menonton",
            category = "Trending ID"
        ),
        MediaItem(
            id = "yt_5qap5aO4i9A",
            title = "Musik Fokus & Akustik Senja Indonesia",
            artistOrChannel = "CyberAmbient ID",
            durationMs = 3600_000L,
            durationText = "1:00:00",
            thumbnailUrl = "https://i.ytimg.com/vi/5qap5aO4i9A/hqdefault.jpg",
            mediaUri = "https://www.youtube.com/watch?v=5qap5aO4i9A",
            isVideo = true,
            isRemote = true,
            videoId = "5qap5aO4i9A",
            viewCountText = "1,4 jt x ditonton",
            category = "Musik ID"
        ),
        MediaItem(
            id = "yt_DWcJFNfaw9c",
            title = "Deep Focus Coding & Santai - Instrumental",
            artistOrChannel = "CodeFlow Beats",
            durationMs = 2745_000L,
            durationText = "45:45",
            thumbnailUrl = "https://i.ytimg.com/vi/DWcJFNfaw9c/hqdefault.jpg",
            mediaUri = "https://www.youtube.com/watch?v=DWcJFNfaw9c",
            isVideo = true,
            isRemote = true,
            videoId = "DWcJFNfaw9c",
            viewCountText = "2,1 jt x ditonton",
            category = "Musik ID"
        ),
        MediaItem(
            id = "yt_aqz-KE-bpKQ",
            title = "Big Buck Bunny 4K 60fps - Video Demo HD",
            artistOrChannel = "Blender Foundation",
            durationMs = 634_000L,
            durationText = "10:34",
            thumbnailUrl = "https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
            mediaUri = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
            isVideo = true,
            isRemote = true,
            videoId = "aqz-KE-bpKQ",
            viewCountText = "19 jt x ditonton",
            category = "Populer ID"
        )
    )

    fun searchMock(query: String): List<MediaItem> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return trendingItems
        val filtered = trendingItems.filter {
            it.title.lowercase().contains(q) || it.artistOrChannel.lowercase().contains(q)
        }
        return filtered.ifEmpty { trendingItems }
    }
}
