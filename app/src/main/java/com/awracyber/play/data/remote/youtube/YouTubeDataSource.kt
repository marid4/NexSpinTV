package com.awracyber.play.data.remote.youtube

import com.awracyber.play.domain.model.MediaItem

interface YouTubeDataSource {
    suspend fun getTrending(): List<MediaItem>
    suspend fun search(query: String): List<MediaItem>
}
