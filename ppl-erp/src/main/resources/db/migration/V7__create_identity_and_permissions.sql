CREATE TABLE erp_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
    username VARCHAR(64) COLLATE utf8mb4_0900_as_cs NOT NULL UNIQUE COMMENT '登录用户名（区分大小写）',
    display_name VARCHAR(120) NOT NULL COMMENT '用户姓名/显示名称',
    password_hash VARCHAR(255) COMMENT '密码哈希值',
    company VARCHAR(120) NOT NULL DEFAULT '' COMMENT '所属公司',
    department VARCHAR(120) NOT NULL DEFAULT '' COMMENT '所属部门',
    email VARCHAR(254) NOT NULL DEFAULT '' COMMENT '电子邮箱',
    phone VARCHAR(40) NOT NULL DEFAULT '' COMMENT '联系电话',
    administrator BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为管理员',
    locked BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否锁定',
    web_reports BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否允许使用 Web 报表',
    signature MEDIUMTEXT COMMENT '电子签名（Base64 图片数据）',
    credential_version BIGINT NOT NULL DEFAULT 0 COMMENT '凭证版本号（用于会话失效控制）'
) COMMENT='系统用户表';

CREATE TABLE erp_security_guard (
    id INT NOT NULL PRIMARY KEY COMMENT '固定锁行主键（值恒为 1）'
) COMMENT='安全管理并发控制锁表';
INSERT INTO erp_security_guard VALUES (1);

CREATE TABLE erp_role (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
    name VARCHAR(80) NOT NULL UNIQUE COMMENT '角色名称',
    description VARCHAR(255) NOT NULL DEFAULT '' COMMENT '角色描述'
) COMMENT='系统角色表';

CREATE TABLE erp_role_permission (
    role_id BIGINT NOT NULL COMMENT '角色 ID（关联 erp_role.id）',
    permission VARCHAR(64) NOT NULL COMMENT '权限编码',
    PRIMARY KEY (role_id, permission),
    FOREIGN KEY (role_id) REFERENCES erp_role(id) ON DELETE CASCADE
) COMMENT='角色权限关联表';

CREATE TABLE erp_user_role (
    user_id BIGINT NOT NULL COMMENT '用户 ID（关联 erp_user.id）',
    role_id BIGINT NOT NULL COMMENT '角色 ID（关联 erp_role.id）',
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES erp_role(id)
) COMMENT='用户角色关联表';

CREATE TABLE erp_user_group (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
    name VARCHAR(80) NOT NULL UNIQUE COMMENT '用户组名称',
    description VARCHAR(255) NOT NULL DEFAULT '' COMMENT '用户组描述'
) COMMENT='用户组表';

CREATE TABLE erp_group_document (
    group_id BIGINT NOT NULL COMMENT '用户组 ID（关联 erp_user_group.id）',
    document_type VARCHAR(80) NOT NULL COMMENT '单据类型编码',
    PRIMARY KEY (group_id, document_type),
    FOREIGN KEY (group_id) REFERENCES erp_user_group(id) ON DELETE CASCADE
) COMMENT='用户组单据类型关联表';

CREATE TABLE erp_group_member (
    user_id BIGINT NOT NULL COMMENT '用户 ID（关联 erp_user.id）',
    group_id BIGINT NOT NULL COMMENT '用户组 ID（关联 erp_user_group.id）',
    access_level INT NOT NULL COMMENT '访问权限级别（0~99）',
    default_group BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为用户默认组',
    UNIQUE KEY uk_group_default_user ((IF(default_group, user_id, NULL))),
    PRIMARY KEY (user_id, group_id),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES erp_user_group(id),
    CHECK (access_level BETWEEN 0 AND 99)
) COMMENT='用户组成员关联表';

CREATE TABLE erp_external_identity (
    issuer VARBINARY(512) NOT NULL COMMENT '外部身份签发方（Issuer）',
    subject VARBINARY(255) NOT NULL COMMENT '外部用户唯一标识（Subject）',
    user_id BIGINT NOT NULL COMMENT '本地用户 ID（关联 erp_user.id）',
    PRIMARY KEY (issuer, subject),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE
) COMMENT='外部身份（SSO）绑定表';
