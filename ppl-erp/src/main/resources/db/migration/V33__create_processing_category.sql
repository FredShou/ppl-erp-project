CREATE TABLE base_processing_category (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(16) NOT NULL COMMENT '加工类别代码',
    description VARCHAR(120) NOT NULL COMMENT '加工类别描述',
    system_defined BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为系统预定义',
    special_process BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为特种工艺',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_processing_category_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='加工类别基础信息表';
