package com.awracyber.play.domain.model

enum class RepeatModeOption {
    OFF,
    ONE,
    ALL
}

enum class FeedCategory(val label: String, val queryKey: String) {
    TRENDING("Trending", "trending"),
    MUSIC("Musik", "musik"),
    POPULAR("Video Populer", "populer")
}
