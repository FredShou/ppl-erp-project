-- 去掉原一级「面料/辅料」包裹节点，改为两级结构：
-- 一级分类通过「大类」(01=主料 / 02=辅料) 区分，二级分类挂载在辅料分组下

-- 1. 兜底处理：若存在直接引用旧一级节点 ML/FL 的物料，先重映射到有效叶子分类
UPDATE base_material m
JOIN base_material_type old_root ON m.material_type_id = old_root.id
SET m.material_type_id = COALESCE(
    (SELECT id FROM base_material_type WHERE code = 'WO' LIMIT 1),
    m.material_type_id
)
WHERE old_root.parent_id IS NULL AND old_root.code = 'ML';

UPDATE base_material m
JOIN base_material_type old_root ON m.material_type_id = old_root.id
SET m.material_type_id = COALESCE(
    (SELECT id FROM base_material_type WHERE code = 'FLA-OT' LIMIT 1),
    (SELECT id FROM base_material_type WHERE code = 'WO' LIMIT 1),
    m.material_type_id
)
WHERE old_root.parent_id IS NULL AND old_root.code = 'FL';

-- 2. 将原二级节点（面料下的 WO/KN/LN/JG 与辅料下的 A/B/C/D类辅料）提升为一级分类
UPDATE base_material_type child
JOIN base_material_type root ON child.parent_id = root.id
SET child.parent_id = NULL,
    child.level = 1,
    child.major_category = CASE WHEN root.code = 'ML' THEN '01' ELSE '02' END
WHERE root.parent_id IS NULL AND root.code IN ('ML', 'FL');

-- 3. 将原三级节点提升为二级分类，统一大类为辅料 (02)
UPDATE base_material_type
SET level = 2,
    major_category = '02'
WHERE level = 3;

-- 4. 删除已无子节点的原一级包裹节点 ML / FL
DELETE FROM base_material_type
WHERE parent_id IS NULL
  AND code IN ('ML', 'FL')
  AND id NOT IN (SELECT DISTINCT parent_id FROM (SELECT parent_id FROM base_material_type WHERE parent_id IS NOT NULL) t);

-- 5. 统一大类编码为 01(主料) / 02(辅料) 并重置一级分类顺序
UPDATE base_material_type
SET major_category = CASE WHEN major_category = '01' THEN '01' ELSE '02' END;

UPDATE base_material_type SET sort_order = 1 WHERE code = 'WO' AND level = 1;
UPDATE base_material_type SET sort_order = 2 WHERE code = 'KN' AND level = 1;
UPDATE base_material_type SET sort_order = 3 WHERE code = 'LN' AND level = 1;
UPDATE base_material_type SET sort_order = 4 WHERE code = 'JG' AND level = 1;
UPDATE base_material_type SET sort_order = 5 WHERE code = 'FL-A' AND level = 1;
UPDATE base_material_type SET sort_order = 6 WHERE code = 'FL-B' AND level = 1;
UPDATE base_material_type SET sort_order = 7 WHERE code = 'FL-C' AND level = 1;
UPDATE base_material_type SET sort_order = 8 WHERE code = 'FL-D' AND level = 1;
