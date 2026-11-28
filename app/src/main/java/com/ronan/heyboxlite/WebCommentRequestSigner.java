package com.ronan.heyboxlite;

import android.util.Base64;

import org.json.JSONArray;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

final class WebCommentRequestSigner {
    private static final String KEY_BASE64 = "HFFSTsqmvG3uGxPNXDQW+1VARfqgG4nT6LS1PX7F8NQ=";
    private static final byte[] AAD = "heybox-rnd:v16".getBytes(StandardCharsets.UTF_8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebCommentRequestSigner() {}

    static void apply(String method, String path, ApiClient.RequestProfile profile,
                      Map<String, String> params) throws GeneralSecurityException {
        if (!"POST".equals(method) || profile != ApiClient.RequestProfile.WEB
                || !(EndpointProvider.createComment().equals(path)
                        || (EndpointProvider.createComment() + "/").equals(path))) return;

        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        String rnd = encode(path, params.get(SecureStrings.time()),
                params.get(SecureStrings.nonce()), iv);
        params.put("web_version", "3.0");
        params.put("x_client_version", "");
        params.put(SecureStrings.rndParam(), rnd);
    }

    // Wire contract: version prefix, URL-safe base64 of IV + ciphertext + authentication tag.
    static String encode(String path, String time, String nonce, byte[] iv)
            throws GeneralSecurityException {
        String normalizedPath = path.endsWith("/") ? path : path + "/";
        // Android's JSON writer escapes slashes; match JSON.stringify's signed bytes.
        String payload = new JSONArray().put(time).put(nonce).put(normalizedPath)
                .toString().replace("\\/", "/");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(Base64.decode(KEY_BASE64, Base64.DEFAULT), "AES"),
                new GCMParameterSpec(128, iv));
        cipher.updateAAD(AAD);
        byte[] encrypted = cipher.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        byte[] result = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, result, 0, iv.length);
        System.arraycopy(encrypted, 0, result, iv.length, encrypted.length);
        return "16:" + Base64.encodeToString(result,
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }
}
