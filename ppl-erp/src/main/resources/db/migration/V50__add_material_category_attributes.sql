-- 为物料表新增面料/辅料专属属性字段：
-- 面料（01）：边到边门幅、可裁门幅、成份、克重
-- 辅料（02）：规格
ALTER TABLE base_material
    ADD COLUMN edge_to_edge_width VARCHAR(100) NOT NULL DEFAULT '' COMMENT '边到边门幅（面料）' AFTER description,
    ADD COLUMN cuttable_width VARCHAR(100) NOT NULL DEFAULT '' COMMENT '可裁门幅（面料）' AFTER edge_to_edge_width,
    ADD COLUMN composition VARCHAR(255) NOT NULL DEFAULT '' COMMENT '成份（面料）' AFTER cuttable_width,
    ADD COLUMN gram_weight VARCHAR(100) NOT NULL DEFAULT '' COMMENT '克重（面料）' AFTER composition,
    ADD COLUMN specification VARCHAR(255) NOT NULL DEFAULT '' COMMENT '规格（辅料）' AFTER gram_weight;
