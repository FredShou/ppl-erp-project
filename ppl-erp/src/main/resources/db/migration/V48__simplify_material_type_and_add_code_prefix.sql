-- 简化物料种类层级结构并新增「物料编号开头」(code_prefix) 字段
ALTER TABLE base_material_type
    ADD COLUMN code_prefix VARCHAR(32) NOT NULL DEFAULT '' COMMENT '物料编号开头（前缀）' AFTER code;

-- 暂存旧数据代码前缀，避免与新结构唯一索引冲突
UPDATE base_material_type
SET code = CONCAT('OLD_', id, '_', LEFT(code, 20));

-- 一级大类：面料 / 辅料
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    NULL, 1, 1, 'ML', '', '面料', 'Fabric', '01',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_ml = LAST_INSERT_ID();

INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    NULL, 1, 2, 'FL', '', '辅料', 'Accessories', '02',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_fl = LAST_INSERT_ID();

-- 面料下级（二级叶子分类）：WO-梭织 / KN-针织 / LN-粘衬 / 加工(JG)
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    attr1, attr2, attr3, attr4, attr5, attr6,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES
(@id_ml, 2, 1, 'WO', 'WO', '梭织', 'Woven', '01', '成分', '纱质结构', '克重', '采购门幅', '有效门幅', '后处理工艺', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_ml, 2, 2, 'KN', 'KN', '针织', 'Knitting', '01', '成分', '纱织结构', '克重', '有效门幅', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_ml, 2, 3, 'LN', 'LN', '粘衬', 'Lining', '01', '采购门幅', '有效门幅', '规格', '', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_ml, 2, 4, 'JG', 'JG', '加工', 'Process', '01', '工艺说明', '', '', '', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6));

-- 辅料下级（二级分组）：A类辅料 / B类辅料 / C类辅料 / D类辅料
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    @id_fl, 2, 1, 'FL-A', '', 'A类辅料', 'Class A Accessories', '02',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_fl_a = LAST_INSERT_ID();

INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    @id_fl, 2, 2, 'FL-B', '', 'B类辅料', 'Class B Accessories', '12',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_fl_b = LAST_INSERT_ID();

INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    @id_fl, 2, 3, 'FL-C', '', 'C类辅料', 'Class C Accessories', '22',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_fl_c = LAST_INSERT_ID();

INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES (
    @id_fl, 2, 4, 'FL-D', '', 'D类辅料', 'Class D Accessories', '03',
    FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)
);
SET @id_fl_d = LAST_INSERT_ID();

-- A类辅料（三级细分）：缝线 / 拉链 / 罗纹 / 织带 / 填充 / 其他
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    attr1, attr2, attr3,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES
(@id_fl_a, 3, 1, 'TH', 'TH', '缝线', 'Threads', '02', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_a, 3, 2, 'ZP', 'ZP', '拉链', 'Zipper', '02', '拉头', '左/右插', '规格', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_a, 3, 3, 'RI', 'RI', '罗纹', 'Rib', '02', '成分', '纱质结构', '克重', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_a, 3, 4, 'ZD', 'ZD', '织带', 'Ribbon', '02', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_a, 3, 5, 'FI', 'FI', '填充', 'Filler', '02', '成分', '克重', '标准', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_a, 3, 6, 'FLA-OT', 'FLA', '其他', 'Other Class A', '02', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6));

-- B类辅料（三级细分）：唛标 / 其他
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    attr1, attr2, attr3,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES
(@id_fl_b, 3, 1, 'LB', 'LB', '唛标', 'Label', '12', '材质', '规格', '用途', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_b, 3, 2, 'FLB-OT', 'FLB', '其他', 'Other Class B', '12', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6));

-- C类辅料（三级细分）：金属扣 / 树脂扣 / 气眼 / 其他
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    attr1, attr2, attr3,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES
(@id_fl_c, 3, 1, 'JSK', 'JSK', '金属扣', 'Metal Button', '22', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_c, 3, 2, 'SZK', 'SZK', '树脂扣', 'Resin Button', '22', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_c, 3, 3, 'EL', 'EL', '气眼', 'Eyelets', '22', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_c, 3, 4, 'FLC-OT', 'FLC', '其他', 'Other Class C', '22', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6));

-- D类辅料（三级细分）：纸箱 / 防潮袋 / 胶袋 / 拷贝纸 / 干燥剂 / 其他
INSERT INTO base_material_type (
    parent_id, level, sort_order, code, code_prefix, name, name2, major_category,
    attr1, attr2, attr3,
    warehouse_managed, unique_code, disabled, updated_at
) VALUES
(@id_fl_d, 3, 1, 'ZX', 'ZX', '纸箱', 'Carton', '03', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_d, 3, 2, 'FCD', 'FCD', '防潮袋', 'Moisture-proof Bag', '03', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_d, 3, 3, 'JD', 'JD', '胶袋', 'Polybag', '03', '材质', '规格', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_d, 3, 4, 'KBZ', 'KBZ', '拷贝纸', 'Tissue Paper', '03', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_d, 3, 5, 'GZJ', 'GZJ', '干燥剂', 'Desiccant', '03', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6)),
(@id_fl_d, 3, 6, 'FLD-OT', 'FLD', '其他', 'Other Class D', '03', '规格', '', '', FALSE, TRUE, FALSE, CURRENT_TIMESTAMP(6));

-- 若已有物料记录引用旧分类，按原代码映射到新分类（无精确匹配时归入 WO）
UPDATE base_material m
JOIN base_material_type old_t ON m.material_type_id = old_t.id
SET m.material_type_id = COALESCE(
    (
        SELECT new_t.id
        FROM base_material_type new_t
        WHERE new_t.id >= @id_ml
          AND new_t.code = SUBSTRING_INDEX(old_t.code, '_', -1)
        LIMIT 1
    ),
    (
        SELECT new_t.id
        FROM base_material_type new_t
        WHERE new_t.id >= @id_ml
          AND new_t.code = CASE SUBSTRING_INDEX(old_t.code, '_', -1)
              WHEN 'RB' THEN 'ZD'
              WHEN 'BT' THEN 'JSK'
              WHEN 'PK' THEN 'ZX'
              ELSE 'WO'
          END
        LIMIT 1
    )
)
WHERE old_t.id < @id_ml;

-- 清理旧层级节点（先删子级再删父级）
DELETE FROM base_material_type WHERE id < @id_ml AND level = 3;
DELETE FROM base_material_type WHERE id < @id_ml AND level = 2;
DELETE FROM base_material_type WHERE id < @id_ml AND level = 1;
DELETE FROM base_material_type WHERE id < @id_ml;
