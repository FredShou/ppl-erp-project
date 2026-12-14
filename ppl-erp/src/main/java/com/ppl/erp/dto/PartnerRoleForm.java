package com.ppl.erp.dto;

import com.ppl.erp.entity.PartnerKind;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static com.ppl.erp.dto.PartnerCompanyForm.clean;

public record PartnerRoleForm(
        @NotNull(message = "请选择身份") PartnerKind kind,
        @NotNull(message = "请选择启停状态") Boolean disabled,
        @Size(max = 120, message = "付款期限最多 120 个字符") String paymentTerm,
        @Size(max = 120, message = "价格条款最多 120 个字符") String priceTerm,
        @Size(max = 80, message = "账号最多 80 个字符") String accountNumber,
        @Size(max = 120, message = "开户行最多 120 个字符") String bankName,
        @Size(max = 40, message = "国际代码最多 40 个字符") String internationalCode,
        @Size(max = 80, message = "税号最多 80 个字符") String taxNumber,
        boolean hasImage
) {
    public PartnerRoleForm {
        paymentTerm = kind == PartnerKind.BANK ? "" : clean(paymentTerm);
        priceTerm = kind == PartnerKind.BANK ? "" : clean(priceTerm);
        accountNumber = kind == PartnerKind.BANK ? clean(accountNumber) : "";
        bankName = kind == PartnerKind.BANK ? clean(bankName) : "";
        internationalCode = kind == PartnerKind.BANK ? clean(internationalCode) : "";
        taxNumber = kind == PartnerKind.BANK ? clean(taxNumber) : "";
        hasImage = kind == PartnerKind.EXPORTER_IMPORTER && hasImage;
    }
}
