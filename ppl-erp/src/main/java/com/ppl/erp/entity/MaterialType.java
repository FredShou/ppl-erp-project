package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_material_type")
public class MaterialType {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parentId;
    private Integer level;
    private Integer sortOrder;
    private String code;
    private String codePrefix;
    private String name;
    private String name2;
    private String majorCategory;
    private String attr1;
    private String attr2;
    private String attr3;
    private String attr4;
    private String attr5;
    private String attr6;
    private String attr7;
    private String attr8;
    private String attr9;
    private String attr10;
    private Boolean warehouseManaged;
    private Boolean uniqueCode;
    private String itemAttr1;
    private String itemAttr2;
    private String itemAttr3;
    private String itemAttr4;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
