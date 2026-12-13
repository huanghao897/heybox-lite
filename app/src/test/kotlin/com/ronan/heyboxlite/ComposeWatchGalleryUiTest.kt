package com.ronan.heyboxlite

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Offline design review: draw the real screens, with device density, session scale and the physical mask. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ComposeWatchGalleryUiTest : ComposeRoundLayoutHarness() {
    @Test @Config(qualifiers = "w192dp-h192dp-round-xhdpi")
    fun round() = gallery("round", true)

    @Test @Config(qualifiers = "w240dp-h320dp-xhdpi")
    fun rectangle() = gallery("rectangle", true)

    @Test @Config(qualifiers = "w227dp-h227dp-round-xhdpi")
    fun roundLight() = gallery("light", false)

    @Test @Config(qualifiers = "w160dp-h240dp-xhdpi")
    fun narrowLargeText() = gallery("large", true, 135)

    private fun gallery(name: String, dark: Boolean, textScale: Int = 100) {
        val activity = compose.activity
        shadowOf(activity.packageManager).setSystemFeature("android.hardware.type.watch", true)
        val base = layoutServices()
        val session = base.session
        session.setTextScale(textScale)
        session.setDarkMode(dark)
        val tokens = ThemeTokens.of(dark, 0, 0)
        val theme = composeThemeState(tokens, session.uiScale() / 100f, session.textScale() / 100f,
            session.usesRoundLayout()).copy(motionLevel = MotionLevel.OFF)
        val services = base.copy(theme = theme)
        val screens = listOf("feed", "post", "comments", "profile", "reading", "history", "favorites", "search",
            "settings", "display_settings", "app_settings", "checkin", "board", "empty", "error",
            "login", "membership", "stats", "tutorials", "video", "video_settings", "crash",
            "viewer", "media", "startup_settings", "game", "unpaired", "redeem", "loading", "expired")
        val page = mutableStateOf(screens.first())
        compose.setContent {
            HeyboxComposeTheme(theme) {
                Box(Modifier.fillMaxSize().background(theme.background)) {
                    key(page.value) { SamplePage(page.value, services) }
                    if (page.value == "feed" || page.value == "profile") {
                        val metrics = activity.resources.displayMetrics
                        val dock = remember(page.value) {
                            ComposeBottomNavState(theme, tokens.dockSurface().asComposeColor(),
                                tokens.navSelection().asComposeColor(), ResponsiveDock.forDisplay(
                                    metrics, theme.roundScreen, theme.uiScale)
                            ).apply {
                                items.add(ComposeBottomNavItem("首页", "feed", R.drawable.ic_nav_home) {})
                                items.add(ComposeBottomNavItem("我的", "profile", R.drawable.ic_nav_profile) {})
                                selection.value = page.value
                            }
                        }
                        with(LocalDensity.current) {
                            Box(Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = dock.dimensions.marginBottom.toDp())
                                .size(dock.dimensions.width.toDp(), dock.dimensions.height.toDp())) {
                                ComposeBottomNavigation(dock, motion = false)
                            }
                        }
                    }
                }
            }
        }
        screens.forEach { screen ->
            if (screen == "comments") {
                // Keep the live detail pager, just as when a reader moves from the post to its replies.
                compose.onNodeWithTag("compose-detail-pager").performTouchInput { swipeLeft() }
                compose.onNodeWithTag("compose-detail-comments-list").assertIsDisplayed()
            } else {
                compose.runOnIdle { page.value = screen }
            }
            compose.waitForIdle()
            val checkReply = name == "light" && screen == "comments"
            if (checkReply) assertTouchable(
                compose.onNodeWithTag("comment-reply-capsule-展开 5 条回复"), "展开 5 条回复")
            compose.runOnIdle {
                val view = activity.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(bitmap)
                    if (theme.roundScreen) {
                        assertEquals(view.width, view.height)
                        val radius = view.width / 2f
                        canvas.clipPath(Path().apply { addCircle(radius, radius, radius, Path.Direction.CW) })
                    }
                    view.draw(canvas)
                    if (checkReply) {
                        val pill = compose.onNodeWithTag("comment-reply-visual-展开 5 条回复",
                            useUnmergedTree = true).fetchSemanticsNode()
                        val x = pill.positionInWindow.x.toInt() + pill.size.width / 2
                        val y = pill.positionInWindow.y.toInt() + pill.size.height - 2
                        assertEquals("Reply control must paint to its lower edge",
                            theme.panelElevated.toArgb(), bitmap.getPixel(x, y))
                    }
                    val file = File("build/outputs/ui-regression/watch/$name-$screen.png")
                    file.parentFile!!.mkdirs()
                    file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    val pixels = IntArray(view.width * view.height)
                    bitmap.getPixels(pixels, 0, view.width, 0, 0, view.width, view.height)
                    assertTrue("No content in $name / $screen", pixels.count {
                        it != 0 && it != theme.background.toArgb() && it != theme.panel.toArgb()
                    } > 80)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    @Composable
    private fun SamplePage(page: String, services: ComposeServices) {
        val posts = remember {
            listOf("从苇名城到仙峰寺，一场只狼的美术之旅", "周末大家都在玩什么？", "独立游戏推荐").mapIndexed { i, title ->
                FeedItem.from(JSONObject().put("linkid", "gallery-$i").put("title", title)
                    .put("description", "沿着山路回望，远处的天守阁在云雾中若隐若现。")
                    .put("comment_num", 36).put("link_award_num", 128).put("is_article", i == 0)
                    .put("create_time", System.currentTimeMillis() / 1000 - 3600)
                    .put("user", JSONObject().put("username", "夜航星").put("userid", "test"))
                    .put("topics", JSONArray().put(JSONObject().put("name", "只狼"))))
            }
        }
        val group = remember {
            JSONObject().put("comment", JSONArray()
                .put(JSONObject().put("commentid", "root").put("text", "最喜欢金刚山的红叶，配乐也特别好。")
                    .put("child_num", 7).put("comment_award_num", 12)
                    .put("user", JSONObject().put("username", "纸飞机").put("level", 12)))
                .put(JSONObject().put("commentid", "reply").put("text", "还有桥下的落日。")
                    .put("user", JSONObject().put("username", "夜航星").put("userid", "test"))))
        }
        when (page) {
            "game" -> Box(Modifier.fillMaxSize().watchHorizontalPadding(), contentAlignment = Alignment.Center) {
                val block = remember {
                    RichContent.Block.gameCard(JSONObject().put("appid", "1077510").put("name", "星空")
                        .put("platforms", JSONArray().put("steam")).put("score", "9.2").put("follow_num", "12万")
                        .put("price", JSONObject().put("current", "59.6").put("initial", "298")
                            .put("discount", "80")), "1077510")
                }
                ComposeDetailGameCard(block, ComposeMediaSettings(gameCardNoImage = true), null)
            }
            "unpaired" -> ComposeCheckinCenterContent(ComposeCheckinUiState(),
                {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
            "redeem" -> ComposeMembershipRedeemScreen(MembershipUiFixtures.state(), {}, {}, {})
            "expired" -> ComposeLoginContent(null, "二维码已过期，请重新获取", {}, {}, {})
            "loading" -> WatchLoading(label = "正在读取排行榜", fill = true)
            "login" -> ComposeLoginContent(remember { QrCode.create("https://fixture.invalid/qr-login", 620) },
                "等待扫码", {}, {}, {})
            "membership" -> ComposeMembershipScreen(MembershipUiFixtures.state(), {}, {}, {}, {}, {}, {})
            "stats" -> ReadingStatsContent(remember {
                ComposeReadingStatsMapper.map(
                    todayMs = 900_000, todayCount = 3, totalArticleMs = 7_200_000,
                    totalPostMs = 3_600_000, totalCount = 42,
                    weekMs = longArrayOf(0, 300_000, 600_000, 0, 1_200_000, 1_800_000, 900_000),
                    topics = listOf(ReadingStatsTopicInput("只狼", 1_200_000)),
                    nowMillis = 1_791_028_800_000L, timeZone = java.util.TimeZone.getTimeZone("UTC"))
            }) {}
            "tutorials" -> ComposeTutorialLibrary(remember { TutorialState(TutorialStore(services.activity)) }, {})
            "video" -> ComposeVideoPlayerScreen(
                ComposeVideoPlayerUiState("只狼的美术之旅", buffering = false, positionMs = 31_000,
                    durationMs = 148_000, videoWidth = 1920, videoHeight = 1080),
                false, {}, {}, {}, {}, {}, {}, {})
            "crash" -> ComposeCrashRecoveryScreen(ComposeCrashRecoveryState("测试异常", "at TestActivity.onCreate()"),
                {}, {}, {})
            "viewer" -> Box(Modifier.fillMaxSize().background(services.theme.panelElevated)) {
                ComposeViewerChrome(services.theme.roundScreen, 0, 8, true, false, false, {}, {}, {})
            }
            "media" -> WatchList {
                item {
                    ComposeFeedCard(remember { FeedItem.from(JSONObject()
                        .put("linkid", "image").put("title", "从苇名城到仙峰寺，一场只狼的美术之旅")
                        .put("description", "沿着山路回望，远处的天守阁在云雾中若隐若现。")
                        .put("image", "https://fixture.invalid/cover.webp")
                        .put("user", JSONObject().put("username", "夜航星"))
                        .put("comment_num", 36).put("link_award_num", 128).put("topic_name", "只狼"))
                    }, services.theme, false, {}, { _, _ -> }, showSecondaryActions = false, dataSaver = true)
                }
            }
            "feed" -> ComposeFeedScreen(posts, false, false, true, services, {}, {}, {}, {}, { _, _ -> },
                observeLoadMore = false)
            "post" -> ComposeDetailScreen(posts.first(), remember {
                RichContent.parse("<p>沿着山路回望，远处的天守阁在云雾中若隐若现。</p>" +
                    "<h2>山林之中</h2><p>这一段路的色彩变化尤其有趣。</p>", null)
            }, comments = listOf(group), loading = false, services = services, onBack = {},
                onOpenImage = {}, onOpenVideo = {}, onCommentAction = {})
            "profile" -> ComposeProfileScreen(services, ComposeProfileState(true, "12345678", "夜航星",
                hasProfile = true, follows = 26, fans = 124, likes = 520)) {}
            "reading" -> ComposeReadingCenterScreen(ComposeReadingCenterState(posts.first(), 5, 0,
                "今天 18 分钟", true), false, services, {}, {}, {}, {}, {})
            "favorites" -> ComposeFavoritesScreen(ComposeSavedPostsState(posts), listOf(
                ComposeFavoriteFolder("a", "游戏攻略", 12), ComposeFavoriteFolder("b", "独立游戏", 5),
                ComposeFavoriteFolder("c", "装备与外设", 7)), ComposeFavoriteTab.FOLDERS, false, "",
                services, {}, {}, {}, { _, _ -> }, {}, {}, {}, rememberLazyListState())
            "history" -> ComposeHistoryScreen(ComposeSavedPostsState(posts, loaded = true), "", {},
                services, {}, { _, _ -> }, {}, {}, rememberLazyListState())
            "search" -> ComposeSearchScreen("", emptyList(), false, true, services, {}, {}, {}, {},
                observeLoadMore = false, history = listOf("只狼", "独立游戏", "黑神话：悟空"))
            "checkin" -> ComposeCheckinCenterContent(MembershipUiFixtures.center(
                membership = MembershipUiFixtures.catalog(entitled = true),
                account = CheckinCenterClient.Account("connected", "夜航星", "123****89"),
                task = MembershipUiFixtures.task(windowStart = "09:00", windowEnd = "09:30")),
                {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
            "board" -> ComposeCheckinLeaderboardContent(ComposeCheckinLeaderboardState(
                data = CheckinLeaderboard.Data(listOf("夜航星", "山间清风", "竹林", "海上日出", "小盒友").mapIndexed { i, user ->
                    CheckinLeaderboard.Entry(i + 1, user, 150 - i, "${150 - i} 天", user.take(1))
                }, emptyList())), {}, {})
            "empty" -> WatchEmptyState("暂无收藏夹", fill = true, icon = R.drawable.il_bookmark)
            "error" -> WatchErrorState("网络连接失败，请稍后重试", {}, fill = true)
            else -> ComposeSettingsScreen(page, services, {}, {}, {})
        }
    }
}
