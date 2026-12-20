CREATE TABLE base_payment_method (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    description VARCHAR(120) NOT NULL COMMENT '付款方式描述',
    letter_of_credit BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为信用证（L/C）',
    payment_days INT NOT NULL DEFAULT 0 COMMENT '付款天数（账期）',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_method_description UNIQUE (description),
    CONSTRAINT chk_payment_method_days CHECK (payment_days >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='付款方式基础信息表';
