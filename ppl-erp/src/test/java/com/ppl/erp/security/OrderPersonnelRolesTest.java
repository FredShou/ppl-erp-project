package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import com.ppl.erp.vo.SampleOrderPersonnelOptionsVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class OrderPersonnelRolesTest {

    @Autowired
    private PermissionAdmin permissionAdmin;

    @Autowired
    private OrderPersonnelDirectory orderPersonnelDirectory;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void builtInOrderPersonnelRolesExistAndAreProtected() {
        Map<String, PermissionAdmin.NamedEntry> byName = permissionAdmin.roles().stream()
                .collect(Collectors.toMap(PermissionAdmin.NamedEntry::name, r -> r));

        assertThat(byName).containsKeys("版师", "采购者", "工艺员", "外销员");
        for (String roleName : List.of("版师", "采购者", "工艺员", "外销员")) {
            PermissionAdmin.NamedEntry entry = byName.get(roleName);
            assertThat(entry.builtIn()).isTrue();
            assertThat(permissionAdmin.role(entry.id()).builtIn()).isTrue();

            assertThatThrownBy(() -> permissionAdmin.deleteRole(entry.id()))
                    .isInstanceOf(BizException.class)
                    .hasMessageContaining("系统内置角色不可删除");

            assertThatThrownBy(() -> permissionAdmin.saveRole(
                    entry.id(),
                    new PermissionAdmin.RoleForm(roleName + "-改名", entry.description(), List.of())
            ))
                    .isInstanceOf(BizException.class)
                    .hasMessageContaining("系统内置角色名称不可修改");
        }
    }

    @Test
    void listsUnlockedUsersGroupedByOrderPersonnelRoles() {
        long merchId = insertUser("test_merch_u1", "测试外销员", false);
        long patternId = insertUser("test_pattern_u1", "测试版师", false);
        long techId = insertUser("test_tech_u1", "测试工艺员", false);
        long buyerId = insertUser("test_buyer_u1", "测试采购者", false);
        long lockedBuyerId = insertUser("test_buyer_locked", "锁定采购者", true);

        assignRole(merchId, OrderPersonnelDirectory.ROLE_MERCHANDISER);
        assignRole(patternId, OrderPersonnelDirectory.ROLE_PATTERN_MAKER);
        assignRole(techId, OrderPersonnelDirectory.ROLE_TECHNICIAN);
        assignRole(buyerId, OrderPersonnelDirectory.ROLE_BUYER);
        assignRole(lockedBuyerId, OrderPersonnelDirectory.ROLE_BUYER);

        SampleOrderPersonnelOptionsVO options = orderPersonnelDirectory.listOptions();

        assertThat(options.merchandisers())
                .extracting(SampleOrderPersonnelOptionsVO.PersonnelOption::username)
                .contains("test_merch_u1");
        assertThat(options.patternMakers())
                .extracting(SampleOrderPersonnelOptionsVO.PersonnelOption::username)
                .contains("test_pattern_u1");
        assertThat(options.technicians())
                .extracting(SampleOrderPersonnelOptionsVO.PersonnelOption::username)
                .contains("test_tech_u1");
        assertThat(options.buyers())
                .extracting(SampleOrderPersonnelOptionsVO.PersonnelOption::username)
                .contains("test_buyer_u1")
                .doesNotContain("test_buyer_locked");
    }

    private long insertUser(String username, String displayName, boolean locked) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, locked)
                        VALUES (:username, :displayName, :locked)
                        """)
                .param("username", username)
                .param("displayName", displayName)
                .param("locked", locked)
                .update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    private void assignRole(long userId, String systemCode) {
        long roleId = jdbc.sql("SELECT id FROM erp_role WHERE system_code = :code")
                .param("code", systemCode)
                .query(Long.class)
                .single();
        jdbc.sql("INSERT INTO erp_user_role (user_id, role_id) VALUES (:userId, :roleId)")
                .param("userId", userId)
                .param("roleId", roleId)
                .update();
    }
}
