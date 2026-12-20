RENAME TABLE base_customer TO base_business_partner;

CREATE TABLE base_business_partner_role (
    partner_id BIGINT NOT NULL COMMENT '业务往来单位 ID（关联 base_business_partner.id）',
    kind VARCHAR(24) NOT NULL COMMENT '角色类型：CUSTOMER=客户, SUPPLIER=供应商, AGENT=代理商, MANUFACTURER=厂商, EXPORTER_IMPORTER=出口商/入口商, BANK=银行',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '该角色是否停用',
    payment_term VARCHAR(120) NOT NULL DEFAULT '' COMMENT '付款条款',
    price_term VARCHAR(120) NOT NULL DEFAULT '' COMMENT '价格条款',
    account_number VARCHAR(80) NOT NULL DEFAULT '' COMMENT '银行账号',
    bank_name VARCHAR(120) NOT NULL DEFAULT '' COMMENT '开户银行名称',
    international_code VARCHAR(40) NOT NULL DEFAULT '' COMMENT '国际代码（SWIFT/BIC 等，仅银行角色）',
    tax_number VARCHAR(80) NOT NULL DEFAULT '' COMMENT '税号',
    has_image BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否有附件图片',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    updated_by VARCHAR(120) NOT NULL DEFAULT '' COMMENT '更新人',
    PRIMARY KEY (partner_id, kind),
    INDEX ix_partner_role_kind_status (kind, disabled, partner_id),
    CONSTRAINT fk_partner_role_partner FOREIGN KEY (partner_id) REFERENCES base_business_partner (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务往来单位角色属性表';

INSERT INTO base_business_partner_role
    (partner_id, kind, disabled, payment_term, price_term, updated_at, updated_by)
SELECT id, 'CUSTOMER', disabled, payment_term, price_term, updated_at, updated_by
FROM base_business_partner;

ALTER TABLE base_business_partner
    COMMENT = '业务往来单位基础信息表',
    RENAME INDEX uk_customer_code TO uk_business_partner_code,
    DROP COLUMN disabled,
    DROP COLUMN payment_term,
    DROP COLUMN price_term;
