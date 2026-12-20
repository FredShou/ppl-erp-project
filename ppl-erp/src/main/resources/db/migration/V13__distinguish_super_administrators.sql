ALTER TABLE erp_user
    ADD COLUMN super_administrator BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为超级管理员',
    ADD CONSTRAINT chk_super_administrator CHECK (NOT super_administrator OR administrator);

UPDATE erp_user SET administrator = TRUE, super_administrator = TRUE WHERE username = 'admin';
