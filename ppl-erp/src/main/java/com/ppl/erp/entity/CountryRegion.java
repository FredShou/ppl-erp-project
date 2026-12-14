package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_country_region")
public class CountryRegion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String region;
    private String countryCode;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
