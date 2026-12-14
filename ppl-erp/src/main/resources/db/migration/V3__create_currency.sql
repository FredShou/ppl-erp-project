CREATE TABLE base_currency (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(3) NOT NULL,
    name VARCHAR(120) NOT NULL,
    has_cent BOOLEAN NOT NULL DEFAULT FALSE,
    exchange_rate DECIMAL(18,6) NOT NULL,
    exchange_date DATE NOT NULL,
    disabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_currency_code UNIQUE (code),
    CONSTRAINT chk_currency_exchange_rate CHECK (exchange_rate > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
