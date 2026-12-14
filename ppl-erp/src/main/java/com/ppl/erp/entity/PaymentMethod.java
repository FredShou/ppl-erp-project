package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_payment_method")
public class PaymentMethod {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String description;
    private Boolean letterOfCredit;
    private Integer paymentDays;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
