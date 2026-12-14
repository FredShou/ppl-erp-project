CREATE TABLE erp_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) COLLATE utf8mb4_0900_as_cs NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255),
    company VARCHAR(120) NOT NULL DEFAULT '',
    department VARCHAR(120) NOT NULL DEFAULT '',
    email VARCHAR(254) NOT NULL DEFAULT '',
    phone VARCHAR(40) NOT NULL DEFAULT '',
    administrator BOOLEAN NOT NULL DEFAULT FALSE,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    web_reports BOOLEAN NOT NULL DEFAULT FALSE,
    signature MEDIUMTEXT,
    credential_version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE erp_security_guard (
    id INT NOT NULL PRIMARY KEY
);
INSERT INTO erp_security_guard VALUES (1);

CREATE TABLE erp_role (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL DEFAULT ''
);

CREATE TABLE erp_role_permission (
    role_id BIGINT NOT NULL,
    permission VARCHAR(64) NOT NULL,
    PRIMARY KEY (role_id, permission),
    FOREIGN KEY (role_id) REFERENCES erp_role(id) ON DELETE CASCADE
);

CREATE TABLE erp_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES erp_role(id)
);

CREATE TABLE erp_user_group (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL DEFAULT ''
);

CREATE TABLE erp_group_document (
    group_id BIGINT NOT NULL,
    document_type VARCHAR(80) NOT NULL,
    PRIMARY KEY (group_id, document_type),
    FOREIGN KEY (group_id) REFERENCES erp_user_group(id) ON DELETE CASCADE
);

CREATE TABLE erp_group_member (
    user_id BIGINT NOT NULL,
    group_id BIGINT NOT NULL,
    access_level INT NOT NULL,
    default_group BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE KEY uk_group_default_user ((IF(default_group, user_id, NULL))),
    PRIMARY KEY (user_id, group_id),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES erp_user_group(id),
    CHECK (access_level BETWEEN 0 AND 99)
);

CREATE TABLE erp_external_identity (
    issuer VARBINARY(512) NOT NULL,
    subject VARBINARY(255) NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (issuer, subject),
    FOREIGN KEY (user_id) REFERENCES erp_user(id) ON DELETE CASCADE
);
