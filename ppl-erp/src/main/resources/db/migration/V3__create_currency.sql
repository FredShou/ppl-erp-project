CREATE TABLE base_currency (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(3) NOT NULL COMMENT '币种代码（ISO 4217 三位字母）',
    name VARCHAR(120) NOT NULL COMMENT '币种名称',
    has_cent BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否有辅币（分）',
    exchange_rate DECIMAL(18,6) NOT NULL COMMENT '汇率',
    exchange_date DATE NOT NULL COMMENT '汇率日期',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_currency_code UNIQUE (code),
    CONSTRAINT chk_currency_exchange_rate CHECK (exchange_rate > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='币种与汇率基础信息表';
