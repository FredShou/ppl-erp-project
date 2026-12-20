CREATE TABLE base_garment_type (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(16) NOT NULL COMMENT '成衣类型代码',
    description VARCHAR(120) NOT NULL COMMENT '成衣类型描述',
    default_smv DECIMAL(16, 6) NOT NULL DEFAULT 0 COMMENT '默认标准工时（SMV，分钟）',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_garment_type_code UNIQUE (code),
    CONSTRAINT chk_garment_type_default_smv CHECK (default_smv >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成衣类型基础信息表';
