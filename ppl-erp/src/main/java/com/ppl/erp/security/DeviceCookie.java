package com.ppl.erp.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
final class DeviceCookie {

    static final String SESSION_ATTRIBUTE = "deviceId";
    private static final String NAME = "ERP_DEVICE";
    private static final Pattern DEVICE_ID = Pattern.compile("[a-f0-9]{32}");
    private final boolean secure;

    DeviceCookie(@Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
        this.secure = secure;
    }

    String read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, NAME);
        return cookie != null && DEVICE_ID.matcher(cookie.getValue()).matches() ? cookie.getValue() : null;
    }

    String remember(HttpServletRequest request, HttpServletResponse response) {
        String device = read(request);
        if (device == null) {
            device = UUID.randomUUID().toString().replace("-", "");
        }
        var cookie = ResponseCookie.from(NAME, device).httpOnly(true).secure(secure || request.isSecure())
                .sameSite("Lax").path("/").maxAge(Duration.ofDays(365)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return device;
    }
}
