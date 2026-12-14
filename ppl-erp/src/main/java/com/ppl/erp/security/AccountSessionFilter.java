package com.ppl.erp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

final class AccountSessionFilter extends OncePerRequestFilter {

    static final String ACCOUNT_ATTRIBUTE = "erpAccount";
    private final AccountDirectory accounts;
    private final DeviceCookie devices;
    private final JdbcIndexedSessionRepository sessions;
    private final CookieSerializer cookies;
    private final ObjectMapper json;

    AccountSessionFilter(AccountDirectory accounts, DeviceCookie devices, JdbcIndexedSessionRepository sessions,
                         CookieSerializer cookies, ObjectMapper json) {
        this.accounts = accounts;
        this.devices = devices;
        this.sessions = sessions;
        this.cookies = cookies;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("GET".equals(request.getMethod()) && "/api/auth/session-status".equals(path)) {
            checkWithoutRefreshing(request, response);
            return;
        }
        // A browser that has lost access still needs a CSRF token to sign in again.
        if ("/api/auth/login".equals(path) || "/api/auth/csrf".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof ErpPrincipal principal) {
            var session = request.getSession(false);
            if (session == null) {
                reject(response, Status.EXPIRED);
                return;
            }
            var account = accounts.current(principal).orElse(null);
            var status = status(account, session.getId(), session.getAttribute(DeviceCookie.SESSION_ATTRIBUTE),
                    session.getAttribute("clientIp"), request);
            if (status != Status.ACTIVE) {
                reject(response, status);
                return;
            }

            List<SimpleGrantedAuthority> authorities = account.passwordChangeRequired() ? List.of()
                    : accounts.permissions(account).stream().map(SimpleGrantedAuthority::new).toList();
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities));
            SecurityContextHolder.setContext(context);
            request.setAttribute(ACCOUNT_ATTRIBUTE, account);
        }
        chain.doFilter(request, response);
    }

    private void checkWithoutRefreshing(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        // Repository reads leave the session's inactivity timeout unchanged.
        for (String sessionId : cookies.readCookieValues(request)) {
            Session session = sessions.findById(sessionId);
            if (session == null) {
                continue;
            }
            SecurityContext context = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            if (context != null && context.getAuthentication() != null
                    && context.getAuthentication().getPrincipal() instanceof ErpPrincipal principal) {
                var status = status(accounts.current(principal).orElse(null), sessionId,
                        session.getAttribute(DeviceCookie.SESSION_ATTRIBUTE), session.getAttribute("clientIp"), request);
                if (status == Status.ACTIVE) {
                    response.setStatus(204);
                } else {
                    reject(response, status);
                }
                return;
            }
        }
        reject(response, Status.EXPIRED);
    }

    private Status status(AccountDirectory.Account account, String sessionId, Object device, Object ip,
                          HttpServletRequest request) {
        if (account == null) return Status.EXPIRED;
        if (!sessionId.equals(account.activeSessionId())) return Status.REPLACED;
        if (device == null) return Status.UPGRADE;
        if (!device.equals(devices.read(request)) || !request.getRemoteAddr().equals(ip)) return Status.DEVICE_CHANGED;
        return Status.ACTIVE;
    }

    private void reject(HttpServletResponse response, Status status) throws IOException {
        SecurityConfig.writeError(response, json, 401, status.code, status.message);
    }

    private enum Status {
        ACTIVE(0, ""),
        EXPIRED(401, "请登录后继续"),
        REPLACED(4011, "你的账号已在另一处登录，当前会话已下线。请重新登录。"),
        DEVICE_CHANGED(4012, "当前设备或 IP 已变更，请重新登录。"),
        UPGRADE(4012, "登录验证已更新，请重新登录。");

        private final int code;
        private final String message;

        Status(int code, String message) {
            this.code = code;
            this.message = message;
        }
    }
}
