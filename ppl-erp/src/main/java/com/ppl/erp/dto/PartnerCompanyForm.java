package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PartnerCompanyForm(
        @NotBlank(message = "请输入代码") @Size(max = 32, message = "代码最多 32 个字符") String code,
        @NotBlank(message = "请输入名称") @Size(max = 120, message = "名称最多 120 个字符") String name,
        @Size(max = 120, message = "名称(2)最多 120 个字符") String alternateName,
        @Size(max = 16, message = "国家/地区最多 16 个字符") String countryCode,
        @Size(max = 80, message = "城市最多 80 个字符") String city,
        @Size(max = 16, message = "货币最多 16 个字符") String currencyCode,
        @Size(max = 120, message = "总公司最多 120 个字符") String parentCompany
) {
    public PartnerCompanyForm {
        code = clean(code);
        name = clean(name);
        alternateName = clean(alternateName);
        countryCode = clean(countryCode);
        city = clean(city);
        currencyCode = clean(currencyCode);
        parentCompany = clean(parentCompany);
    }

    static String clean(String text) {
        return text == null ? "" : text.strip();
    }
}
