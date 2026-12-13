package com.awracyber.play.data.remote.joox

import com.awracyber.play.domain.model.MediaItem

interface JooxDataSource {
    suspend fun getIndonesiaCharts(): List<MediaItem>
    suspend fun search(query: String): List<MediaItem>
    suspend fun getVideos(): List<MediaItem>
}
