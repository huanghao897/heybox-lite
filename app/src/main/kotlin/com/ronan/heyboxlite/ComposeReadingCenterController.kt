package com.ronan.heyboxlite

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ComposeReadingCenterState(
    val recent: FeedItem?,
    val watchLaterCount: Int,
    val report: ComposeReadingStatsState,
    val position: ComposeDetailPosition = ComposeDetailPosition(),
    val lastRead: String = "",
)

/** One cached model for all three reading routes. File access and the calendar run on IO. */
internal class ComposeReadingCenterController(
    private val loadSnapshot: suspend () -> ComposeReadingCenterState,
    private val reportError: (RuntimeException) -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    constructor(services: ComposeServices) : this(
        loadSnapshot = {
            withContext(Dispatchers.IO) {
                val stats = services.reading.stats()
                val recent = services.cache.recentItems()
                val post = when {
                    stats.lastLink.isNotEmpty() -> recent.find { it.id == stats.lastLink }
                    // Legacy recent-items was device-wide. Only resume entries tied to this login.
                    stats.originalLedger -> recent.firstOrNull {
                        ComposeDetailPosition.restore(services.activity, stats.account, it.id).hasProgress
                    }
                    else -> null
                }
                val position = if (post != null && services.session.rememberDetailScroll()) {
                    ComposeDetailPosition.restore(services.activity, stats.account, post.id)
                } else ComposeDetailPosition()
                val report = ComposeReadingStatsMapper.map(stats, services.session.readingGoalMinutes())
                val laterCount = services.cache.watchLaterItems().size
                if (stats.account != services.session.userId()) throw CancellationException("Account changed")
                ComposeReadingCenterState(post, laterCount, report, position,
                    if (stats.lastRead > 0) Format.relativeTime(stats.lastRead) else "")
            }
        },
        reportError = { CrashReporter.recordNonFatal(services.activity, "reading_center_load", it) },
    )

    private val scope = CoroutineScope(dispatcher)
    private var request: Job? = null
    val state = mutableStateOf<ComposeReadingCenterState?>(null)
    val loading = mutableStateOf(false)
    var daysAgo by mutableIntStateOf(0)
        private set

    fun browse(offset: Int) {
        daysAgo = offset.coerceIn(0, state.value?.report?.todayIndex ?: 0)
    }

    fun open() {
        if (request?.isActive == true) return
        request = scope.launch {
            loading.value = true
            try {
                state.value = loadSnapshot()
                browse(daysAgo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                reportError(e)
            } finally {
                loading.value = false
            }
        }
    }

    fun invalidate() {
        request?.cancel()
        state.value = null
        daysAgo = 0
    }

    fun close() = scope.cancel()
}
