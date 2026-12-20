CREATE TABLE style_process_sheet (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    order_number VARCHAR(120) NOT NULL COMMENT '订单号',
    style_description VARCHAR(500) NOT NULL COMMENT '款式描述',
    customer VARCHAR(120) NOT NULL COMMENT '客户名称',
    style_number VARCHAR(120) NOT NULL COMMENT '款号',
    analysis_date DATETIME(6) NOT NULL COMMENT '分析日期',
    analyst VARCHAR(120) NOT NULL DEFAULT '' COMMENT '分析人',
    gst_minutes DECIMAL(10,2) NOT NULL COMMENT '款式总 GST 工时（分钟）',
    image_url VARCHAR(500) NOT NULL DEFAULT '' COMMENT '款式图片地址',
    process_no INT NOT NULL COMMENT '工序号',
    video_code VARCHAR(64) NOT NULL DEFAULT '' COMMENT '视频编号',
    process_description VARCHAR(500) NOT NULL COMMENT '工序描述',
    machine_type VARCHAR(120) NOT NULL COMMENT '机器类型',
    fabric_type VARCHAR(64) NOT NULL COMMENT '面料类型',
    process_grade VARCHAR(16) NOT NULL COMMENT '工序等级',
    basic_time DECIMAL(10,2) NOT NULL COMMENT '基本工时',
    gst_time_minutes DECIMAL(10,2) NOT NULL COMMENT 'GST 工序工时（分钟）',
    video_time_minutes DECIMAL(10,2) NOT NULL COMMENT '视频实测工时（分钟）',
    speed_factor DECIMAL(10,2) NOT NULL COMMENT '速度系数',
    final_time DECIMAL(10,2) NOT NULL COMMENT '最终工时',
    disabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否停用',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_style_process_sheet_no UNIQUE (order_number, style_number, process_no),
    CONSTRAINT chk_style_process_sheet_no CHECK (process_no > 0),
    CONSTRAINT chk_style_process_sheet_times CHECK (
        gst_minutes >= 0 AND basic_time >= 0 AND gst_time_minutes >= 0
        AND video_time_minutes >= 0 AND speed_factor >= 0 AND final_time >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='款式工序分析表';
