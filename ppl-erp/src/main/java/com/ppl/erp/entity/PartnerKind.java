package com.ppl.erp.entity;

import java.util.Arrays;

public enum PartnerKind {
    CUSTOMER("customers", "客户"),
    SUPPLIER("suppliers", "供应商"),
    AGENT("agents", "代理商"),
    MANUFACTURER("manufacturers", "厂商"),
    EXPORTER_IMPORTER("exporters-importers", "出口商 / 入口商"),
    BANK("banks", "银行");

    private final String module;
    private final String label;

    PartnerKind(String module, String label) {
        this.module = module;
        this.label = label;
    }

    public String module() {
        return module;
    }

    public String label() {
        return label;
    }

    public static PartnerKind fromSheet(String sheet) {
        String label = sheet.strip().replace("&", "/").replace("＆", "/").replace(" ", "");
        return Arrays.stream(values())
                .filter(kind -> kind.label.replace(" ", "").equals(label))
                .findFirst().orElse(null);
    }
}
