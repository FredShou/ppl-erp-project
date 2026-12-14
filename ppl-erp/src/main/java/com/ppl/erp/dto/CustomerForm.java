package com.ppl.erp.dto;

import com.ppl.erp.entity.PartnerKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CustomerForm(
        @NotBlank(message = "请输入代码") @Size(max = 32, message = "代码最多 32 个字符") String code,
        @NotBlank(message = "请输入名称") @Size(max = 120, message = "名称最多 120 个字符") String name,
        @Size(max = 120, message = "名称(2)最多 120 个字符") String alternateName,
        @Size(max = 16, message = "国家最多 16 个字符") String countryCode,
        @Size(max = 80, message = "城市最多 80 个字符") String city,
        @Size(max = 16, message = "货币最多 16 个字符") String currencyCode,
        @Size(max = 120, message = "总公司最多 120 个字符") String parentCompany,
        @Size(max = 120, message = "付款期限最多 120 个字符") String paymentTerm,
        @Size(max = 120, message = "价格条款最多 120 个字符") String priceTerm,
        @NotNull(message = "请选择启停状态") Boolean disabled
) {
    public CustomerForm {
        code = clean(code);
        name = clean(name);
        alternateName = clean(alternateName);
        countryCode = clean(countryCode);
        city = clean(city);
        currencyCode = clean(currencyCode);
        parentCompany = clean(parentCompany);
        paymentTerm = clean(paymentTerm);
        priceTerm = clean(priceTerm);
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    public PartnerCompanyForm company() {
        return new PartnerCompanyForm(code, name, alternateName, countryCode, city, currencyCode, parentCompany);
    }

    public PartnerRoleForm role() {
        return new PartnerRoleForm(PartnerKind.CUSTOMER, disabled, paymentTerm, priceTerm, "", "", "", "", false);
    }
}
