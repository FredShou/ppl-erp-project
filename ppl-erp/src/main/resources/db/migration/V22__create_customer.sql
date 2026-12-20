CREATE TABLE base_customer (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    code VARCHAR(32) NOT NULL COMMENT '单位代码',
    name VARCHAR(120) NOT NULL COMMENT '单位名称',
    alternate_name VARCHAR(120) NOT NULL DEFAULT '' COMMENT '备用名称/简称',
    country_code VARCHAR(16) NOT NULL DEFAULT '' COMMENT '国家/地区代码',
    city VARCHAR(80) NOT NULL DEFAULT '' COMMENT '所在城市',
    currency_code VARCHAR(16) NOT NULL DEFAULT '' COMMENT '默认结算币种代码',
    parent_company VARCHAR(120) NOT NULL DEFAULT '' COMMENT '母公司名称',
    payment_term VARCHAR(120) NOT NULL DEFAULT '' COMMENT '付款条款',
    price_term VARCHAR(120) NOT NULL DEFAULT '' COMMENT '价格条款',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    updated_by VARCHAR(120) NOT NULL DEFAULT '' COMMENT '更新人',
    PRIMARY KEY (id),
    CONSTRAINT uk_customer_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户基础信息表（V24 统一重命名为业务往来单位表）';
