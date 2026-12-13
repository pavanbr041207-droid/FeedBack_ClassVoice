package com.classvoice.demo;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * "One feedback per browser per demo session" without any login or server-side session. A small signed cookie
 * lists the session codes this browser has answered. The signing key is random per start, so a restart only means
 * a browser may answer again. Another browser can always answer (this is a demo).
 */
@Component
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoSubmitCookie {

    public static final String NAME = "cv_demo_done";
    private static final int KEEP = 10;

    private final byte[] key = new byte[32];
    private final boolean secure;

    public DemoSubmitCookie(@Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
        new SecureRandom().nextBytes(key);
        this.secure = secure;
    }

    public boolean has(HttpServletRequest request, String code) {
        return read(request).contains(code);
    }

    public void add(HttpServletRequest request, HttpServletResponse response, String code) {
        List<String> codes = new ArrayList<>(read(request));
        codes.remove(code);
        codes.add(code);
        while (codes.size() > KEEP) {
            codes.remove(0);
        }
        String payload = String.join(".", codes);
        String value = payload + "~" + sign(payload);
        ResponseCookie cookie = ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax")
                .path("/demo").maxAge(Duration.ofDays(7)).build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private List<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return List.of();
        }
        for (Cookie c : cookies) {
            if (!NAME.equals(c.getName()) || c.getValue() == null) {
                continue;
            }
            int cut = c.getValue().lastIndexOf('~');
            if (cut <= 0) {
                return List.of();
            }
            String payload = c.getValue().substring(0, cut);
            String given = c.getValue().substring(cut + 1);
            boolean same = MessageDigest.isEqual(sign(payload).getBytes(StandardCharsets.UTF_8),
                    given.getBytes(StandardCharsets.UTF_8));
            if (!same) {
                return List.of();
            }
            return payload.isEmpty() ? List.of() : List.of(payload.split("\\."));
        }
        return List.of();
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Could not sign the demo cookie", e);
        }
    }
}
