package com.awracyber.play.data.remote.youtube.dto

import kotlinx.serialization.Serializable

@Serializable
data class YouTubeVideoDto(
    val videoId: String,
    val title: String,
    val channelName: String,
    val durationText: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val viewCountText: String,
    val category: String
)
