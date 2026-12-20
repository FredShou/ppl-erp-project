CREATE TABLE base_zipper_option (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    option_type VARCHAR(32) NOT NULL COMMENT '选项类型：SLIDER=拉头, TEETH_COLOR=拉齿颜色',
    value VARCHAR(100) NOT NULL COMMENT '选项值',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序号',
    remark VARCHAR(255) NOT NULL DEFAULT '' COMMENT '备注',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_zipper_option_type_value UNIQUE (option_type, value),
    CONSTRAINT chk_zipper_option_type CHECK (option_type IN ('SLIDER', 'TEETH_COLOR')),
    INDEX idx_zipper_option_type_sort (option_type, disabled, sort_order, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='拉链属性选项配置表';

-- 拉头默认数据
INSERT INTO base_zipper_option (option_type, value, sort_order, remark, disabled, updated_at) VALUES
('SLIDER', 'DA', 1, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8', 2, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'CN', 3, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'VS', 4, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'YG', 5, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8LH', 6, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DAL', 7, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DFW', 8, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DALH', 9, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DAO', 10, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DU', 11, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'RC', 12, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8PA01', 13, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8PA05', 14, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8PA07', 15, '', FALSE, CURRENT_TIMESTAMP(6)),
('SLIDER', 'DA8PA08', 16, '', FALSE, CURRENT_TIMESTAMP(6));

-- 拉齿颜色默认数据
INSERT INTO base_zipper_option (option_type, value, sort_order, remark, disabled, updated_at) VALUES
('TEETH_COLOR', '青古铜', 1, '', FALSE, CURRENT_TIMESTAMP(6)),
('TEETH_COLOR', '黑古铜', 2, '', FALSE, CURRENT_TIMESTAMP(6)),
('TEETH_COLOR', '红古铜', 3, '', FALSE, CURRENT_TIMESTAMP(6)),
('TEETH_COLOR', '亮银色', 4, '', FALSE, CURRENT_TIMESTAMP(6)),
('TEETH_COLOR', '哑光银', 5, '', FALSE, CURRENT_TIMESTAMP(6)),
('TEETH_COLOR', '古银色', 6, '', FALSE, CURRENT_TIMESTAMP(6));
