package com.ppl.erp.security;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SampleOrderSaveRequest;
import com.ppl.erp.service.SampleOrderService;
import com.ppl.erp.vo.SampleOrderDetailVO;
import com.ppl.erp.vo.SampleOrderPage;
import com.ppl.erp.vo.SampleOrderSalesGroupOption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SalesGroupAccessTest {

    @Autowired
    private PermissionAdmin permissionAdmin;

    @Autowired
    private SalesGroupAccess salesGroupAccess;

    @Autowired
    private SampleOrderService sampleOrderService;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void linksSalesGroupsToUserGroupsAndEnforcesSampleOrderDataScope() {
        long t1Id = findSalesGroupId("T1");
        long t2Id = findSalesGroupId("T2");
        long t3Id = findSalesGroupId("T3");

        long groupT1 = permissionAdmin.saveGroup(null, new PermissionAdmin.GroupForm(
                "测试组T1", "仅看T1", List.of("样板单"), List.of(t1Id)
        ));
        long groupT2 = permissionAdmin.saveGroup(null, new PermissionAdmin.GroupForm(
                "测试组T2", "仅看T2", List.of("样板单"), List.of(t2Id)
        ));

        PermissionAdmin.GroupDetails t1Details = permissionAdmin.group(groupT1);
        assertThat(t1Details.salesGroupIds()).containsExactly(t1Id);

        assertThat(permissionAdmin.groups())
                .filteredOn(entry -> entry.id() == groupT1)
                .singleElement()
                .satisfies(entry -> assertThat(entry.salesGroupCodes()).containsExactly("T1"));

        long adminUserId = insertUser("test_sg_admin", "管理员", true);
        long t1UserId = insertUser("test_sg_t1", "T1用户", false);
        long multiUserId = insertUser("test_sg_multi", "多组用户", false);
        long unassignedUserId = insertUser("test_sg_none", "未分配用户", false);

        assignGroup(t1UserId, groupT1, true);
        assignGroup(multiUserId, groupT1, true);
        assignGroup(multiUserId, groupT2, false);

        SalesGroupScope adminScope = salesGroupAccess.resolveForUser(adminUserId);
        SalesGroupScope t1Scope = salesGroupAccess.resolveForUser(t1UserId);
        SalesGroupScope multiScope = salesGroupAccess.resolveForUser(multiUserId);
        SalesGroupScope unassignedScope = salesGroupAccess.resolveForUser(unassignedUserId);

        assertThat(adminScope.unrestricted()).isTrue();
        assertThat(t1Scope.unrestricted()).isFalse();
        assertThat(t1Scope.allowedCodes()).containsExactly("T1");
        assertThat(multiScope.allowedCodes()).containsExactlyInAnyOrder("T1", "T2");
        assertThat(unassignedScope.isEmpty()).isTrue();

        // Admin creates sample orders in T1, T2, T3
        String tag = "SG_TEST_" + System.nanoTime();
        SampleOrderDetailVO orderT1 = sampleOrderService.create(buildRequest("T1", tag + "_1"), "test_sg_admin", adminScope);
        SampleOrderDetailVO orderT2 = sampleOrderService.create(buildRequest("T2", tag + "_2"), "test_sg_admin", adminScope);
        SampleOrderDetailVO orderT3 = sampleOrderService.create(buildRequest("T3", tag + "_3"), "test_sg_admin", adminScope);

        // T1 user sees only T1
        SampleOrderPage t1List = sampleOrderService.list(tag, 1, 20, t1Scope);
        assertThat(t1List.records()).extracting("groupName").containsExactly("T1");
        assertThat(sampleOrderService.listSalesGroupOptions(t1Scope))
                .extracting(SampleOrderSalesGroupOption::code)
                .containsExactly("T1");
        assertThat(sampleOrderService.getDetail(orderT1.id(), t1Scope).id()).isEqualTo(orderT1.id());
        assertThatThrownBy(() -> sampleOrderService.getDetail(orderT2.id(), t1Scope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无权访问");
        assertThatThrownBy(() -> sampleOrderService.create(buildRequest("T2", tag + "_x"), "test_sg_t1", t1Scope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无权操作");
        assertThatThrownBy(() -> sampleOrderService.update(orderT1.id(), buildRequest("T2", tag + "_1"), "test_sg_t1", t1Scope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无权将样板单修改为销售分组");
        assertThatThrownBy(() -> sampleOrderService.delete(orderT2.id(), t1Scope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无权删除");

        // Multi-group user sees both T1 and T2, but not T3
        SampleOrderPage multiList = sampleOrderService.list(tag, 1, 20, multiScope);
        assertThat(multiList.records()).extracting("groupName").containsExactlyInAnyOrder("T1", "T2");
        assertThat(sampleOrderService.listSalesGroupOptions(multiScope))
                .extracting(SampleOrderSalesGroupOption::code)
                .containsExactly("T1", "T2");
        assertThatThrownBy(() -> sampleOrderService.getDetail(orderT3.id(), multiScope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无权访问");

        // Unassigned user sees nothing and cannot create
        SampleOrderPage noneList = sampleOrderService.list(tag, 1, 20, unassignedScope);
        assertThat(noneList.total()).isZero();
        assertThat(noneList.records()).isEmpty();
        assertThat(sampleOrderService.listSalesGroupOptions(unassignedScope)).isEmpty();
        assertThatThrownBy(() -> sampleOrderService.create(buildRequest("T1", tag + "_y"), "test_sg_none", unassignedScope))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未关联销售分组");

        // Admin sees all 3
        SampleOrderPage adminList = sampleOrderService.list(tag, 1, 20, adminScope);
        assertThat(adminList.records()).extracting("groupName").containsExactlyInAnyOrder("T1", "T2", "T3");
        assertThat(t3Id).isPositive();
    }

    private long findSalesGroupId(String code) {
        return jdbc.sql("SELECT id FROM base_sales_group WHERE code = :code")
                .param("code", code)
                .query(Long.class)
                .single();
    }

    private long insertUser(String username, String displayName, boolean administrator) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, administrator, locked)
                        VALUES (:username, :displayName, :administrator, FALSE)
                        """)
                .param("username", username)
                .param("displayName", displayName)
                .param("administrator", administrator)
                .update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    private void assignGroup(long userId, long groupId, boolean defaultGroup) {
        jdbc.sql("""
                        INSERT INTO erp_group_member (user_id, group_id, access_level, default_group)
                        VALUES (:userId, :groupId, 10, :defaultGroup)
                        """)
                .param("userId", userId)
                .param("groupId", groupId)
                .param("defaultGroup", defaultGroup)
                .update();
    }

    private static SampleOrderSaveRequest buildRequest(String groupName, String styleName) {
        SampleOrderSaveRequest.FormData form = new SampleOrderSaveRequest.FormData(
                "",
                groupName,
                "2026/12/18",
                "SS26",
                "",
                styleName,
                "客户A",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "已保存",
                "",
                ""
        );
        return new SampleOrderSaveRequest(form, null, null, null, null, false, null, null);
    }
}
