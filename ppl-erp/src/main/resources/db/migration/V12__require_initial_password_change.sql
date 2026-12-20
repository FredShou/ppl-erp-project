ALTER TABLE erp_user ADD COLUMN password_change_required BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否需要首次登录修改密码';
