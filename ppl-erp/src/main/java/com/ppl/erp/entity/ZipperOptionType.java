package com.ppl.erp.entity;

public enum ZipperOptionType {
    BRAND("品牌"),
    MATERIAL("材质"),
    SLIDER("拉头"),
    TEETH_COLOR("拉齿颜色");

    private final String label;

    ZipperOptionType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
