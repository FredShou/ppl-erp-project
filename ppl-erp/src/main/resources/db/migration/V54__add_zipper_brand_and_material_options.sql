-- 扩展拉链选项类型，纳入品牌（BRAND）与材质（MATERIAL）维护
ALTER TABLE base_zipper_option
    MODIFY COLUMN option_type VARCHAR(32) NOT NULL COMMENT '选项类型：BRAND=品牌, MATERIAL=材质, SLIDER=拉头, TEETH_COLOR=拉齿颜色',
    DROP CHECK chk_zipper_option_type,
    ADD CONSTRAINT chk_zipper_option_type CHECK (option_type IN ('BRAND', 'MATERIAL', 'SLIDER', 'TEETH_COLOR'));

-- 拉链品牌默认数据
INSERT INTO base_zipper_option (option_type, value, sort_order, remark, disabled, updated_at) VALUES
('BRAND', 'YKK', 1, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'RIRI', 2, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'Lampo', 3, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'IDEAL Fastener', 4, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'YBS', 5, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'Talon', 6, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'SBS（浔兴）', 7, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'SAB（伟星）', 8, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'YCC（东龙）', 9, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'HSD（华圣达）', 10, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'CMZ（驰马）', 11, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', '3F（福兴）', 12, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', 'KEE（开易）', 13, '', FALSE, CURRENT_TIMESTAMP(6)),
('BRAND', '和合（HEHE）', 14, '', FALSE, CURRENT_TIMESTAMP(6));

-- 拉链材质默认数据
INSERT INTO base_zipper_option (option_type, value, sort_order, remark, disabled, updated_at) VALUES
('MATERIAL', '尼龙', 1, '', FALSE, CURRENT_TIMESTAMP(6)),
('MATERIAL', '尼龙隐形', 2, '', FALSE, CURRENT_TIMESTAMP(6)),
('MATERIAL', '尼龙防水', 3, '', FALSE, CURRENT_TIMESTAMP(6)),
('MATERIAL', '树脂', 4, '', FALSE, CURRENT_TIMESTAMP(6)),
('MATERIAL', '金属', 5, '', FALSE, CURRENT_TIMESTAMP(6));
