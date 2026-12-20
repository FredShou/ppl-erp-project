ALTER TABLE sample_order
    MODIFY COLUMN sample_order_no VARCHAR(32) NULL COMMENT '样板单号（暂存单为空）',
    MODIFY COLUMN season VARCHAR(32) NULL COMMENT '季节';
