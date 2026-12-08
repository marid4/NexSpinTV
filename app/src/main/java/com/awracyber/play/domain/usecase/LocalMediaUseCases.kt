package com.awracyber.play.domain.usecase

import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.repository.LocalMediaRepository
import javax.inject.Inject

class ScanLocalAudioUseCase @Inject constructor(
    private val repository: LocalMediaRepository
) {
    suspend operator fun invoke(): List<MediaItem> = repository.scanAudio()
}

class ScanLocalVideosUseCase @Inject constructor(
    private val repository: LocalMediaRepository
) {
    suspend operator fun invoke(): List<MediaItem> = repository.scanVideos()
}

class ToggleFavoriteUseCase @Inject constructor(
    private val repository: LocalMediaRepository
) {
    suspend operator fun invoke(item: MediaItem) = repository.toggleFavorite(item)
}
