CREATE TABLE base_shipping_method (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    description VARCHAR(120) NOT NULL COMMENT '运输方式描述（如海运、空运、快递等）',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_shipping_method_description UNIQUE (description)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='运输方式基础信息表';
