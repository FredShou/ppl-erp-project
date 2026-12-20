CREATE TABLE base_measurement_unit (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(16) NOT NULL COMMENT '计量单位代码',
    name VARCHAR(120) NOT NULL COMMENT '计量单位名称',
    unit_type VARCHAR(12) NOT NULL COMMENT '单位类型：QTY=数量, LENGTH=长度, AREA=面积, VOLUME=体积, WEIGHT=重量',
    base_unit BOOLEAN NOT NULL COMMENT '是否为基本单位',
    ratio DECIMAL(18,6) NOT NULL COMMENT '换算比率（相对下级单位）',
    minor_unit_id BIGINT NULL COMMENT '换算下级单位 ID（关联 base_measurement_unit.id）',
    display_format BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否启用显示格式',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_measurement_unit_code UNIQUE (code),
    UNIQUE KEY uk_measurement_unit_id_type (id, unit_type),
    CONSTRAINT fk_measurement_unit_minor_unit FOREIGN KEY (minor_unit_id, unit_type)
        REFERENCES base_measurement_unit (id, unit_type),
    CONSTRAINT chk_measurement_unit_type CHECK (unit_type IN ('QTY', 'LENGTH', 'AREA', 'VOLUME', 'WEIGHT')),
    CONSTRAINT chk_measurement_unit_ratio CHECK (
        (base_unit = TRUE AND ratio = 1 AND minor_unit_id IS NULL)
        OR (base_unit = FALSE AND ratio > 0 AND minor_unit_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计量单位基础信息表';
