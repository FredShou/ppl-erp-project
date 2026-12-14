CREATE TABLE base_payment_method (
    id BIGINT NOT NULL AUTO_INCREMENT,
    description VARCHAR(120) NOT NULL,
    letter_of_credit BOOLEAN NOT NULL DEFAULT FALSE,
    payment_days INT NOT NULL DEFAULT 0,
    disabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_method_description UNIQUE (description),
    CONSTRAINT chk_payment_method_days CHECK (payment_days >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
