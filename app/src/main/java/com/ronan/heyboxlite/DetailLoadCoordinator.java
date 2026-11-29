package com.ronan.heyboxlite;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class DetailLoadCoordinator {
    interface Host {
        boolean active(FeedItem item);
        void hideLoading();
        void renderDetail(JSONObject body, FeedItem fallback);
        void refreshOffline(FeedItem item, JSONObject body);
        void showMessage(String message);
        void toast(String message);
        default void requestFinished() { }
    }

    static final class State {
        final FeedItem item;
        final JSONObject pendingBody;
        final boolean rendered;
        final long loadStartedAt;
        final Stage stage;
        final JSONObject webBody;
        final String pendingFailure;

        State(FeedItem item, JSONObject pendingBody, boolean rendered, long loadStartedAt,
              Stage stage, JSONObject webBody, String pendingFailure) {
            this.item = item;
            this.pendingBody = pendingBody;
            this.rendered = rendered;
            this.loadStartedAt = loadStartedAt;
            this.stage = stage;
            this.webBody = webBody;
            this.pendingFailure = pendingFailure;
        }
    }

    private enum Stage { DETAIL, WEB, COMPLETE }

    private static final String OFFLINE_CACHE_MESSAGE = "已显示离线缓存";
    private static final long ENTRY_LAYOUT_DELAY_MS = 24L;
    private static final Executor ARTICLE_WEB_WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "heybox-article-web");
        thread.setDaemon(true);
        return thread;
    });

    private final Context context;
    private final ApiClient api;
    private final LocalCache cache;
    private final Handler handler;
    private final Host host;
    private final Executor articleWebWorker;
    private volatile int requestToken;
    private JSONObject pendingBody;
    private boolean rendered;
    private long loadStartedAt;
    private FeedItem item;
    private Stage stage = Stage.COMPLETE;
    private JSONObject webBody;
    private String pendingFailure;

    DetailLoadCoordinator(Context context, ApiClient api, LocalCache cache,
                          Handler handler, Host host) {
        this(context, api, cache, handler, host, ARTICLE_WEB_WORKER);
    }

    DetailLoadCoordinator(Context context, ApiClient api, LocalCache cache,
                          Handler handler, Host host, Executor articleWebWorker) {
        this.context = context;
        this.api = api;
        this.cache = cache;
        this.handler = handler;
        this.host = host;
        this.articleWebWorker = articleWebWorker;
    }

    void load(FeedItem item) {
        this.item = item;
        pendingBody = null;
        webBody = null;
        pendingFailure = null;
        rendered = false;
        stage = Stage.DETAIL;
        loadStartedAt = SystemClock.elapsedRealtime();
        int token = ++requestToken;
        renderAfterEntry(item, token, true);
        requestDetail(item, token);
    }

    private void requestDetail(FeedItem item, int token) {
        if (!networkConnected()) {
            afterEntry(() -> {
                if (current(item, token)) {
                    finishRequest();
                    host.hideLoading();
                    handleFailure(item, "当前无网络");
                }
            });
            return;
        }
        api.get(EndpointProvider.linkTree(),
                OfficialRequestParams.detail(item.id, item.hsrc, item.video),
                new ApiClient.Callback() {
                    @Override
                    public void onSuccess(JSONObject body) {
                        if (!current(item, token) || stage != Stage.DETAIL) return;
                        host.hideLoading();
                        String blocked = blockedMessage(body);
                        if (!blocked.isEmpty()) {
                            finishRequest();
                            handleFailureAfterEntry(item, token, blocked);
                        } else if (!hasLink(body)) {
                            finishRequest();
                            handleFailureAfterEntry(item, token, "详情数据为空");
                        } else {
                            cacheAndRender(item, body, token);
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (!current(item, token) || stage != Stage.DETAIL) return;
                        finishRequest();
                        host.hideLoading();
                        handleFailureAfterEntry(item, token, message);
                    }
                });
    }

    void markRendered() {
        rendered = true;
    }

    boolean rendered() {
        return rendered;
    }

    boolean hasPendingRender() {
        return pendingBody != null;
    }

    long loadStartedAt() {
        return loadStartedAt;
    }

    void cancel() {
        requestToken++;
        item = null;
        pendingBody = null;
        webBody = null;
        pendingFailure = null;
        stage = Stage.COMPLETE;
        rendered = false;
    }

    State suspend() {
        State state = new State(item, pendingBody, rendered, loadStartedAt,
                stage, webBody, pendingFailure);
        cancel();
        return state;
    }

    void restore(State state) {
        int token = ++requestToken;
        item = state.item;
        pendingBody = state.pendingBody;
        rendered = state.rendered;
        loadStartedAt = state.loadStartedAt;
        stage = state.stage;
        webBody = state.webBody;
        pendingFailure = state.pendingFailure;
        if (item == null) return;
        if (pendingBody != null || !rendered) renderAfterEntry(item, token, !rendered);
        if (pendingFailure != null) handleFailureAfterEntry(item, token, pendingFailure);
        if (stage == Stage.DETAIL) requestDetail(item, token);
        else if (stage == Stage.WEB) loadWeb(item, webBody, token);
    }

    void close() {
        cancel();
    }

    private void cacheAndRender(FeedItem item, JSONObject body, int token) {
        try {
            JSONObject normalized = DetailResponseNormalizer.normalize(body);
            DetailResponseNormalizer.mergePreloadedContent(normalized, item.toJson());
            DetailResponseNormalizer.mergeVideoFallback(normalized, item.toJson());
            cache.saveDetail(item.id, normalized);
            if (cache.isWatchLater(item.id)) {
                host.refreshOffline(item, normalized);
            }
            pendingBody = normalized;
            renderAfterEntry(item, token, false);
            if (ArticleGameCards.shouldLoadWeb(normalized, item)) {
                stage = Stage.WEB;
                webBody = normalized;
                loadWeb(item, normalized, token);
            } else finishRequest();
        } catch (RuntimeException error) {
            finishRequest();
            cache.log("detail response rejected link=" + item.id
                    + " type=" + error.getClass().getSimpleName());
            handleFailureAfterEntry(item, token, "详情内容解析失败");
        }
    }

    private void loadWeb(FeedItem item, JSONObject normalized, int token) {
        api.get(EndpointProvider.linkWebView(),
                OfficialRequestParams.articleWebView(item.id, item.hsrc),
                new ApiClient.Callback() {
                    @Override public void onSuccess(JSONObject response) {
                        if (!webCurrent(item, token)) return;
                        try {
                            JSONObject previousLink = detailLink(normalized);
                            JSONObject updated = DetailResponseNormalizer.withArticleWebContent(
                                    normalized, response);
                            articleWebWorker.execute(() -> analyzeWeb(item, token, previousLink,
                                    updated, response));
                        } catch (RuntimeException error) {
                            rejectWeb(item, token, error);
                        }
                    }

                    @Override public void onError(String message) {
                        if (!webCurrent(item, token)) return;
                        finishRequest();
                        cache.log("article web content unavailable link=" + item.id
                                + " reason=" + message);
                    }
                });
    }

    private void analyzeWeb(FeedItem item, int token, JSONObject previousLink, JSONObject updated,
                            JSONObject response) {
        if (token != requestToken) return;
        try {
            JSONObject link = detailLink(updated);
            int beforeCards = ArticleGameCards.count(previousLink);
            String shape = ArticleGameResponseSummary.describe(response);
            int afterCards = ArticleGameCards.count(link);
            String fields = ArticleGameCards.fieldSummary(link);
            handler.post(() -> publishWeb(item, token, updated, afterCards > beforeCards,
                    "article web shape link=" + item.id + " " + shape,
                    "article web content loaded link=" + item.id + " gameCards=" + afterCards
                            + " " + fields));
        } catch (RuntimeException error) {
            handler.post(() -> rejectWeb(item, token, error));
        }
    }

    private void publishWeb(FeedItem item, int token, JSONObject updated, boolean hasNewCards,
                            String shape, String summary) {
        if (!webCurrent(item, token)) return;
        try {
            cache.log(shape);
            cache.saveDetail(item.id, updated);
            cache.log(summary);
            if (hasNewCards) {
                pendingBody = updated;
                renderAfterEntry(item, token, false);
            }
        } catch (RuntimeException error) {
            rejectWeb(item, token, error);
            return;
        }
        finishRequest();
    }

    private boolean webCurrent(FeedItem item, int token) {
        return current(item, token) && stage == Stage.WEB;
    }

    private void rejectWeb(FeedItem item, int token, RuntimeException error) {
        if (!webCurrent(item, token)) return;
        cache.log("article web content rejected link=" + item.id
                + " type=" + error.getClass().getSimpleName());
        if (rendered) host.toast("详情更新失败，已保留当前内容");
        finishRequest();
    }

    private void finishRequest() {
        stage = Stage.COMPLETE;
        webBody = null;
        host.requestFinished();
    }

    private void renderAfterEntry(FeedItem item, int token, boolean initialEntry) {
        afterEntry(() -> {
            if (!current(item, token)) return;
            JSONObject body = pendingBody;
            pendingBody = null;
            // A response must not recreate a preview while its first publication is parsing.
            if (body == null && initialEntry && !rendered) body = initialBody(item);
            if (body != null) renderSafely(body, item);
        });
    }

    private void afterEntry(Runnable action) {
        handler.postDelayed(action, ENTRY_LAYOUT_DELAY_MS);
    }

    private void renderSafely(JSONObject body, FeedItem item) {
        try {
            host.renderDetail(body, item);
        } catch (RuntimeException error) {
            cache.log("detail render rejected link=" + item.id
                    + " type=" + error.getClass().getSimpleName());
            if (rendered) {
                host.toast("详情更新失败，已保留当前内容");
            } else {
                host.showMessage("帖子内容暂时无法显示，请稍后重试");
            }
        }
    }

    private JSONObject initialBody(FeedItem item) {
        JSONObject cached = cache.detail(item.id);
        if (cached != null && blockedMessage(cached).isEmpty() && hasLink(cached)) {
            cache.log("perf app stage=detail-cache-hit link=true");
            return cached;
        }
        try {
            JSONObject result = new JSONObject();
            result.put("link", item.toJson());
            result.put("comments", new JSONArray());
            JSONObject body = new JSONObject();
            body.put("result", result);
            body.put("_progressive_preview", true);
            return body;
        } catch (JSONException error) {
            return null;
        }
    }

    private void handleFailure(FeedItem item, String message) {
        cache.log("detail failed " + item.id + ": " + message);
        if (rendered) {
            host.toast("详情更新失败，已保留当前内容");
            return;
        }
        JSONObject cached = cache.detail(item.id);
        if (cached != null && blockedMessage(cached).isEmpty() && hasLink(cached)) {
            host.toast(OFFLINE_CACHE_MESSAGE);
            renderSafely(cached, item);
        } else if (!renderFallback(item, message)) {
            host.showMessage("详情加载失败\n" + message);
        }
    }

    private void handleFailureAfterEntry(FeedItem item, int token, String message) {
        pendingFailure = message;
        afterEntry(() -> {
            if (current(item, token)) {
                pendingFailure = null;
                handleFailure(item, message);
            }
        });
    }

    private boolean renderFallback(FeedItem item, String reason) {
        try {
            String notice = fallbackNotice(reason);
            JSONObject link = item.toJson();
            if (link.optString("title").isEmpty()) link.put("title", "帖子摘要暂不可用");
            if (link.optString("description").isEmpty()
                    && link.optString("text").isEmpty()) {
                link.put("description", notice + " 当前列表没有返回正文摘要，登录后可查看完整详情");
            }
            JSONObject result = new JSONObject();
            result.put("link", link);
            result.put("comments", new JSONArray());
            JSONObject body = new JSONObject();
            body.put("result", result);
            body.put("_fallback_notice", notice);
            renderSafely(body, item);
            return true;
        } catch (JSONException error) {
            return false;
        }
    }

    private boolean current(FeedItem item, int token) {
        return token == requestToken && host.active(item);
    }

    private boolean networkConnected() {
        try {
            ConnectivityManager manager = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = manager == null ? null : manager.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (SecurityException ignored) {
            return true;
        }
    }

    private static boolean hasLink(JSONObject body) {
        return detailLink(body) != null;
    }

    private static JSONObject detailLink(JSONObject body) {
        JSONObject result = body == null ? null : body.optJSONObject("result");
        return result == null ? null : result.optJSONObject("link");
    }

    private static String blockedMessage(JSONObject body) {
        if (body == null) return "详情数据为空";
        String direct = blockedMessageFrom(body);
        if (!direct.isEmpty()) return direct;
        JSONObject result = body.optJSONObject("result");
        return result == null ? "" : blockedMessageFrom(result);
    }

    private static String blockedMessageFrom(JSONObject object) {
        String status = object.optString("status");
        String code = object.optString("code");
        String message = Json.first(object.optString("msg"), object.optString("message"));
        if (verificationStatus(status) || verificationStatus(code)) {
            return Json.first(message, status, code, "需要完成验证后才能继续");
        }
        return verificationText(message) ? message : "";
    }

    private static boolean verificationStatus(String value) {
        if (value == null) return false;
        String lower = value.toLowerCase(Locale.US);
        return lower.contains("captcha") || lower.contains("verify")
                || lower.contains("verification") || lower.contains("name_verify")
                || lower.contains("need_alipay_verify")
                || lower.contains("need_bind_phone")
                || lower.contains("need_phone_code");
    }

    private static boolean verificationText(String value) {
        if (value == null) return false;
        String lower = value.toLowerCase(Locale.US);
        return lower.contains("captcha") || lower.contains("verify")
                || value.contains("需要完成验证") || value.contains("验证")
                || value.contains("接口限制") || value.contains("请求过于频繁");
    }

    private static String fallbackNotice(String reason) {
        String value = reason == null ? "" : reason;
        if (value.contains("验证") || value.contains("captcha")
                || value.contains("403") || value.contains("限制")) {
            return "游客模式：完整详情需要验证，已显示首页摘要";
        }
        return "详情接口暂不可用，已显示首页摘要";
    }
}
