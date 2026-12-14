package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class PermissionAdmin {

    private final JdbcClient jdbc;

    public List<NamedEntry> roles() {
        return jdbc.sql("""
                        SELECT r.id, r.name, r.description,
                            (SELECT COUNT(*) FROM erp_user_role ur WHERE ur.role_id = r.id) AS member_count
                        FROM erp_role r ORDER BY r.name
                        """).query(NamedEntry.class).list();
    }

    public List<NamedEntry> groups() {
        return jdbc.sql("""
                        SELECT g.id, g.name, g.description,
                            (SELECT COUNT(*) FROM erp_group_member gm WHERE gm.group_id = g.id) AS member_count
                        FROM erp_user_group g ORDER BY g.name
                        """).query(NamedEntry.class).list();
    }

    @Transactional(readOnly = true)
    public RoleDetails role(long id) {
        var entry = entry("erp_role", id);
        var permissions = jdbc.sql("SELECT permission FROM erp_role_permission WHERE role_id = :id ORDER BY permission")
                .param("id", id).query(String.class).list();
        var members = jdbc.sql("""
                        SELECT u.id, u.username, u.display_name
                        FROM erp_user_role ur JOIN erp_user u ON u.id = ur.user_id
                        WHERE ur.role_id = :id ORDER BY u.username
                        """).param("id", id).query(RoleMember.class).list();
        return new RoleDetails(entry.name(), entry.description(), permissions, members);
    }

    @Transactional(readOnly = true)
    public GroupDetails group(long id) {
        var entry = entry("erp_user_group", id);
        var types = jdbc.sql("""
                        SELECT document_type FROM erp_group_document WHERE group_id = :id ORDER BY document_type
                        """).param("id", id).query(String.class).list();
        var members = jdbc.sql("""
                        SELECT u.id, u.username, u.display_name, gm.access_level, gm.default_group
                        FROM erp_group_member gm JOIN erp_user u ON u.id = gm.user_id
                        WHERE gm.group_id = :id ORDER BY u.username
                        """).param("id", id).query(GroupMember.class).list();
        return new GroupDetails(entry.name(), entry.description(), types, members);
    }

    @Transactional
    public long saveRole(Long id, RoleForm form) {
        if (form.permissions().stream().anyMatch(permission -> !Permissions.configurable(permission))) {
            throw new BizException("包含未定义的模块权限");
        }
        long roleId = saveEntry("erp_role", id, form.name(), form.description());
        jdbc.sql("DELETE FROM erp_role_permission WHERE role_id = :id").param("id", roleId).update();
        for (String permission : new TreeSet<>(form.permissions())) {
            jdbc.sql("INSERT INTO erp_role_permission (role_id, permission) VALUES (:id, :permission)")
                    .param("id", roleId).param("permission", permission).update();
        }
        return roleId;
    }

    @Transactional
    public long saveGroup(Long id, GroupForm form) {
        long groupId = saveEntry("erp_user_group", id, form.name(), form.description());
        jdbc.sql("DELETE FROM erp_group_document WHERE group_id = :id").param("id", groupId).update();
        var types = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        form.documentTypes().stream().map(String::strip).forEach(types::add);
        for (String type : types) {
            jdbc.sql("INSERT INTO erp_group_document (group_id, document_type) VALUES (:id, :type)")
                    .param("id", groupId).param("type", type).update();
        }
        return groupId;
    }

    public void deleteRole(long id) {
        deleteEntry("erp_role", id);
    }

    public void deleteGroup(long id) {
        deleteEntry("erp_user_group", id);
    }

    private Entry entry(String table, long id) {
        return jdbc.sql("SELECT name, description FROM " + table + " WHERE id = :id")
                .param("id", id).query(Entry.class).optional()
                .orElseThrow(() -> new BizException("配置已不存在，请刷新列表"));
    }

    private long saveEntry(String table, Long id, String name, String description) {
        String text = Objects.toString(description, "").strip();
        if (id == null) {
            var key = new GeneratedKeyHolder();
            jdbc.sql("INSERT INTO " + table + " (name, description) VALUES (:name, :description)")
                    .param("name", name.strip()).param("description", text).update(key, "id");
            return Objects.requireNonNull(key.getKey()).longValue();
        }
        requireUpdated(jdbc.sql("UPDATE " + table + " SET name = :name, description = :description WHERE id = :id")
                .param("id", id).param("name", name.strip()).param("description", text).update());
        return id;
    }

    private void deleteEntry(String table, long id) {
        requireUpdated(jdbc.sql("DELETE FROM " + table + " WHERE id = :id").param("id", id).update());
    }

    private static void requireUpdated(int rows) {
        if (rows == 0) {
            throw new BizException("配置已不存在，请刷新列表");
        }
    }

    private record Entry(String name, String description) {
    }

    public record NamedEntry(long id, String name, String description, long memberCount) {
    }

    public record RoleMember(long id, String username, String displayName) {
    }

    public record GroupMember(long id, String username, String displayName, int accessLevel, boolean defaultGroup) {
    }

    public record RoleDetails(String name, String description, List<String> permissions, List<RoleMember> members) {
    }

    public record GroupDetails(String name, String description, List<String> documentTypes, List<GroupMember> members) {
    }

    public record RoleForm(@NotBlank @Size(max = 80) String name, @Size(max = 255) String description,
                           @NotNull @Size(max = 64) List<@NotBlank @Size(max = 64) String> permissions) {
    }

    public record GroupForm(@NotBlank @Size(max = 80) String name, @Size(max = 255) String description,
                            @NotNull @Size(max = 100) List<@NotBlank @Size(max = 80) String> documentTypes) {
    }
}
