package com.ppl.erp.entity;

public enum MeasurementUnitType {
    QTY("数量"),
    LENGTH("长度"),
    AREA("面积"),
    VOLUME("体积"),
    WEIGHT("重量");

    private final String label;

    MeasurementUnitType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
