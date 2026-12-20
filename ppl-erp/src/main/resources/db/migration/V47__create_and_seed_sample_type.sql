CREATE TABLE base_sample_type (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(32) NOT NULL COMMENT '办类代码',
    description VARCHAR(120) NOT NULL DEFAULT '' COMMENT '办类描述',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_sample_type_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='办类（样板类型）基础信息表';

INSERT INTO base_sample_type (code, description, disabled, updated_at) VALUES
('01', '头样|款式样', FALSE, CURRENT_TIMESTAMP(6)),
('02', '试身样|修正样', FALSE, CURRENT_TIMESTAMP(6)),
('03', '尺码样|跳码样', FALSE, CURRENT_TIMESTAMP(6)),
('04', '展示样', FALSE, CURRENT_TIMESTAMP(6)),
('05', '销售样', FALSE, CURRENT_TIMESTAMP(6)),
('06', '照片样', FALSE, CURRENT_TIMESTAMP(6)),
('07', '产前样', FALSE, CURRENT_TIMESTAMP(6)),
('11', '测试样', FALSE, CURRENT_TIMESTAMP(6)),
('12', '船样', FALSE, CURRENT_TIMESTAMP(6));
