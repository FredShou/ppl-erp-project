package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AccountAdmin {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final ApplicationEventPublisher events;

    public UserPage list(String keyword, int page, int size) {
        String pattern = "%" + keyword.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String filter = " WHERE username LIKE :pattern ESCAPE '!' OR display_name LIKE :pattern ESCAPE '!'";
        long total = jdbc.sql("SELECT COUNT(*) FROM erp_user" + filter).param("pattern", pattern).query(Long.class).single();
        List<UserSummary> records = jdbc.sql("""
                        SELECT id, username, display_name, administrator, super_administrator, locked FROM erp_user
                        """ + filter + " ORDER BY username, id LIMIT :size OFFSET :offset")
                .param("pattern", pattern).param("size", size).param("offset", (long) (page - 1) * size)
                .query(UserSummary.class).list();
        return new UserPage(records, total);
    }

    @Transactional(readOnly = true)
    public UserDetails details(long id) {
        var profile = profile(id);
        var roleIds = jdbc.sql("SELECT role_id FROM erp_user_role WHERE user_id = :id ORDER BY role_id")
                .param("id", id).query(Long.class).list();
        var groups = jdbc.sql("""
                        SELECT group_id, access_level, default_group FROM erp_group_member
                        WHERE user_id = :id ORDER BY group_id
                        """).param("id", id).query(Membership.class).list();
        return new UserDetails(profile, roleIds, groups);
    }

    @Transactional
    public long create(UserForm form, long actor) {
        String username = AccountDirectory.normalizeUsername(form.username());
        validateUsername(username);
        if ("admin".equals(username)) {
            throw new BizException("admin 是保留的超级管理员账号");
        }
        String email = text(form.email());
        var params = profileParams(form).addValue("username", username)
                .addValue("hash", passwords.encode(AccountDirectory.INITIAL_PASSWORD));
        boolean superAdmin = lockAdministration(actor);
        if (form.administrator() && !superAdmin) {
            throw new BizException("只有超级管理员可以创建管理员账号");
        }
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, company, department,
                            email, phone, administrator, locked, web_reports, signature, password_change_required)
                        VALUES (:username, :displayName, :hash, :company, :department, :email,
                            :phone, :administrator, :locked, :webReports, :signature, TRUE)
                        """).paramSource(params).update(key, "id");
        long id = Objects.requireNonNull(key.getKey()).longValue();
        replaceAssignments(id, form);
        if (!email.isEmpty()) {
            events.publishEvent(new AccountCreated(id, username, form.displayName().strip(), email));
        }
        return id;
    }

    @Transactional
    public void update(long id, UserForm form, long actor) {
        if (id == actor && (form.locked() || !form.administrator())) {
            throw new BizException("当前账号须保持管理员和启用状态，请在账号菜单修改自己的密码");
        }
        var params = profileParams(form).addValue("id", id);
        boolean superAdmin = lockAdministration(actor);
        var existing = profile(id);
        if (id != actor) {
            requireManageable(existing, superAdmin);
        }
        if (form.administrator() != existing.administrator() && !superAdmin) {
            throw new BizException("只有超级管理员可以分配或取消管理员权限");
        }
        if (!existing.username().equals(AccountDirectory.normalizeUsername(form.username()))) {
            throw new BizException("用户名创建后固定");
        }
        boolean revoke = existing.locked() != form.locked();
        jdbc.sql("""
                        UPDATE erp_user SET display_name = :displayName, company = :company,
                            department = :department, email = :email, phone = :phone, administrator = :administrator,
                            locked = :locked, web_reports = :webReports, signature = :signature,
                            credential_version = credential_version + :revoke
                        WHERE id = :id
                        """).paramSource(params.addValue("revoke", revoke ? 1 : 0)).update();
        replaceAssignments(id, form);
        if (revoke) {
            revokeSessions(existing.username());
        }
    }

    @Transactional
    public void resetPassword(long id, long actor) {
        if (id == actor) {
            throw new BizException("请在账号菜单修改自己的密码");
        }
        String initialHash = passwords.encode(AccountDirectory.INITIAL_PASSWORD);
        boolean superAdmin = lockAdministration(actor);
        var user = profile(id);
        requireManageable(user, superAdmin);
        jdbc.sql("""
                        UPDATE erp_user SET password_hash = :hash, password_change_required = TRUE,
                            credential_version = credential_version + 1, active_session_id = NULL
                        WHERE id = :id
                        """).param("hash", initialHash).param("id", id).update();
        revokeSessions(user.username());
    }

    @Transactional
    public void delete(long id, long actor) {
        if (id == actor) {
            throw new BizException("无法删除当前登录账号");
        }
        boolean superAdmin = lockAdministration(actor);
        var user = profile(id);
        requireManageable(user, superAdmin);
        jdbc.sql("DELETE FROM erp_user WHERE id = :id").param("id", id).update();
        revokeSessions(user.username());
    }

    @Transactional
    public void changePassword(ErpPrincipal principal, String sessionId, String currentPassword, String newPassword) {
        AccountDirectory.validateNewPassword(newPassword);
        var existing = jdbc.sql("""
                        SELECT password_hash, password_change_required FROM erp_user
                        WHERE id = :id AND locked = FALSE AND credential_version = :version AND active_session_id = :sessionId
                        """).param("id", principal.id()).param("version", principal.credentialVersion())
                .param("sessionId", sessionId).query(PasswordState.class).optional()
                .orElseThrow(() -> new BizException("账号状态已变化，请重新登录"));
        if (!existing.passwordChangeRequired() && (currentPassword == null || currentPassword.isBlank()
                || existing.passwordHash() == null || !passwords.matches(currentPassword, existing.passwordHash()))) {
            throw new BizException("当前密码错误");
        }
        if (existing.passwordChangeRequired() ? passwords.matches(newPassword, existing.passwordHash())
                : newPassword.equals(currentPassword)) {
            throw new BizException("新密码须与当前密码不同");
        }
        int changed = jdbc.sql("""
                        UPDATE erp_user SET password_hash = :password, password_change_required = FALSE,
                            credential_version = credential_version + 1, active_session_id = NULL
                        WHERE id = :id AND locked = FALSE AND credential_version = :version
                            AND active_session_id = :sessionId
                        """)
                .param("password", passwords.encode(newPassword)).param("id", principal.id())
                .param("version", principal.credentialVersion()).param("sessionId", sessionId).update();
        if (changed != 1) {
            throw new BizException("账号状态已变化，请重新登录");
        }
        revokeSessions(principal.getUsername());
    }

    private boolean lockAdministration(long actor) {
        jdbc.sql("SELECT id FROM erp_security_guard WHERE id = 1 FOR UPDATE").query(Integer.class).single();
        return jdbc.sql("""
                        SELECT super_administrator FROM erp_user
                        WHERE id = :id AND administrator = TRUE AND locked = FALSE AND password_change_required = FALSE
                        FOR UPDATE
                        """).param("id", actor).query(Boolean.class).optional()
                .orElseThrow(() -> new BizException("当前账号的管理权限已变更"));
    }

    private static void requireManageable(UserProfile user, boolean superAdmin) {
        if (user.superAdministrator()) {
            throw new BizException("超级管理员账号受保护");
        }
        if (user.administrator() && !superAdmin) {
            throw new BizException("只有超级管理员可以管理其他管理员账号");
        }
    }

    private UserProfile profile(long id) {
        return jdbc.sql("""
                        SELECT id, username, display_name, company, department, email, phone,
                            administrator, super_administrator, locked, web_reports, signature
                        FROM erp_user WHERE id = :id
                        """).param("id", id).query(UserProfile.class).optional()
                .orElseThrow(() -> new BizException("用户已不存在，请刷新列表"));
    }

    private void replaceAssignments(long id, UserForm form) {
        if (form.groups().stream().filter(Membership::defaultGroup).count() > 1) {
            throw new BizException("每个用户最多设置一个默认用户组");
        }
        if (form.groups().stream().map(Membership::groupId).distinct().count() != form.groups().size()) {
            throw new BizException("同一用户组只能添加一次");
        }
        jdbc.sql("DELETE FROM erp_user_role WHERE user_id = :id").param("id", id).update();
        for (long roleId : new HashSet<>(form.roleIds())) {
            jdbc.sql("INSERT INTO erp_user_role (user_id, role_id) VALUES (:id, :role)")
                    .param("id", id).param("role", roleId).update();
        }
        jdbc.sql("DELETE FROM erp_group_member WHERE user_id = :id").param("id", id).update();
        for (Membership group : form.groups()) {
            jdbc.sql("""
                            INSERT INTO erp_group_member (user_id, group_id, access_level, default_group)
                            VALUES (:id, :group, :level, :defaultGroup)
                            """).param("id", id).param("group", group.groupId()).param("level", group.accessLevel())
                    .param("defaultGroup", group.defaultGroup()).update();
        }
    }

    private void revokeSessions(String username) {
        jdbc.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :username").param("username", username).update();
    }

    private static MapSqlParameterSource profileParams(UserForm form) {
        return new MapSqlParameterSource().addValue("displayName", form.displayName().strip())
                .addValue("company", text(form.company())).addValue("department", text(form.department()))
                .addValue("email", text(form.email())).addValue("phone", text(form.phone()))
                .addValue("administrator", form.administrator()).addValue("locked", form.locked())
                .addValue("webReports", form.webReports()).addValue("signature", SignatureImage.validate(form.signature()));
    }

    private static String text(String value) {
        return Objects.toString(value, "").strip();
    }

    static void validateUsername(String username) {
        if (!username.matches("[a-z0-9][a-z0-9._-]{1,63}")) {
            throw new BizException("用户名须为 2 至 64 位，首位为英文字母或数字，可包含点、下划线和连字符");
        }
    }

    public record UserForm(
            @NotBlank @Size(max = 64) String username,
            @NotBlank @Size(max = 120) String displayName,
            @Size(max = 120) String company,
            @Size(max = 120) String department,
            @Email @Size(max = 254) String email,
            @Size(max = 40) String phone,
            @NotNull Boolean administrator,
            @NotNull Boolean locked,
            @NotNull Boolean webReports,
            @Size(max = 699080) String signature,
            @NotNull @Size(max = 100) List<@NotNull @Positive Long> roleIds,
            @NotNull @Size(max = 100) List<@NotNull @Valid Membership> groups
    ) {
    }

    public record Membership(@NotNull @Positive Long groupId, @NotNull @Min(0) @Max(99) Integer accessLevel,
                             boolean defaultGroup) {
    }

    public record UserPage(List<UserSummary> records, long total) {
    }

    record AccountCreated(long id, String username, String displayName, String email) {
    }

    private record PasswordState(String passwordHash, boolean passwordChangeRequired) {
    }

    public record UserSummary(long id, String username, String displayName, boolean administrator, boolean superAdministrator,
                              boolean locked) {
    }

    public record UserProfile(long id, String username, String displayName, String company, String department,
                              String email, String phone, boolean administrator, boolean superAdministrator, boolean locked,
                              boolean webReports, String signature) {
    }

    public record UserDetails(UserProfile profile, List<Long> roleIds, List<Membership> groups) {
    }
}
