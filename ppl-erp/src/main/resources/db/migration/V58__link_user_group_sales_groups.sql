CREATE TABLE erp_group_sales_group (
    group_id BIGINT NOT NULL COMMENT '用户组 ID（关联 erp_user_group.id）',
    sales_group_id BIGINT NOT NULL COMMENT '销售分组 ID（关联 base_sales_group.id）',
    PRIMARY KEY (group_id, sales_group_id),
    INDEX idx_group_sales_group_sales_group_id (sales_group_id),
    CONSTRAINT fk_group_sales_group_group FOREIGN KEY (group_id) REFERENCES erp_user_group(id) ON DELETE CASCADE,
    CONSTRAINT fk_group_sales_group_sales_group FOREIGN KEY (sales_group_id) REFERENCES base_sales_group(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户组与销售分组关联表';

CREATE INDEX idx_sample_order_group_name ON sample_order (group_name);
