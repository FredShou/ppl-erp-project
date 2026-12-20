ALTER TABLE sample_order
    ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号（用于并发编辑三方合并）' AFTER status_remark;
