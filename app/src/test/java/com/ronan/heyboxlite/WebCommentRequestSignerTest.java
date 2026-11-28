package com.ronan.heyboxlite;

import android.app.Application;
import android.util.Base64;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class WebCommentRequestSignerTest {
    private static final String TIME = "1780000000";
    private static final String NONCE = "0123456789ABCDEF0123456789ABCDEF";

    @Test public void matchesAnIndependentNodeAesGcmVector() throws Exception {
        byte[] iv = new byte[12];
        for (int i = 0; i < iv.length; i++) iv[i] = (byte) i;

        assertEquals("16:AAECAwQFBgcICQoLfkeZnJhDf8gtT6mv9hPslIwrekJzKpip3WoO7J-NyPi6"
                        + "TamAEDR6bw4jWpVVayUzjOqyFv336KZW5MZy_f87u-vhOt0JMQUmBhRRU9ENO"
                        + "X1Xr60nEBAw8bu4W34",
                WebCommentRequestSigner.encode(EndpointProvider.createComment(), TIME, NONCE, iv));
    }

    @Test public void trailingSlashHasTheSameSignaturePath() throws Exception {
        assertEquals(WebCommentRequestSigner.encode(EndpointProvider.createComment(), TIME, NONCE, new byte[12]),
                WebCommentRequestSigner.encode(EndpointProvider.createComment() + "/", TIME, NONCE, new byte[12]));
    }

    @Test public void usesTheExistingTimestampAndNonceAndKeepsBusinessQueryFields() throws Exception {
        Map<String, String> params = params();
        params.put("h_src", "detail");
        params.put("auth_code", "fixture-auth");
        Map<String, String> original = new LinkedHashMap<>(params);

        WebCommentRequestSigner.apply("POST", EndpointProvider.createComment(), ApiClient.RequestProfile.WEB, params);

        assertPayload(params.get("_rnd"), TIME, NONCE);
        for (Map.Entry<String, String> entry : original.entrySet()) {
            assertEquals(entry.getKey(), entry.getValue(), params.get(entry.getKey()));
        }
        assertEquals("3.0", params.get("web_version"));
        assertEquals("", params.get("x_client_version"));
    }

    @Test public void refreshesTheIvEvenWhenTheTimestampAndNonceMatch() throws Exception {
        Map<String, String> first = params();
        Map<String, String> second = params();
        WebCommentRequestSigner.apply("POST", EndpointProvider.createComment(), ApiClient.RequestProfile.WEB, first);
        WebCommentRequestSigner.apply("POST", EndpointProvider.createComment(), ApiClient.RequestProfile.WEB, second);

        assertNotEquals(first.get("_rnd"), second.get("_rnd"));
        assertPayload(first.get("_rnd"), TIME, NONCE);
        assertPayload(second.get("_rnd"), TIME, NONCE);
    }

    @Test public void doesNotChangeOtherEndpointsMethodsOrProfiles() throws Exception {
        for (String path : new String[] {EndpointProvider.supportComment(), EndpointProvider.awardLink(),
                EndpointProvider.linkTree(), "/bbs/app/comment/create/other"}) {
            Map<String, String> params = params();
            Map<String, String> original = new LinkedHashMap<>(params);
            WebCommentRequestSigner.apply("POST", path, ApiClient.RequestProfile.WEB, params);
            assertEquals(path, original, params);
        }
        Map<String, String> getParams = params();
        Map<String, String> original = new LinkedHashMap<>(getParams);
        WebCommentRequestSigner.apply("GET", EndpointProvider.createComment(), ApiClient.RequestProfile.WEB, getParams);
        assertEquals(original, getParams);
        for (ApiClient.RequestProfile profile : ApiClient.RequestProfile.values()) {
            if (profile == ApiClient.RequestProfile.WEB) continue;
            Map<String, String> params = params();
            WebCommentRequestSigner.apply("POST", EndpointProvider.createComment(), profile, params);
            assertEquals(profile.toString(), original, params);
        }
    }

    @Test public void aChangedPayloadFailsAuthentication() throws Exception {
        byte[] iv = new byte[12];
        String encoded = WebCommentRequestSigner.encode(EndpointProvider.createComment(), TIME, NONCE, iv);
        byte[] payload = Base64.decode(encoded.substring(3), Base64.URL_SAFE);
        payload[payload.length - 1] ^= 1;
        try {
            decrypt(payload);
            fail("The authentication tag must cover the payload");
        } catch (AEADBadTagException expected) {
            // A modified payload must not be accepted as a valid signature.
        }
    }

    static void assertPayload(String rnd, String time, String nonce) throws Exception {
        assertNotNull(rnd);
        assertTrue(rnd.matches("16:[A-Za-z0-9_-]+"));
        byte[] payload = Base64.decode(rnd.substring(3), Base64.URL_SAFE);
        JSONArray decoded = new JSONArray(new String(decrypt(payload), StandardCharsets.UTF_8));
        assertEquals(3, decoded.length());
        assertEquals(time, decoded.getString(0));
        assertEquals(nonce, decoded.getString(1));
        assertEquals(EndpointProvider.createComment() + "/", decoded.getString(2));
    }

    private static byte[] decrypt(byte[] payload) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,
                new SecretKeySpec(Base64.decode("HFFSTsqmvG3uGxPNXDQW+1VARfqgG4nT6LS1PX7F8NQ=", Base64.DEFAULT), "AES"),
                new GCMParameterSpec(128, Arrays.copyOf(payload, 12)));
        cipher.updateAAD("heybox-rnd:v16".getBytes(StandardCharsets.UTF_8));
        return cipher.doFinal(payload, 12, payload.length - 12);
    }

    private static Map<String, String> params() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("_time", TIME);
        params.put("nonce", NONCE);
        params.put("hkey", "fixture-hkey");
        return params;
    }
}
