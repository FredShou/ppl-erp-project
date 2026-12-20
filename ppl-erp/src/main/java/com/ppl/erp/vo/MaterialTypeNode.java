package com.ppl.erp.vo;

import java.time.LocalDateTime;
import java.util.List;

public record MaterialTypeNode(
        Long id,
        Long parentId,
        String parentCode,
        String parentName,
        String pathName,
        Integer level,
        Integer sortOrder,
        String code,
        String codePrefix,
        String name,
        String name2,
        String majorCategory,
        String attr1,
        String attr2,
        String attr3,
        String attr4,
        String attr5,
        String attr6,
        String attr7,
        String attr8,
        String attr9,
        String attr10,
        Boolean warehouseManaged,
        Boolean uniqueCode,
        String itemAttr1,
        String itemAttr2,
        String itemAttr3,
        String itemAttr4,
        Boolean disabled,
        LocalDateTime updatedAt,
        boolean matched,
        List<MaterialTypeNode> children
) {
}
