CREATE TABLE style_process_sheet (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_number VARCHAR(120) NOT NULL,
    style_description VARCHAR(500) NOT NULL,
    customer VARCHAR(120) NOT NULL,
    style_number VARCHAR(120) NOT NULL,
    analysis_date DATETIME(6) NOT NULL,
    analyst VARCHAR(120) NOT NULL DEFAULT '',
    gst_minutes DECIMAL(10,2) NOT NULL,
    image_url VARCHAR(500) NOT NULL DEFAULT '',
    process_no INT NOT NULL,
    video_code VARCHAR(64) NOT NULL DEFAULT '',
    process_description VARCHAR(500) NOT NULL,
    machine_type VARCHAR(120) NOT NULL,
    fabric_type VARCHAR(64) NOT NULL,
    process_grade VARCHAR(16) NOT NULL,
    basic_time DECIMAL(10,2) NOT NULL,
    gst_time_minutes DECIMAL(10,2) NOT NULL,
    video_time_minutes DECIMAL(10,2) NOT NULL,
    speed_factor DECIMAL(10,2) NOT NULL,
    final_time DECIMAL(10,2) NOT NULL,
    disabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_style_process_sheet_no UNIQUE (order_number, style_number, process_no),
    CONSTRAINT chk_style_process_sheet_no CHECK (process_no > 0),
    CONSTRAINT chk_style_process_sheet_times CHECK (
        gst_minutes >= 0 AND basic_time >= 0 AND gst_time_minutes >= 0
        AND video_time_minutes >= 0 AND speed_factor >= 0 AND final_time >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
