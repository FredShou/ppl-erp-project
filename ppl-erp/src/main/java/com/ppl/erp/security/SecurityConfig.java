package com.ppl.erp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.common.R;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.web.http.CookieSerializer;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        String id = "pbkdf2@SpringSecurity_v5_8";
        return new DelegatingPasswordEncoder(id, Map.of(id, Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AccountDirectory accounts,
                                            PasswordEncoder passwords, ObjectMapper json, DeviceCookie devices,
                                            JdbcIndexedSessionRepository sessions, CookieSerializer cookies) throws Exception {
        var localLogin = new DaoAuthenticationProvider(accounts);
        localLogin.setPasswordEncoder(passwords);
        localLogin.setPreAuthenticationChecks(user -> {});
        localLogin.setPostAuthenticationChecks(user -> {
            if (!user.isAccountNonLocked()) {
                throw new LockedException("账号已锁定");
            }
        });

        return http
                .authenticationProvider(localLogin)
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionFixation(fixation -> fixation.newSession()))
                .addFilterBefore(new AccountSessionFilter(accounts, devices, sessions, cookies, json), CsrfFilter.class)
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/ping", "/actuator/health", "/api/auth/csrf").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                            .requestMatchers("/api/auth/me", "/api/auth/password").authenticated()
                            .requestMatchers("/api/security/**", "/actuator/info", "/doc.html", "/v3/api-docs/**",
                                    "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**")
                            .hasAuthority(Permissions.ADMIN);
                    var partnerModules = PartnerAccess.modules();
                    var partnerRead = Stream.concat(Stream.of(Permissions.ADMIN),
                            partnerModules.stream().flatMap(module -> Stream.of(module.read(), module.write())));
                    var partnerWrite = Stream.concat(Stream.of(Permissions.ADMIN),
                            partnerModules.stream().map(Permissions.Module::write));
                    auth.requestMatchers(HttpMethod.GET, "/api/base-config/business-partners/**")
                            .hasAnyAuthority(partnerRead.toArray(String[]::new));
                    auth.requestMatchers("/api/base-config/business-partners/**")
                            .hasAnyAuthority(partnerWrite.toArray(String[]::new));
                    for (Permissions.Module module : Permissions.MODULES) {
                        String path = "/api/base-config/" + module.key() + "/**";
                        auth.requestMatchers(HttpMethod.GET, path)
                                .hasAnyAuthority(Permissions.ADMIN, module.read(), module.write());
                        auth.requestMatchers(path).hasAnyAuthority(Permissions.ADMIN, module.write());
                    }
                    auth.anyRequest().denyAll();
                })
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) ->
                                writeError(response, json, 401, 401, "请登录后继续"))
                        .accessDeniedHandler((request, response, error) -> {
                            if (error instanceof CsrfException) {
                                var auth = SecurityContextHolder.getContext().getAuthentication();
                                boolean loginRequest = request.getRequestURI().equals(request.getContextPath() + "/api/auth/login");
                                if (auth == null && !loginRequest) {
                                    writeError(response, json, 401, 401, "请登录后继续");
                                } else {
                                    writeError(response, json, 403, 419, "请求校验已过期，请重试");
                                }
                            } else if (request.getAttribute(AccountSessionFilter.ACCOUNT_ATTRIBUTE)
                                    instanceof AccountDirectory.Account account && account.passwordChangeRequired()) {
                                writeError(response, json, 403, 4031, "请先修改初始密码");
                            } else {
                                writeError(response, json, 403, 403, "无权执行此操作");
                            }
                        }))
                .formLogin(login -> login.loginProcessingUrl("/api/auth/login")
                        .successHandler((request, response, auth) -> {
                            var session = request.getSession();
                            if (!accounts.activateSession((ErpPrincipal) auth.getPrincipal(), session.getId())) {
                                new SecurityContextLogoutHandler().logout(request, response, auth);
                                writeError(response, json, 401, 401, "账号状态已变更，请重新登录");
                                return;
                            }
                            session.setAttribute(DeviceCookie.SESSION_ATTRIBUTE, devices.remember(request, response));
                            session.setAttribute("loggedInAt", Instant.now());
                            session.setAttribute("clientIp", request.getRemoteAddr());
                            String agent = request.getHeader("User-Agent");
                            if (agent != null) {
                                session.setAttribute("clientAgent", agent.substring(0, Math.min(agent.length(), 256)));
                            }
                            response.setStatus(204);
                        })
                        .failureHandler((request, response, error) ->
                                writeError(response, json, 401, 401, "账号或密码错误，或账号已锁定")))
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .build();
    }

    static void writeError(HttpServletResponse response, ObjectMapper json, int status, int code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        json.writeValue(response.getOutputStream(), R.fail(code, message));
    }
}
