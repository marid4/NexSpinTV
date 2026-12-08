package com.awracyber.play.domain.model

data class Playlist(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val createdAtMs: Long
)
