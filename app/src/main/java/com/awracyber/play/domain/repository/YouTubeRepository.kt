package com.awracyber.play.domain.repository

import com.awracyber.play.domain.model.FeedCategory
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import kotlinx.coroutines.flow.Flow

interface YouTubeRepository {
    fun getFeed(category: FeedCategory, forceRefresh: Boolean = false): Flow<Resource<List<MediaItem>>>
    fun search(query: String, forceRefresh: Boolean = false): Flow<Resource<List<MediaItem>>>
    suspend fun clearCache()
}
