package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AccountDirectory implements UserDetailsService {

    static final String INITIAL_PASSWORD = "123456";

    private final JdbcClient jdbc;

    @Override
    public ErpPrincipal loadUserByUsername(String username) {
        return jdbc.sql("""
                        SELECT id, username, credential_version, locked, password_hash
                        FROM erp_user WHERE username = :username AND password_hash IS NOT NULL
                        """)
                .param("username", normalizeUsername(username))
                .query((rs, row) -> new ErpPrincipal(rs.getLong("id"), rs.getString("username"),
                        rs.getLong("credential_version"), rs.getBoolean("locked"), rs.getString("password_hash")))
                .optional().orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));
    }

    public boolean activateSession(ErpPrincipal principal, String sessionId) {
        return jdbc.sql("""
                        UPDATE erp_user SET active_session_id = :sessionId
                        WHERE id = :id AND locked = FALSE AND credential_version = :version
                        """)
                .param("sessionId", sessionId).param("id", principal.id())
                .param("version", principal.credentialVersion()).update() == 1;
    }

    public Optional<Account> current(ErpPrincipal principal) {
        return jdbc.sql("""
                        SELECT id, username, display_name, administrator, super_administrator,
                            active_session_id, password_change_required
                        FROM erp_user WHERE id = :id AND locked = FALSE AND credential_version = :version
                        """)
                .param("id", principal.id()).param("version", principal.credentialVersion())
                .query(Account.class).optional();
    }

    public Set<String> permissions(Account account) {
        if (account.superAdministrator()) {
            return Set.of(Permissions.ADMIN, Permissions.SUPER_ADMIN);
        }
        if (account.administrator()) {
            return Set.of(Permissions.ADMIN);
        }
        return jdbc.sql("""
                        SELECT DISTINCT p.permission FROM erp_user_role ur
                        JOIN erp_role_permission p ON p.role_id = ur.role_id WHERE ur.user_id = :id
                        """).param("id", account.id()).query(String.class).set();
    }

    public static String normalizeUsername(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    public static void validateNewPassword(String password) {
        if (password.length() < 9 || password.length() > 128
                || !password.matches("(?s)(?=.*[A-Za-z])(?=.*[0-9]).*")) {
            throw new BizException("新密码须为 9 至 128 个字符，并包含英文字母和数字");
        }
    }

    public record Account(long id, String username, String displayName, boolean administrator, boolean superAdministrator,
                          String activeSessionId, boolean passwordChangeRequired) {
    }
}
