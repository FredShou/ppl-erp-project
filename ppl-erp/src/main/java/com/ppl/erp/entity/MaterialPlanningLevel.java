package com.ppl.erp.entity;

public enum MaterialPlanningLevel {
    WORK_ORDER("按工作单预留"),
    ORDER_GROUP("按订单组预留"),
    WAREHOUSE("按仓库预留");

    private final String label;

    MaterialPlanningLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
