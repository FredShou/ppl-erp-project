CREATE TABLE base_material_usage (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    name VARCHAR(64) NOT NULL COMMENT '物料用途名称',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_material_usage_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物料用途基础信息表';

INSERT INTO base_material_usage (name, disabled, updated_at) VALUES
('前中拉链-开口', FALSE, '2026-12-07 09:00:00'),
('包装', FALSE, '2026-04-09 23:16:56'),
('填充', FALSE, '2026-04-09 23:16:56'),
('缝制', FALSE, '2026-04-09 23:16:56'),
('装饰', FALSE, '2026-04-09 23:16:56'),
('里布', FALSE, '2026-04-09 23:16:56'),
('面料', FALSE, '2026-04-09 23:16:56');
