RENAME TABLE base_customer TO base_business_partner;

CREATE TABLE base_business_partner_role (
    partner_id BIGINT NOT NULL,
    kind VARCHAR(24) NOT NULL,
    disabled BOOLEAN NOT NULL DEFAULT FALSE,
    payment_term VARCHAR(120) NOT NULL DEFAULT '',
    price_term VARCHAR(120) NOT NULL DEFAULT '',
    account_number VARCHAR(80) NOT NULL DEFAULT '',
    bank_name VARCHAR(120) NOT NULL DEFAULT '',
    international_code VARCHAR(40) NOT NULL DEFAULT '',
    tax_number VARCHAR(80) NOT NULL DEFAULT '',
    has_image BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by VARCHAR(120) NOT NULL DEFAULT '',
    PRIMARY KEY (partner_id, kind),
    INDEX ix_partner_role_kind_status (kind, disabled, partner_id),
    CONSTRAINT fk_partner_role_partner FOREIGN KEY (partner_id) REFERENCES base_business_partner (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO base_business_partner_role
    (partner_id, kind, disabled, payment_term, price_term, updated_at, updated_by)
SELECT id, 'CUSTOMER', disabled, payment_term, price_term, updated_at, updated_by
FROM base_business_partner;

ALTER TABLE base_business_partner
    RENAME INDEX uk_customer_code TO uk_business_partner_code,
    DROP COLUMN disabled,
    DROP COLUMN payment_term,
    DROP COLUMN price_term;
