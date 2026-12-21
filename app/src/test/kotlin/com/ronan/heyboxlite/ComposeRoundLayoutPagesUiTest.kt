package com.ronan.heyboxlite

import androidx.compose.ui.test.assertIsDisplayed

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w240dp-h320dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ComposeRoundLayoutPagesUiTest : ComposeRoundLayoutHarness() {
    @Test fun squareReadingCenterKeepsTheLastDestinationTouchable() = verifyReadingCenter()
    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun round192ReadingCenterKeepsTheLastDestinationTouchable() = verifyReadingCenter()
    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun round227ReadingCenterKeepsTheLastDestinationTouchable() = verifyReadingCenter()
    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundReadingCenterUsesTheSameCircularGeometry() = verifyReadingCenter(forceRound = true)

    private fun verifyReadingCenter(forceRound: Boolean = false) {
        val services = layoutServices(forceRound)
        val post = FeedItem.from(JSONObject().put("linkid", "round-fixture").put("title", "Round post"))
        var historyClicks = 0
        showLayout(services) {
            ComposeReadingCenterScreen(
                readingCenterFixture(post, 3), false, services,
                {}, {}, {}, { historyClicks++ }, {},
            )
        }
        assertNoTopToolbar()
        text("阅读中心").assertIsDisplayed()
        touchReachable("\u5386\u53f2\u8bb0\u5f55")
        compose.runOnIdle { assertEquals(1, historyClicks) }
    }

    @Test fun squareFavoriteFolderListKeepsItsLastCardTouchable() = verifyFavoriteFolders()
    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun round192FavoriteFolderListKeepsItsLastCardTouchable() = verifyFavoriteFolders()
    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun round227FavoriteFolderListKeepsItsLastCardTouchable() = verifyFavoriteFolders()
    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundFavoriteFolderListDoesNotUseSquareHitBounds() = verifyFavoriteFolders(forceRound = true)

    private fun verifyFavoriteFolders(forceRound: Boolean = false) {
        val services = layoutServices(forceRound)
        val folders = (1..8).map { ComposeFavoriteFolder(it.toString(), "Folder $it", it) }
        val opened = mutableListOf<ComposeFavoriteFolder>()
        showLayout(services) {
            ComposeFavoritesScreen(
                ComposeSavedPostsState(loaded = true), folders, ComposeFavoriteTab.FOLDERS,
                false, "", services, {}, {}, opened::add, { _, _ -> }, {}, {}, {}, rememberLazyListState(),
            )
        }
        assertNoTopToolbar()
        text("\u6211\u7684\u6536\u85cf").assertDoesNotExist()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToIndex(folders.lastIndex)
        touchReachable("Folder 8")
        compose.runOnIdle { assertEquals(listOf(folders.last()), opened) }
    }

    @Test fun squareSearchHistoryKeepsClearAndLastQueryTouchable() = verifySearch()
    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun round192SearchHistoryKeepsClearAndLastQueryTouchable() = verifySearch()
    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun round227SearchHistoryKeepsClearAndLastQueryTouchable() = verifySearch()
    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundSearchHistoryUsesCircularTouchCenters() = verifySearch(forceRound = true)

    private fun verifySearch(forceRound: Boolean = false) {
        val services = layoutServices(forceRound)
        val queries = listOf("First", "Second", "Third", "Last")
        val selected = mutableListOf<String>()
        var clearClicks = 0
        showLayout(services) {
            ComposeSearchScreen("", emptyList(), false, true, services, selected::add, {}, {}, {},
                observeLoadMore = false, history = queries, onClearHistory = { clearClicks++ })
        }
        assertNoTopToolbar()
        text("\u641c\u7d22").assertDoesNotExist()
        val clear = circleReach(compose.onNodeWithContentDescription("\u6e05\u7a7a\u641c\u7d22\u5386\u53f2"))
        assertTouchable(clear, "clear search history")
        clear.performTouchInput { click() }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToIndex(queries.size)
        touchReachable("Last")
        compose.runOnIdle {
            assertEquals(listOf("Last"), selected)
            assertEquals(1, clearClicks)
        }
    }

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun roundSearchInputRemainsReadableAndEditableWithoutAToolbar() = verifyLeadingInput()

    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun roundHistoryInputRemainsReadableAndEditableWithoutAToolbar() = verifyLeadingInput(history = true)

    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundSearchInputUsesTheUpperArc() = verifyLeadingInput(forceRound = true)

    private fun verifyLeadingInput(history: Boolean = false, forceRound: Boolean = false) {
        val services = layoutServices(forceRound)
        val edits = mutableListOf<String>()
        val label = if (history) "搜索历史" else "搜索帖子、作者或关键词"
        showLayout(services) {
            if (history) ComposeHistoryScreen(ComposeSavedPostsState(loaded = true), "Safe", edits::add,
                services, {}, { _, _ -> }, {}, {}, rememberLazyListState())
            else ComposeSearchScreen("Safe", emptyList(), false, true, services, edits::add, {}, {}, {},
                observeLoadMore = false)
        }
        assertNoTopToolbar()
        val input = compose.onNodeWithContentDescription(label)
        assertControlInsideDisplay(input, "leading search input")
        assertPaintedLabelInsideDisplay("Safe")
        input.performTextReplacement("Edited")
        compose.runOnIdle { assertEquals(listOf("Edited"), edits) }
    }

    @Test fun squareLeaderboardLetsTheLastNameReachTheReadableArea() = verifyLeaderboard()

    @Test fun editingHistoryReturnsToFirstMatchButEnteringThePageKeepsTheScrollPosition() {
        val services = layoutServices()
        val data = ComposeSavedPostsState(List(15) { index ->
            FeedItem.from(JSONObject().put("linkid", "post-$index").put("title", "Post $index"))
        }, loaded = true)
        val query = mutableStateOf("")
        val list = LazyListState(7)
        showLayout(services) {
            ComposeHistoryScreen(data, query.value, { query.value = it }, services, {}, { _, _ -> }, {}, {}, list)
        }
        assertEquals(7, list.firstVisibleItemIndex)
        val input = compose.onNodeWithContentDescription("搜索历史")
        input.performTextReplacement("Post")
        compose.runOnIdle { assertEquals(0, list.firstVisibleItemIndex) }
        input.performTextReplacement("Unmatched")
        compose.waitForIdle()
        input.performTextReplacement("Post 13")
        compose.runOnIdle { assertEquals("post-13", list.layoutInfo.visibleItemsInfo.single().key) }
    }

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun round192LeaderboardLetsTheLastNameReachTheReadableArea() = verifyLeaderboard()
    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun round227LeaderboardLetsTheLastNameReachTheReadableArea() = verifyLeaderboard()
    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundLeaderboardKeepsItsLastNameInsideTheCircle() = verifyLeaderboard(forceRound = true)

    @Test fun leaderboardOnlyRequestsVisibleAvatarsAndDisposesOldBindings() {
        val services = layoutServices()
        val entries = (1..100).map {
            CheckinLeaderboard.Entry(it, "User $it", it, "$it d", "U", "avatar-$it")
        }
        val state = ComposeCheckinLeaderboardState(data = CheckinLeaderboard.Data(entries, emptyList()))
        val noImage = androidx.compose.runtime.mutableStateOf(true)
        val sizes = mutableMapOf<String, Int>()
        val cancelled = mutableSetOf<String>()
        val loader = object : ComposeImageLoader {
            override fun load(sourceUrl: String, targetPx: Int, callback: (Bitmap?) -> Unit) =
                error("Leaderboard requests must be cancellable")
            override fun loadCancellable(sourceUrl: String, targetPx: Int, callback: (Bitmap?) -> Unit): () -> Unit {
                sizes[sourceUrl] = targetPx
                return { cancelled.add(sourceUrl) }
            }
        }
        showLayout(services) {
            ComposeCheckinLeaderboardContent(state, {}, {}, noImage.value, loader)
        }
        compose.runOnIdle {
            assertTrue(sizes.isEmpty())
            noImage.value = false
        }
        compose.runOnIdle {
            assertTrue("Only nearby avatars should be bound", sizes.size in 1..15)
            assertTrue(sizes.values.all { it in 1..28 })
            assertTrue("avatar-1" in sizes && "avatar-100" !in sizes)
        }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToIndex(entries.size)
        compose.runOnIdle {
            assertTrue("avatar-1" in cancelled && "avatar-100" in sizes)
            assertTrue("avatar-51" !in sizes)
        }
    }

    private fun verifyLeaderboard(forceRound: Boolean = false) {
        val services = layoutServices(forceRound)
        val entries = (1..8).map { CheckinLeaderboard.Entry(it, "R$it", it, "$it d", "R") }
        showLayout(services) {
            ComposeCheckinLeaderboardContent(ComposeCheckinLeaderboardState(
                data = CheckinLeaderboard.Data(entries, emptyList())), {}, {})
        }
        assertNoTopToolbar()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToIndex(entries.size)
        circleReach("R8")
        assertPaintedLabelInsideDisplay("R8")
        assertPaintedLabelInsideDisplay("8 d")
        assertNoTopToolbar()
    }

    @Test @Config(qualifiers = "w192dp-h192dp-mdpi")
    fun forcedRoundMembershipRedeemCanReachAndSubmitItsAction() {
        val services = layoutServices(forceRound = true)
        var submissions = 0
        showLayout(services) {
            ComposeMembershipRedeemScreen(ComposeMembershipUiState(redeemCode = "FIXTURE"),
                {}, {}, { submissions++ })
        }
        assertNoTopToolbar()
        touchReachable("\u786e\u8ba4\u5151\u6362")
        compose.runOnIdle { assertEquals(1, submissions) }
    }
}
