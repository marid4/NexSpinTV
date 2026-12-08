package com.awracyber.play.data.repository

import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.data.local.db.dao.YouTubeCacheDao
import com.awracyber.play.data.mapper.toCacheEntity
import com.awracyber.play.data.mapper.toDomain
import com.awracyber.play.data.remote.youtube.YouTubeDataSource
import com.awracyber.play.data.remote.youtube.YouTubeMockData
import com.awracyber.play.domain.model.FeedCategory
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.domain.repository.YouTubeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeRepositoryImpl @Inject constructor(
    private val dataSource: YouTubeDataSource,
    private val cacheDao: YouTubeCacheDao,
    private val prefs: UserPreferencesDataStore
) : YouTubeRepository {

    override fun getFeed(
        category: FeedCategory,
        forceRefresh: Boolean
    ): Flow<Resource<List<MediaItem>>> = flow {
        emit(Resource.Loading)
        val cacheKey = "feed_${category.queryKey}"
        val expiryMs = prefs.settingsFlow.first().cacheExpiryMinutes * 60_000L
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = cacheDao.getByKey(cacheKey)
            if (cached.isNotEmpty() && (now - cached.first().cachedAtMs) < expiryMs) {
                emit(Resource.Success(cached.map { it.toDomain() }, isFromFallback = false))
                return@flow
            }
        }

        val remoteResult = runCatching {
            when (category) {
                FeedCategory.TRENDING -> dataSource.getTrending()
                FeedCategory.MUSIC -> dataSource.search("lagu indonesia terbaru hits viral")
                FeedCategory.POPULAR -> dataSource.search("musik indonesia populer official music video")
            }
        }

        remoteResult.onSuccess { items ->
            if (items.isNotEmpty()) {
                cacheDao.deleteByKey(cacheKey)
                cacheDao.insertAll(items.map { it.toCacheEntity(cacheKey, now) })
                emit(Resource.Success(items, isFromFallback = false))
            } else {
                emit(Resource.Success(YouTubeMockData.trendingItems, isFromFallback = true))
            }
        }.onFailure { err ->
            val staleCache = cacheDao.getByKey(cacheKey)
            if (staleCache.isNotEmpty()) {
                emit(Resource.Success(staleCache.map { it.toDomain() }, isFromFallback = true))
            } else {
                emit(Resource.Success(YouTubeMockData.trendingItems, isFromFallback = true))
            }
        }
    }

    override fun search(
        query: String,
        forceRefresh: Boolean
    ): Flow<Resource<List<MediaItem>>> = flow {
        val clean = query.trim()
        if (clean.isEmpty()) {
            emit(Resource.Empty)
            return@flow
        }
        emit(Resource.Loading)
        val cacheKey = "search_${clean.lowercase()}"
        val expiryMs = prefs.settingsFlow.first().cacheExpiryMinutes * 60_000L
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = cacheDao.getByKey(cacheKey)
            if (cached.isNotEmpty() && (now - cached.first().cachedAtMs) < expiryMs) {
                emit(Resource.Success(cached.map { it.toDomain() }))
                return@flow
            }
        }

        runCatching { dataSource.search(clean) }
            .onSuccess { items ->
                if (items.isEmpty()) {
                    emit(Resource.Empty)
                } else {
                    cacheDao.deleteByKey(cacheKey)
                    cacheDao.insertAll(items.map { it.toCacheEntity(cacheKey, now) })
                    emit(Resource.Success(items))
                }
            }
            .onFailure { throwable ->
                val mock = YouTubeMockData.searchMock(clean)
                if (mock.isNotEmpty()) {
                    emit(Resource.Success(mock, isFromFallback = true))
                } else {
                    emit(Resource.Error("Gagal memuat hasil pencarian", throwable))
                }
            }
    }

    override suspend fun clearCache() {
        cacheDao.clearAll()
    }
}
