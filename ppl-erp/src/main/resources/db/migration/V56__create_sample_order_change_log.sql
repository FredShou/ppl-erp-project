CREATE TABLE sample_order_change_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    sample_order_id BIGINT NOT NULL COMMENT '样板单 ID（关联 sample_order.id）',
    sample_order_no VARCHAR(32) NULL COMMENT '操作时的样板单号',
    action VARCHAR(32) NOT NULL COMMENT '操作类型（CREATE/SAVE_DRAFT/PROMOTE/UPDATE/UPDATE_DRAFT）',
    action_label VARCHAR(64) NOT NULL COMMENT '操作名称',
    summary VARCHAR(500) NOT NULL COMMENT '变更摘要',
    changes_json LONGTEXT NOT NULL COMMENT '字段级变更明细（JSON 数组）',
    operator VARCHAR(64) NOT NULL COMMENT '操作人',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '操作时间',
    PRIMARY KEY (id),
    CONSTRAINT fk_sample_order_change_log_order FOREIGN KEY (sample_order_id) REFERENCES sample_order (id) ON DELETE CASCADE,
    INDEX idx_sample_order_change_log_order_time (sample_order_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='样板单修改日志表';
