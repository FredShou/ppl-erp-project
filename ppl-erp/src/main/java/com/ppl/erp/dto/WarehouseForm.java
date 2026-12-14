package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WarehouseForm(
        @NotBlank(message = "请输入代码")
        @Size(max = 32, message = "代码最多 32 个字符")
        String code,
        @NotBlank(message = "请输入名称")
        @Size(max = 120, message = "名称最多 120 个字符")
        String name,
        @Size(max = 64, message = "工厂最多 64 个字符")
        String factory,
        @Size(max = 64, message = "城市最多 64 个字符")
        String city,
        @NotNull(message = "请选择是否使用仓库管理")
        Boolean warehouseManaged
) {
    public WarehouseForm {
        code = code == null ? null : code.strip();
        name = name == null ? null : name.strip();
        factory = factory == null ? "" : factory.strip();
        city = city == null ? "" : city.strip();
    }
}
