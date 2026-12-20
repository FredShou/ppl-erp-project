ALTER TABLE erp_role
    ADD COLUMN system_code VARCHAR(32) NULL COMMENT '系统内置角色编码（如 PATTERN_MAKER、BUYER、TECHNICIAN、MERCHANDISER）',
    ADD CONSTRAINT uk_erp_role_system_code UNIQUE (system_code);

UPDATE erp_role SET system_code = 'PATTERN_MAKER' WHERE name = '版师' AND system_code IS NULL;
UPDATE erp_role SET system_code = 'BUYER' WHERE name = '采购者' AND system_code IS NULL;
UPDATE erp_role SET system_code = 'TECHNICIAN' WHERE name = '工艺员' AND system_code IS NULL;
UPDATE erp_role SET system_code = 'MERCHANDISER' WHERE name = '外销员' AND system_code IS NULL;

INSERT IGNORE INTO erp_role (name, description, system_code) VALUES
    ('版师', '用于制作订单时版师下拉选项的人员分配', 'PATTERN_MAKER'),
    ('采购者', '用于制作订单时采购者下拉选项的人员分配', 'BUYER'),
    ('工艺员', '用于制作订单时工艺员下拉选项的人员分配', 'TECHNICIAN'),
    ('外销员', '用于制作订单时外销员下拉选项的人员分配', 'MERCHANDISER');
