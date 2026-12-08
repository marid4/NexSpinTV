package com.awracyber.play.presentation.playlist

import com.awracyber.play.domain.model.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SelectedPlaylistHolder @Inject constructor() {
    private val _selected = MutableStateFlow<MediaItem?>(null)
    val selected: StateFlow<MediaItem?> = _selected.asStateFlow()

    fun set(item: MediaItem) {
        _selected.value = item
    }
}
