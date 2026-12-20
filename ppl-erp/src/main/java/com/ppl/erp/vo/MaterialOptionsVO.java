package com.ppl.erp.vo;

import com.ppl.erp.entity.MeasurementUnitType;

import java.util.List;

public record MaterialOptionsVO(
        List<MaterialTypeOption> materialTypes,
        List<UnitOption> measurementUnits,
        List<PartnerOption> customers,
        List<PartnerOption> suppliers,
        List<CurrencyOption> currencies,
        List<String> zipperBrands,
        List<String> zipperMaterials,
        List<String> zipperSliders,
        List<String> zipperTeethColors
) {
    public record MaterialTypeOption(
            Long id,
            Long parentId,
            Integer level,
            String code,
            String codePrefix,
            String majorCategory,
            String name,
            String name2,
            String pathName,
            boolean leaf,
            List<AttributeDef> attributeDefs,
            Boolean disabled
    ) {
    }

    public record AttributeDef(String key, String label) {
    }

    public record UnitOption(
            Long id,
            String code,
            String name,
            MeasurementUnitType unitType,
            String unitTypeLabel,
            Boolean disabled
    ) {
    }

    public record PartnerOption(
            Long id,
            String code,
            String name,
            String currencyCode,
            Boolean disabled
    ) {
    }

    public record CurrencyOption(
            String code,
            String name,
            Boolean disabled
    ) {
    }
}
