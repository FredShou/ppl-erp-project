-- 为拉链类辅料新增品牌、材质属性字段
ALTER TABLE base_material
    ADD COLUMN zipper_brand VARCHAR(100) NOT NULL DEFAULT '' COMMENT '品牌（拉链辅料）' AFTER specification,
    ADD COLUMN zipper_material VARCHAR(100) NOT NULL DEFAULT '' COMMENT '材质（拉链辅料）' AFTER zipper_brand;
