CREATE TABLE base_measurement_unit (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    unit_type VARCHAR(12) NOT NULL,
    base_unit BOOLEAN NOT NULL,
    ratio DECIMAL(18,6) NOT NULL,
    minor_unit_id BIGINT NULL,
    display_format BOOLEAN NOT NULL DEFAULT FALSE,
    disabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
