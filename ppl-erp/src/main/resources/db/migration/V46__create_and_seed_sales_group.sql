CREATE TABLE base_sales_group (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(32) NOT NULL COMMENT '业务组代码',
    description VARCHAR(120) NOT NULL DEFAULT '' COMMENT '业务组描述',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_sales_group_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务组基础信息表';

INSERT INTO base_sales_group (code, description, disabled, updated_at) VALUES
('01', '欧美科', TRUE, '2026-04-09 23:16:56'),
('02', '日本科', TRUE, '2026-04-09 23:16:56'),
('03', '内销科', TRUE, '2026-04-09 23:16:56'),
('T1', '日本科', FALSE, '2026-04-09 23:16:56'),
('T2', '欧美1科', FALSE, '2026-04-09 23:16:56'),
('T3', '欧美2科', FALSE, '2026-04-09 23:16:56'),
('T4', '欧美3科', FALSE, '2026-04-09 23:16:56'),
('T5', '内销科', FALSE, '2026-04-09 23:16:56');
