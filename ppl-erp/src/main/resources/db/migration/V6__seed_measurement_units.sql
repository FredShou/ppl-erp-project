INSERT INTO base_measurement_unit (code, name, unit_type, base_unit, ratio, disabled) VALUES
    ('CC', '立方厘米', 'VOLUME', TRUE, 1, TRUE),
    ('CM2', '平方厘米', 'AREA', TRUE, 1, TRUE),
    ('G', '克', 'WEIGHT', TRUE, 1, FALSE),
    ('MM', '毫米', 'LENGTH', TRUE, 1, FALSE),
    ('PCS', '个', 'QTY', TRUE, 1, FALSE);

INSERT INTO base_measurement_unit (code, name, unit_type, base_unit, ratio, minor_unit_id, disabled)
SELECT seed.code, seed.name, minor.unit_type, FALSE, seed.ratio, minor.id, seed.disabled
FROM (
    SELECT 'CM' AS code, '厘米' AS name, 10 AS ratio, 'MM' AS minor_code, FALSE AS disabled
    UNION ALL SELECT 'CON', 'Cone', 1, 'PCS', FALSE
    UNION ALL SELECT 'CTN', '箱', 1, 'PCS', FALSE
    UNION ALL SELECT 'DOZ', '打', 12, 'PCS', FALSE
    UNION ALL SELECT 'FT', '英尺', 304.8, 'MM', FALSE
    UNION ALL SELECT 'FT2', '平方英尺', 929, 'CM2', FALSE
    UNION ALL SELECT 'GJ', '公斤', 1000, 'G', TRUE
    UNION ALL SELECT 'GRS', '箩', 144, 'PCS', TRUE
    UNION ALL SELECT 'HUN', '百个', 100, 'PCS', FALSE
    UNION ALL SELECT 'IN', '英寸', 25.4, 'MM', TRUE
    UNION ALL SELECT 'J', '斤', 500, 'G', FALSE
    UNION ALL SELECT 'KGS', '千克', 1000, 'G', FALSE
    UNION ALL SELECT 'LBS', '磅', 453.6, 'G', FALSE
    UNION ALL SELECT 'M', '米', 1000, 'MM', FALSE
    UNION ALL SELECT 'M2', '平方米', 10000, 'CM2', FALSE
    UNION ALL SELECT 'M3', '立方米', 1000000, 'CC', TRUE
    UNION ALL SELECT 'PRS', 'Pairs', 2, 'PCS', FALSE
    UNION ALL SELECT 'SET', '套', 1, 'PCS', FALSE
    UNION ALL SELECT 'TH', '千个', 1000, 'PCS', FALSE
    UNION ALL SELECT 'YD', '码', 914.4, 'MM', FALSE
) AS seed
JOIN base_measurement_unit AS minor ON minor.code = seed.minor_code;

INSERT INTO base_measurement_unit (code, name, unit_type, base_unit, ratio, minor_unit_id)
SELECT 'ROL', '卷', unit_type, FALSE, 30, id
FROM base_measurement_unit
WHERE code = 'M';
