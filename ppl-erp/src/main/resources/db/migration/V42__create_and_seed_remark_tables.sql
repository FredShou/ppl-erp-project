CREATE TABLE base_remark_type (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    category VARCHAR(32) NOT NULL COMMENT '备注大类',
    code VARCHAR(32) NOT NULL COMMENT '备注类型代码',
    description VARCHAR(120) NOT NULL COMMENT '备注类型描述',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_remark_type_category_code UNIQUE (category, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='备注类型基础信息表';

CREATE TABLE base_remark_code (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    remark_type_id BIGINT NOT NULL COMMENT '备注类型 ID（关联 base_remark_type.id）',
    code VARCHAR(32) NOT NULL COMMENT '备注代码',
    content VARCHAR(2000) NOT NULL COMMENT '备注内容',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_remark_code_type_code UNIQUE (remark_type_id, code),
    CONSTRAINT fk_remark_code_type FOREIGN KEY (remark_type_id) REFERENCES base_remark_type (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='备注代码内容表';

INSERT INTO base_remark_type (category, code, description, disabled) VALUES
('PRDT INST', '01', '客人要求', FALSE),
('PRDT INST', '02', '水洗要求', FALSE),
('PRDT INST', '03', '染色要求', FALSE),
('PRDT INST', '04', '绣花要求', FALSE),
('PRDT INST', '05', '绗棉要求', FALSE),
('PRDT INST', '06', '印花要求', FALSE),
('PRDT INST', '07', '裁剪指示', FALSE),
('PRDT INST', '08', '后道指示', FALSE),
('PRDT INST', '09', '用线指示', FALSE),
('PRDT INST', '10', '整烫指示', FALSE),
('PRDT INST', '11', '缝制工艺指示', FALSE),
('PRDT INST', '12', '包装要求', FALSE),
('PRDT INST', '13', '装箱要求', FALSE),
('PRDT INST', '14', '绗缝要求', FALSE),
('PRDT INST', '15', 'GST说明', FALSE),
('PRDT INST', '16', '预生产业务确认单', FALSE),
('PRDT INST', '17', '面料检品综合结论', FALSE),
('SYSTEM', 'FMRMK', '船期备注', FALSE),
('SYSTEM', 'IVRMK', '发票备注', FALSE),
('SYSTEM', 'JORMK', '工作单备注', FALSE),
('SYSTEM', 'PKRMK', '包装单备注', FALSE),
('SYSTEM', 'PORMK', 'Purchase Remark', FALSE),
('SYSTEM', 'SAPCK', '包装单说明', FALSE),
('SYSTEM', 'SARMK', '销售备注', FALSE),
('SYSTEM', 'SASHM', '箱唛', FALSE),
('SYSTEM', 'SMDSP', '分派备注', FALSE),
('SYSTEM', 'SMRMK', '样板单备注', FALSE),
('SYSTEM', 'WKRMK', '加工单备注', FALSE);
