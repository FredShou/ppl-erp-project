package com.ppl.erp.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 解析用户在「用户组 -> 关联销售分组」体系下的销售分组数据权限范围。
 */
@Service
@RequiredArgsConstructor
public class SalesGroupAccess {

    private final JdbcClient jdbc;

    public SalesGroupScope resolve(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return SalesGroupScope.emptyScope();
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(auth -> Permissions.ADMIN.equals(auth) || Permissions.SUPER_ADMIN.equals(auth));
        if (isAdmin) {
            return SalesGroupScope.unrestrictedScope();
        }
        if (authentication.getPrincipal() instanceof ErpPrincipal principal) {
            return resolveForUser(principal.id());
        }
        return SalesGroupScope.emptyScope();
    }

    public SalesGroupScope resolveForUser(long userId) {
        Boolean admin = jdbc.sql("""
                        SELECT (administrator OR super_administrator) FROM erp_user
                        WHERE id = :userId AND locked = FALSE
                        """)
                .param("userId", userId)
                .query(Boolean.class)
                .optional()
                .orElse(null);
        if (admin == null) {
            return SalesGroupScope.emptyScope();
        }
        if (admin) {
            return SalesGroupScope.unrestrictedScope();
        }
        List<String> codes = jdbc.sql("""
                        SELECT DISTINCT sg.code
                        FROM erp_group_member gm
                        JOIN erp_group_sales_group gsg ON gsg.group_id = gm.group_id
                        JOIN base_sales_group sg ON sg.id = gsg.sales_group_id
                        WHERE gm.user_id = :userId
                        ORDER BY sg.code
                        """)
                .param("userId", userId)
                .query(String.class)
                .list();
        return SalesGroupScope.ofCodes(codes);
    }
}
