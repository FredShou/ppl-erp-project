package com.ppl.erp.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 当前用户可见/可操作的销售分组数据范围。
 * <ul>
 *     <li>{@code unrestricted == true}：管理员（含超级管理员），可访问全部销售分组数据。</li>
 *     <li>{@code unrestricted == false}：普通用户，仅可访问 {@code allowedCodes} 中包含的销售分组；为空表示不可访问任何数据。</li>
 * </ul>
 */
public record SalesGroupScope(boolean unrestricted, Set<String> allowedCodes) {

    private static final SalesGroupScope UNRESTRICTED = new SalesGroupScope(true, Set.of());
    private static final SalesGroupScope EMPTY = new SalesGroupScope(false, Set.of());

    public SalesGroupScope {
        if (unrestricted) {
            allowedCodes = Set.of();
        } else if (allowedCodes == null || allowedCodes.isEmpty()) {
            allowedCodes = Set.of();
        } else {
            Set<String> normalized = new LinkedHashSet<>();
            for (String code : allowedCodes) {
                if (code != null && !code.isBlank()) {
                    normalized.add(code.strip());
                }
            }
            allowedCodes = Set.copyOf(normalized);
        }
    }

    public static SalesGroupScope unrestrictedScope() {
        return UNRESTRICTED;
    }

    public static SalesGroupScope emptyScope() {
        return EMPTY;
    }

    public static SalesGroupScope ofCodes(Collection<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return EMPTY;
        }
        return new SalesGroupScope(false, new LinkedHashSet<>(codes));
    }

    public boolean isEmpty() {
        return !unrestricted && allowedCodes.isEmpty();
    }

    public boolean canAccess(String groupName) {
        if (unrestricted) {
            return true;
        }
        if (groupName == null || groupName.isBlank()) {
            return false;
        }
        return allowedCodes.contains(groupName.strip());
    }
}
