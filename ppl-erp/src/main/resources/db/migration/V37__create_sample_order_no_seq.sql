CREATE TABLE sample_order_no_seq (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键自增序号',
    order_no VARCHAR(32) NULL COMMENT '生成的样板单号',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_sample_order_no_seq_order_no UNIQUE (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='样板单号序列生成表';
