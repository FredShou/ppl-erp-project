ALTER TABLE sample_order
    ADD COLUMN instructions_json LONGTEXT NULL COMMENT '工艺/制作指示说明（JSON）' AFTER images_json;
