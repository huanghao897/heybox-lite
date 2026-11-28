package com.ronan.heyboxlite;

import android.app.Application;
import android.content.Context;
import android.os.Looper;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class,
        shadows = ApiSessionLifecycleTest.Cookies.class,
        instrumentedPackages = "com.ronan.heyboxlite")
@LooperMode(LooperMode.Mode.PAUSED)
public class WebCommentRequestTest {
    private final List<Connection> requests = new ArrayList<>();
    private final List<String> logs = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private SessionStore session;
    private ApiClient api;
    private WriteActionClient actions;
    private int successes;
    private String response = "{\"status\":\"ok\",\"result\":{\"commentid\":\"fixture\"}}";
    private final ApiClient.Callback callback = new ApiClient.Callback() {
        @Override public void onSuccess(JSONObject body) { successes++; }
        @Override public void onError(String message) { errors.add(message); }
    };

    @Before public void setUp() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences(SecureStrings.preferencesName(), Context.MODE_PRIVATE)
                .edit().clear().commit();
        ApiSessionLifecycleTest.Cookies.failures = 0;
        ApiSessionLifecycleTest.Cookies.failEncrypt = false;
        session = new SessionStore(context);
        session.saveCookie("user_heybox_id=42; user_pkey=fixture-private-cookie");
        session.saveLogin(new JSONObject().put("heyboxid", "42"));
        api = new ApiClient(session, logs::add, url -> {
            Connection connection = new Connection(url, response);
            requests.add(connection);
            return connection;
        });
        actions = new WriteActionClient(api, session, null, logs::add);
    }

    @After public void close() {
        actions.close();
        api.close();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void topLevelCommentSendsBoundRndAndUnchangedForm() throws Exception {
        String text = "\u6d4b\u8bd5 [cube_\u50b2\u5a07\u52a9\u624b] & + %\nsecond line";
        actions.createComment("Ab123", "detail", null, text, null, null, callback);
        Connection request = awaitRequest(0);

        assertCommentRequest(request);
        assertEquals(OfficialRequestParams.createComment("Ab123", text, null, null),
                decode(request.output.toString("UTF-8")));
        assertEquals(1, successes);
        assertTrue(errors.toString(), errors.isEmpty());
        assertEquals("42", SessionCookieCodec.userId(request.getRequestProperty("Cookie")));
        assertFalse(request.getInstanceFollowRedirects());
        assertEquals("application/x-www-form-urlencoded;charset=utf-8", request.getRequestProperty("Content-Type"));
        Map<String, String> query = decode(request.url().getQuery());
        String log = String.join("\n", logs);
        assertTrue(log.contains("_rnd=true"));
        assertFalse(log.contains(query.get("_rnd")));
        assertFalse(log.contains(query.get("hkey")));
        assertFalse(log.contains(query.get("nonce")));
        assertFalse(log.contains("fixture-private-cookie"));
        assertFalse(log.contains(text));
    }

    @Test public void replyUsesTheSameSignatureContractWithoutChangingItsTargets() throws Exception {
        actions.createComment("Ab123", "detail", "fixture-auth", "reply", "root", "parent", callback);
        Connection request = awaitRequest(0);

        assertCommentRequest(request);
        Map<String, String> query = decode(request.url().getQuery());
        assertEquals("detail", query.get("h_src"));
        assertEquals("fixture-auth", query.get("auth_code"));
        assertEquals(OfficialRequestParams.createComment("Ab123", "reply", "root", "parent"),
                decode(request.output.toString("UTF-8")));
    }

    @Test public void separateSubmissionsNeverReuseTheRnd() throws Exception {
        actions.createComment("Ab123", "detail", null, "first", null, null, callback);
        Connection first = awaitRequest(0);
        actions.createComment("Ab123", "detail", null, "second", null, null, callback);
        Connection second = awaitRequest(1);

        assertCommentRequest(first);
        assertCommentRequest(second);
        assertNotEquals(decode(first.url().getQuery()).get("_rnd"), decode(second.url().getQuery()).get("_rnd"));
        assertEquals(2, successes);
    }

    @Test public void readRequestsAndOtherWriteActionsKeepTheirOriginalProfile() throws Exception {
        api.get(EndpointProvider.linkTree(), Collections.emptyMap(), callback);
        Connection read = awaitRequest(0);
        actions.like("Ab123", "detail", true, callback);
        Connection like = awaitRequest(1);

        for (Connection request : new Connection[] {read, like}) {
            Map<String, String> query = decode(request.url().getQuery());
            assertFalse(query.containsKey("_rnd"));
            assertFalse(query.containsKey("x_client_version"));
            assertEquals("2.5", query.get("web_version"));
        }
        assertEquals(OfficialRequestParams.linkLike("Ab123", true), decode(like.output.toString("UTF-8")));
    }

    @Test public void missingParameterResponseIsNotTreatedAsSuccessOrRetried() throws Exception {
        response = "{\"status\":\"failed\",\"result\":{},\"msg\":\"\u7f3a\u5931\u53c2\u6570\"}";
        actions.createComment("Ab123", "detail", null, "draft", null, null, callback);
        assertCommentRequest(awaitRequest(0));

        assertEquals(0, successes);
        assertEquals(Collections.singletonList("\u7f3a\u5931\u53c2\u6570"), errors);
        assertEquals(1, requests.size());
    }

    @Test public void networkFailureDoesNotRepeatAPossiblyPublishedComment() throws Exception {
        response = null;
        actions.createComment("Ab123", "detail", null, "draft", null, null, callback);
        assertCommentRequest(awaitRequest(0));

        assertEquals(0, successes);
        assertEquals(Collections.singletonList("fixture timeout"), errors);
        assertEquals(1, requests.size());
    }

    private Connection awaitRequest(int index) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (successes + errors.size() <= index && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertEquals("Request callback was not delivered", index + 1, successes + errors.size());
        assertEquals(index + 1, requests.size());
        Connection request = requests.get(index);
        assertTrue(request.finished.await(5, TimeUnit.SECONDS));
        return request;
    }

    private static void assertCommentRequest(Connection request) throws Exception {
        assertEquals("https", request.url().getProtocol());
        assertEquals("api.xiaoheihe.cn", request.url().getHost());
        assertEquals(EndpointProvider.createComment(), request.url().getPath());
        assertEquals("POST", request.getRequestMethod());
        Map<String, String> query = decode(request.url().getQuery());
        assertEquals("3.0", query.get("web_version"));
        assertEquals("", query.get("x_client_version"));
        WebCommentRequestSignerTest.assertPayload(query.get("_rnd"), query.get("_time"), query.get("nonce"));
        assertEquals(HeyboxSigner.legacySignatureFor(request.url().getPath(), query.get("_time"), query.get("nonce")),
                query.get("hkey"));
    }

    private static Map<String, String> decode(String encoded) throws Exception {
        Map<String, String> values = new LinkedHashMap<>();
        for (String entry : encoded.split("&")) {
            String[] pair = entry.split("=", 2);
            values.put(URLDecoder.decode(pair[0], "UTF-8"),
                    URLDecoder.decode(pair.length == 2 ? pair[1] : "", "UTF-8"));
        }
        return values;
    }

    private static final class Connection extends HttpURLConnection {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final CountDownLatch finished = new CountDownLatch(1);
        private final String response;

        Connection(URL url, String response) {
            super(url);
            this.response = response;
        }

        URL url() { return url; }
        @Override public OutputStream getOutputStream() { return output; }
        @Override public int getResponseCode() throws IOException {
            if (response == null) throw new IOException("fixture timeout");
            return 200;
        }
        @Override public Map<String, List<String>> getHeaderFields() { return Collections.emptyMap(); }
        @Override public InputStream getInputStream() {
            return new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8));
        }
        @Override public void connect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() { finished.countDown(); }
    }
}
