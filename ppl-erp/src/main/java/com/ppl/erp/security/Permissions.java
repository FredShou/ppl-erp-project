package com.ppl.erp.security;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class Permissions {

    public static final String ADMIN = "SYSTEM_ADMIN";
    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final List<Module> MODULES = Stream.concat(Stream.of(
            new Module("country-regions", "国家/地区"),
            new Module("currencies", "货币"),
            new Module("measurement-units", "度量单位"),
            new Module("payment-methods", "付款方式"),
            new Module("price-terms", "价格条款"),
            new Module("shipping-methods", "船运方法"),
            new Module("warehouses", "仓库"),
            new Module("expense-types", "费用类型"),
            new Module("garment-types", "成衣类型"),
            new Module("seasons", "季节"),
            new Module("processing-categories", "加工类别"),
            new Module("process-vocabularies", "工序词库"),
            new Module("style-process-sheets", "款式工序表"),
            new Module("action-codes", "动作代码"),
            new Module("standard-times", "标准工时")
    ), PartnerAccess.modules().stream()).toList();

    private Permissions() {
    }

    public static boolean configurable(String permission) {
        return MODULES.stream().anyMatch(module ->
                module.read().equals(permission) || module.write().equals(permission));
    }

    public static boolean allows(Set<String> permissions, String... required) {
        return permissions.contains(ADMIN) || Arrays.stream(required).anyMatch(permissions::contains);
    }

    public record Module(String key, String label) {
        public String read() {
            return key + ":read";
        }

        public String write() {
            return key + ":write";
        }
    }
}
