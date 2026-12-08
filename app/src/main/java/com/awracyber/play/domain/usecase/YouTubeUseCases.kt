package com.awracyber.play.domain.usecase

import com.awracyber.play.domain.model.FeedCategory
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.domain.repository.YouTubeRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetYouTubeFeedUseCase @Inject constructor(
    private val repository: YouTubeRepository
) {
    operator fun invoke(category: FeedCategory, forceRefresh: Boolean = false): Flow<Resource<List<MediaItem>>> {
        return repository.getFeed(category, forceRefresh)
    }
}

class SearchYouTubeUseCase @Inject constructor(
    private val repository: YouTubeRepository
) {
    operator fun invoke(query: String, forceRefresh: Boolean = false): Flow<Resource<List<MediaItem>>> {
        return repository.search(query, forceRefresh)
    }
}
