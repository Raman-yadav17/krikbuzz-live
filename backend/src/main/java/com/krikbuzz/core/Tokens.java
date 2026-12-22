package com.krikbuzz.core;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.OptionalLong;

/** Signed bearer token: base64("userId:expiry") + "." + HMAC-SHA256 of that part. */
public class Tokens {
    private final byte[] secret;

    public Tokens(String secret) { this.secret = secret.getBytes(StandardCharsets.UTF_8); }

    public String create(long userId, long expiresAtMillis) {
        String body = encode((userId + ":" + expiresAtMillis).getBytes(StandardCharsets.UTF_8));
        return body + "." + sign(body);
    }

    /** The user id, or empty if the token was tampered with or has expired. */
    public OptionalLong verify(String token, long now) {
        int dot = token.indexOf('.');
        if (dot < 1) return OptionalLong.empty();
        String body = token.substring(0, dot);
        if (!MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8),
                token.substring(dot + 1).getBytes(StandardCharsets.UTF_8))) return OptionalLong.empty();
        String[] parts = new String(Base64.getUrlDecoder().decode(body), StandardCharsets.UTF_8).split(":");
        return Long.parseLong(parts[1]) > now ? OptionalLong.of(Long.parseLong(parts[0])) : OptionalLong.empty();
    }

    private String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return encode(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(byte[] bytes) { return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
}
