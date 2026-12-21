package com.ronan.heyboxlite

/** Geometry shared by interactive dragging, settling and route handoff. */
internal object ComposeSwipePresentation {
    private val liveRoutes = setOf(
        "feed", "profile", "search", "favorites", "favorite_folder", "watch_later", "reading_history",
        "reading_center", "reading_stats", "reading_day", "settings_home", "display_settings",
        "startup_settings", "app_settings", "video_settings", "about", "detail", "user_space", "tutorials",
    )

    @JvmStatic
    fun isLiveRoute(route: String?): Boolean =
        route?.substringBefore('?') in liveRoutes || ComposeCheckinNavigation.page(route.orEmpty()) != null

    @JvmStatic
    fun routes(current: String, target: String?): List<String> {
        val page = target
        return if (page != current && isLiveRoute(page)) listOf(current, page!!) else listOf(current)
    }

    fun settleDuration(remainingPx: Float, widthPx: Float, level: Int): Int {
        val fraction = (kotlin.math.abs(remainingPx) / widthPx.coerceAtLeast(1f)).coerceAtMost(1f)
        if (fraction == 0f) return 0
        return watchMotionDuration(level, 72 + (168 * fraction).toInt())
    }

    @JvmStatic
    fun translation(page: String, target: String?, direction: Int, drag: Float, width: Float): Float {
        if (target == null) return 0f
        val offset = drag.coerceIn(-width, width)
        return if (page == target) {
            offset - direction * width
        } else offset
    }
}
