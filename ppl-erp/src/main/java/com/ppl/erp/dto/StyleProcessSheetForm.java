package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StyleProcessSheetForm(
        @NotBlank(message = "请输入订单编号") @Size(max = 120, message = "订单编号最多 120 个字符") String orderNumber,
        @NotBlank(message = "请输入款式描述") @Size(max = 500, message = "款式描述最多 500 个字符") String styleDescription,
        @NotBlank(message = "请输入客户") @Size(max = 120, message = "客户最多 120 个字符") String customer,
        @NotBlank(message = "请输入款式编号") @Size(max = 120, message = "款式编号最多 120 个字符") String styleNumber,
        @NotNull(message = "请选择分析日期") LocalDateTime analysisDate,
        @Size(max = 120, message = "分析员最多 120 个字符") String analyst,
        @NotNull(message = "请输入 GST 时间") @PositiveOrZero(message = "GST 时间不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "GST 时间最多 8 位整数和 2 位小数") BigDecimal gstMinutes,
        @Size(max = 500, message = "图片地址最多 500 个字符") String imageUrl,
        @NotNull(message = "请输入工序号") @Min(value = 1, message = "工序号必须大于 0") Integer processNo,
        @Size(max = 64, message = "视频编码最多 64 个字符") String videoCode,
        @NotBlank(message = "请输入工序描述") @Size(max = 500, message = "工序描述最多 500 个字符") String processDescription,
        @NotBlank(message = "请输入机器类型") @Size(max = 120, message = "机器类型最多 120 个字符") String machineType,
        @NotBlank(message = "请输入面料类型") @Size(max = 64, message = "面料类型最多 64 个字符") String fabricType,
        @NotBlank(message = "请输入工序等级") @Size(max = 16, message = "工序等级最多 16 个字符") String processGrade,
        @NotNull(message = "请输入基础时间") @PositiveOrZero(message = "基础时间不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "基础时间最多 8 位整数和 2 位小数") BigDecimal basicTime,
        @NotNull(message = "请输入 GST 时间分钟") @PositiveOrZero(message = "GST 时间分钟不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "GST 时间分钟最多 8 位整数和 2 位小数") BigDecimal gstTimeMinutes,
        @NotNull(message = "请输入视频时间") @PositiveOrZero(message = "视频时间不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "视频时间最多 8 位整数和 2 位小数") BigDecimal videoTimeMinutes,
        @NotNull(message = "请输入速度分") @PositiveOrZero(message = "速度分不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "速度分最多 8 位整数和 2 位小数") BigDecimal speedFactor,
        @NotNull(message = "请输入最终时间") @PositiveOrZero(message = "最终时间不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "最终时间最多 8 位整数和 2 位小数") BigDecimal finalTime
) {
    public StyleProcessSheetForm {
        orderNumber = clean(orderNumber);
        styleDescription = clean(styleDescription);
        customer = clean(customer);
        styleNumber = clean(styleNumber);
        analyst = clean(analyst);
        imageUrl = clean(imageUrl);
        videoCode = clean(videoCode);
        processDescription = clean(processDescription);
        machineType = clean(machineType);
        fabricType = clean(fabricType);
        processGrade = clean(processGrade);
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}
