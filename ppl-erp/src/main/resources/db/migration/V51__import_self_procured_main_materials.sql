-- 导入《辅料+主料_2025-6月_已拆分属性.xlsx》中「自主-主料」共 253 条主料至 base_material
-- 全部归入梭织 (WO)，物料编号按系统现有规则顺排 (WO-0001 ~ WO-0253)
-- 计量单位与供应商按系统已有基础数据匹配，未匹配项留空

INSERT INTO base_material (
    material_type_id,
    code,
    description,
    edge_to_edge_width,
    cuttable_width,
    composition,
    gram_weight,
    specification,
    bom_unit_id,
    purchase_unit_id,
    inventory_unit_id,
    planning_level,
    delivery_days,
    one_time_receipt,
    under_receipt_percent,
    over_receipt_percent,
    detail_description,
    image_object_key,
    attributes_json,
    customers_json,
    suppliers_json,
    disabled,
    updated_by
)
SELECT
    mt.id,
    seed.code,
    seed.description,
    seed.edge_to_edge_width,
    seed.cuttable_width,
    seed.composition,
    seed.gram_weight,
    '',
    u.id,
    u.id,
    u.id,
    'WORK_ORDER',
    NULL,
    FALSE,
    NULL,
    NULL,
    '',
    '',
    '{}',
    '[]',
    COALESCE(
        (
            SELECT CAST(JSON_ARRAY(JSON_OBJECT(
                'partnerId', p.id,
                'partnerCode', p.code,
                'partnerName', p.name,
                'supplierMaterialCode', '',
                'unitPrice', NULL,
                'currencyCode', '',
                'deliveryDays', NULL,
                'primarySupplier', CAST('true' AS JSON),
                'remark', ''
            )) AS CHAR)
            FROM base_business_partner p
            JOIN base_business_partner_role r ON r.partner_id = p.id AND r.kind = 'SUPPLIER'
            WHERE seed.supplier_name <> '' AND p.name = seed.supplier_name
            ORDER BY r.disabled ASC, p.id ASC
            LIMIT 1
        ),
        '[]'
    ),
    FALSE,
    seed.updated_by
FROM (
    SELECT 'WO-0001' AS code, '锦棉布PPL-XH-NC1010' AS description, '' AS edge_to_edge_width, '' AS cuttable_width, '' AS composition, '' AS gram_weight, 'M' AS unit_code, '无锡翔辉' AS supplier_name, 'WEIFF - 魏芳芳' AS updated_by
    UNION ALL SELECT 'WO-0002', '45*45/110*76 TC府绸染色', '', '', '', '', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0003', '45*45/133*72 TC府绸染色', '', '', '', '', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0004', '45*45/96*72 TC府绸染色', '', '', '', '', 'M', '绍兴琪帷', 'EMMA - 张云丽'
    UNION ALL SELECT 'WO-0005', '45*45/132*76 TC鱼骨纹袋布(进口纱）', '', '145CM', '65T  35C', '111~115g', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0006', '16*12/108*56CVC斜纹纱卡(进口纱）', '', '', '60棉，40涤', '285g/2', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0007', '21*21/108*58CVC斜纹纱卡（进口纱）', '', '', '60棉，40涤', '185g/2', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0008', 'TC 斜纹布', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0009', '16*16/86*74CVC斜纹纱卡色织格(进口纱）', '', '', '60% 棉 40%涤纶', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0010', 'PPL-XH-CN1501 棉尼龙混纺', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0011', '12/2*12/2/47*30*56/57;320克棉锦帆布', '', '', '88%C12%N', '320GSM', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0012', '12/3*12/3 42*26  56/57  430GSM棉锦帆布', '', '', '88%C;12%N', '430GSM', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0013', 'XH-CN1105棉锦帆布', '', '', '70CO30NY', '160', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0014', '60棉 40涤斜纹145CM, 260GSM', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0015', '8020涤棉加厚纱卡-21056 147cm', '', '', '80T20C', '235', 'M', '上海远舟', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0016', 'GA001243L-WH007', '', '', '', '', 'M', '江苏衣依', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0017', 'S15111光盾遮热平纹 40S/1  45D/34F 中空Sorona', '', '', '棉 75.4%,聚酯纤维 24.6%', '180', 'M', '实益长丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0018', '12S/2*N900D/144F锦棉斜纹', '', '', '58%尼龙42%棉', '146', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0019', '6535TC涤棉加厚纱卡21022', '', '', '6535TC', '240G', 'M', '上海远舟', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0020', '16*16/86*74CVC斜纹纱卡色织格套染', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0021', 'YZS9007 人棉涤弹面料', '', '', '66%T 28%R 6%SP', '305 GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0022', 'YZS6019 人棉涤弹面料', '', '', '74%T 22%R 4%SP', '280 GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0023', 'YZS6012 人棉涤弹面料', '', '', '77%T 20%R 3%SP', '255 GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0024', '027S0011000 Lux-warm 吸湿发热针织里布', '', '', '60PC35RY5PU', '', 'M', '时代梦商贸（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0025', 'ZS-33076 丝棉绸', '', '', '85CO15SE', '133 GSM', 'M', '上海织晟', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0026', '4850μmWO+32/2COx21/2CO 双轴棉羊毛双面起毛圈立绒毛呢', '', '', '85CO 15CO', '480 GSM', 'M', '常州鸿勋', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0027', 'CVC20×CVC16/108×55 CVC小方格', '', '', '60CO400PL', '225 GSM', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0028', 'Olmetex品牌 T190010/007449', '', '', '57CO43PA', '245 GSM', 'M', '北京路兹博涛', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0029', 'STYLEM 73/27 CVC面料', '', '', '', '', 'M', '时代梦商贸（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0030', 'PPL-XH-PC6411W 翔辉涂蜡帆布', '', '', '65PL35CO', '284 GSM', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0031', '75D *(16S+40D)+32S/2,  167*76 涤棉提花布', '', '', '64%CO35PL1SP', '167 gsm', 'M', '南通臻锦纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0032', 'James-GAW2617 30*30棉羊毛色织格', '', '', '80CO20WO', '140', 'M', '江苏占姆士纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0033', 'T150D*10  130*82  棉涤提花无弹', '', '', '70棉30涤', '285GSM', 'M', '南通臻锦纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0034', 'T150D*10/70D  130*80  棉涤提花有弹', '', '', '69棉30涤1氨纶', '285GSM', 'M', '南通臻锦纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0035', '16*12+4.5N/108*56 CVC珠片', '', '', '55CO45PL（预估）', '285GSM', 'M', '三缬纺织(上海)有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0036', 'YZ8039 毛巾布', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0037', '21*16 45*45 CVC拉绒布印花', '', '', '60CO40PL', '预估 110 GSM', 'M', '三缬纺织(上海)有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0038', '棉锦面料-同原样', '', '', '60CO40PA', '170 GSM', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0039', '棉锦面料 Cotton Nylon 面料', '', '', '', '', 'M', '吴江市维泰丝绸有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0040', '多材质大提花面料', '146cm', '142cm', '67CO33PA', '', 'M', '三缬纺织(上海)有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0041', '60+40/2*N70D+N200D 144*108 棉锦方格布', '150/152cm', '145/148cm', '60CO40PA', '98GSM', 'M', '浙江美欣达纺织印染科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0042', '16*12/108*58全棉纱卡染色', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0043', '7+7/7+7/68*38 全棉帆布染色', '', '', '100%棉', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0044', '格子全棉府绸TZ026-284-4', '', '', '', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0045', '16*10/108*56 全棉纱卡', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0046', '40*40/133*100 全棉府绸染色', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0047', '40*40/133*72 全棉府绸染色', '', '', '', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0048', '50*50/156*80 全棉府绸染色', '', '', '', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0049', '全棉法兰绒-同J80FW17', '', '', '', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0050', '7+7*7+7/72*38半漂布', '', '57/58', '100%棉', '350GSM', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0051', '全棉灯芯绒14条', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0052', '7+7*6/80*30 全棉磨毛帆布390/M2', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0053', '32S世博喜绒 （YXF-1798）', '', '185cm', '55棉45涤（以实际测试为准）', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0054', '100%棉斜纹40*40/133*72 口袋布', '', '145CM', '100%棉', '', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0055', '全棉帆布-同客供品质', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0056', '100%棉骑兵斜32/2*21/142*94 290GSM', '', '142CM', '100%棉', '290G', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0057', '21/2*10/70*42 全棉帆布+磨毛染色、进口纱', '', '144cm', '100%棉', '', 'M', '常州月夜', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0058', '10/3*10/3/40*23 全棉厚帆布染色（进口纱）', '', '145cm', '100%', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0059', '16*12/108*56全棉纱卡斜纹袋布(进口纱）', '', '145cm', '100%棉', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0060', '21*10/48*42平纹双面法兰绒口袋布 （进口纱）', '', '140cm', '100%棉', '', 'M', '苏州新寅佳纺织品有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0061', '40*40/133*72全棉府绸（进口纱）', '', '145cm', '100%棉', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0062', 'YD210P-10X10/79X44全棉纱卡(有机棉进口纱)', '', '144cm', '100棉', '280g', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0063', '40*40/133*72全棉斜纹袋布PPL-210243CT （进口纱）', '148CM', '144cm', '100%棉', '', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0064', '全棉PPL-JN-BX-6500', '', '145 CM', '100% COTTON', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0065', '全棉格子PPL-TZ026-239', '', '145CM', '100% cotton', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0066', 'AJ有机棉进口纱口袋布 21*21', '', '145cm', '100CO', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0067', 'AJ有机棉进口纱口袋布40*40', '', '145cm', '100CO', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0068', '全棉磨毛纱卡C19102现货', '', '57/58''''', '100%棉', '', 'M', '绍兴棉槿', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0069', '16*12/108*56全棉纱卡（磨毛）PPL-TZ2402001', '148cm', '145cm', '100%棉', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0070', '10s/3*10s/3帆布', '', '58"', '棉100%', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0071', 'STUSSY全棉斜纹口袋布', '', '58"', '棉100%', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0072', '012S0013780 60/2 防泼水冷感全棉斜纹-防花粉', '', '140 CM', '棉100%', '', 'M', '时代梦商贸（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0073', 'PKDN-90926-黑色斜纹现货', '', '148 cm', '100CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0074', 'PKDN-T002 全棉小方格现货', '', '150 cm', '100CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0075', 'PKDN-91939 人字斜洗水现货', '', '152 cm', '100CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0076', 'PKDN-8安加密帆布(全工艺染色) 现货', '', '150 cm', '100CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0077', '16*16 72*54 全棉帆布', '148CM', '145cm', '100CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0078', '全棉里布', '', '', '', '', 'M', '江苏林亚纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0079', '21X16/128X60磨毛纱卡, 进口纱', '', '', '', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0080', '10/3*10/3/40*23全棉帆布印花(进口纱)', '', '', '', '', 'M', '苏州市帛品数码印花纺织品有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0081', '全棉帆布10s/2X10s/2 45x25 Woven Canvas', '', '145 cm', '100 CO', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0082', '11条灯芯绒Oe12*C16/64*128进口纱', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0083', '10/3*10/3/40*23 全棉帆布半漂布(进口棉纱）', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0084', 'PPL-XH-CC3030 16*12/108*56 100%棉磨毛', '', '', '100%棉', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0085', '16*16/105*55 四方格 PPL-PK24085', '', '', '100%棉', '230 GSM', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0086', '全棉四方格 （进口棉纱）', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0087', '10/2*10/2/45*25 全棉帆布 （进口棉纱）', '', '145 cm', '100% 棉', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0088', '16x10/2 58*46  全棉双面磨毛', '', '142CM', '100%C', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0089', '格雷特 21*21 90*70，克重：165g，门幅：144cm', '', '144CM', 'C100%', '', 'M', '南通格雷特', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0090', '16*12/108*56 全棉斜纹磨毛纱卡 art. PKDN-', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0091', '棉纱卡不磨毛 PPL-XH-CC3021', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0092', 'PPL-JN-20YS00322 灯芯绒', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0093', '全棉磨毛法兰绒', '', '', '', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0094', '21/2*7/58*98全棉横贡（抓剪毛空气洗）512g-PZ2508008', '', '142 cm', '100CO', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0095', '全棉斜纹art. PKDN-16*12/108*56 半漂布', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0096', '全棉斜纹磨毛面料', '', '', '', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0097', '21*12/110*72 全棉骑兵斜磨毛面料 261GSM', '', '145 cm', '100 CO', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0098', '纯棉斜纹染色', '', '', '100% cotton', '', 'M', '绍兴琪帷', 'EMMA - 张云丽'
    UNION ALL SELECT 'WO-0099', '10/2*10/2/45*25 全棉帆布半漂面料', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0100', '40*21 153*78 2/1全棉斜纹纱卡半漂布', '', '145cm', '100 CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0101', '40*21 153*78 2/1全棉斜纹纱卡数码印花', '', '145cm', '100 CO', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0102', '全棉斜纹 DK-CWC3218', '', '145cm', '100 CO', '', 'M', '杭州勤宇纺织品有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0103', '全棉天鹅绒', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0104', '16*16 75*56 全棉双面拉毛面料', '140cm', '138cm', '100 棉', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0105', '70*70全棉府绸 WS0008-17', '148cm', '145cm', '100 棉', '', 'M', '江苏占姆士纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0106', '全棉泡泡色织条 EA-20367', '', '140/142cm', '100 棉', '', 'M', '常州港勤纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0107', '45*45 133*72 CVC府绸-PC8111', '148cm', '145cm', '60棉40涤', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0108', '21*16 45*45 全棉拉绒布印花', '', '140 CM', '100 CO', '', 'M', '三缬纺织(上海)有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0109', '21*21 68*50 四海帆布SH1087', '', '', '100 CO', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0110', '228T尼龙塔斯隆PU涂层', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0111', 'CEWF59627 75D/144Fx75D/144F 119X93', '', '', '100PL', '149 GSM', 'YD', '苏州锐弘', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0112', 'TPU面料DH5836 TPU', '', '', '87%POLY 13%POLYUREATHANE', '160GSM', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0113', '50*50/156*80 全棉府绸印花', '', '', '', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0114', '40*40/133*100全棉府绸印花', '', '', '', '', 'M', '湖州领域', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0115', '全棉法兰绒32/2*32/2/80*66', '', '', '', '', 'M', '无锡翔辉', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0116', 'GF1-1全棉斜纹迷彩印花', '', '145CM', 'C100%', '', 'M', '上海木风实业有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0117', '10/3*10/3/40*23 全棉厚帆布印花，(进口纱)', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0118', 'YZ13992全棉迷彩帆布', '', '150cm', '棉100%', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0119', '21/2*10/70*42 全棉帆布+磨毛印花，进口纱', '', '', '', '', 'M', '上海鑫强', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0120', '16*16全棉小方格印花', '', '', '', '', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0121', '8W 全棉灯心绒染色', '', '', '', '', 'M', '常州瑾诺纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0122', '32/2*32/2/68*50 全棉色织绒布', '', '', '100CO', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0123', '全棉色织格，同客供原样', '', '', '', '', 'M', '江苏占姆士纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0124', '全棉麻灰汗布 180G', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0125', '全棉色织格21x21/88x66（进口纱）', '', '', '100%棉', '166克', 'M', '苏州盛卓', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0126', '16/2*16/2  46*34全棉色织法兰绒（进口纱）', '', '', '100%棉', '240G', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0127', '10/3*10/3/34*22 全棉苏格兰色织格，405G,58''''', '', '', '', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0128', '11*11 60*42 棉麻色织格', '', '', '棉30麻70', '210gsm', 'M', '南通格雷特', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0129', '21/2x21/2 68x48 TC色织格', '', '', '65%T35%C', '265gsm', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0130', '16/2*16/2 46*34 全棉色织法兰绒钩花（进口纱', '', '', '100CO', '240 gsm', 'M', '绍兴派克丹尼', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0131', 'MSC75682全棉斜纹色织格子', '', '', '100%全棉', '', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0132', 'James 21+20色纺*21+20色纺 双面拉绒', '', '', '100 CO', '165 GSM', 'M', '江苏占姆士纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0133', 'James 21+21/21*21+21/21 双面拉绒', '', '', '100 CO', '168 GSM', 'M', '江苏占姆士纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0134', '32x32 166x136平纹双经双纬色织面料', '', '', '100 CO', '225 GSM', 'M', '南通天竺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0135', 'CONE DENIM 3645J蓝牛6.5''s x6.5''s, 65x45', '', '', '', '', 'YD', '嘉兴康龙', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0136', 'CONE DENIM 4008J 黑牛', '', '', '', '', 'YD', '嘉兴康龙', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0137', '金丝牛仔布', '', '', '', '', 'M', '泷定大阪', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0138', 'ITO-SW1499 全棉轻薄牛仔', '', '', '', '', 'M', '时代梦商贸（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0139', '14*12 85*57全棉牛仔布 TH-19409  8.2OZ', '150cm', '145 cm', '100 CO', '278 gsm  8.2 oz', 'YD', '深圳市和盛同诚纺织供应链有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0140', '假毛定位印花', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0141', '假毛', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0142', '32S/140G/M2 全棉汗布染色', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0143', '380-400G/M2 大颗粒羊羔绒', '', '', '', '', 'M', '上海鹰纺', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0144', '全棉汗布，同原样品质', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0145', 'PALACE 提花羊羔绒面料', '', '', '', '', 'M', '张家港中意毛绒有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0146', '全棉毛圈布', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0147', '全涤金光绒', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0148', '麂皮绒', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0149', 'CVC珠地网眼布', '', '180cm', 'CVC', '210G', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0150', '钩花蕾丝面料', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0151', 'Haiteng  假毛', '', '', '40%ACRYLIC 32%POLYESTER 28%MODACRYLI', '500GSM', 'M', '慈溪市海腾毛绒制品有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0152', '全涤长毛绒数码印花', '170cm', '165cm', '100PL', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0153', '泷定016S0070356复古亚麻布', '', '', 'Li29% Vi71%', '350g/㎡', 'M', '泷定大阪', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0154', '网布 PALACE P19JK006', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0155', 'QS001-R 可再生网布', '', '', '85%POLYESTER，15% SPX MESH', '140G', 'M', '宁波日山纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0156', '梅花网眼布HK126 AD-001', '', '', '100PL', '130gsm', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0157', '全涤网眼布', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0158', '75D小网眼', '', '', '100 PL', '110GSM', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0159', '100%羊毛，1160gsm', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0160', '90%羊毛，10%尼龙面料', '', '', '', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0161', '228T 尼龙塔斯隆染色', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0162', '272T 斜纹尼龙染色', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0163', '380T 压光尼丝纺染色', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0164', '尼龙DH 5563', '', '', '100%NYLON', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0165', '228T尼龙塔斯隆厚涂层', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0166', 'HYOSUNG LIOP-HS-RKW-10233', '', '', '', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0167', '240T斜纹尼龙涂层 70D*140D 60*32 - J38FW20', '', '', '100%N', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0168', '尼龙272斜', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0169', 'PALACE 尼龙四面弹', '', '', '', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0170', '轻薄快干尼龙塔丝隆', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0171', '尼龙经编网布', '', '', '', '', 'M', '海宁答案', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0172', '涤纶加密牛津斜 145CM', '', '', '100%POLY', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0173', '尼龙面料，同原样品质', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0174', '再生网眼布PPL-YZ90640(40D+40D)', '', '160+/-5CM', '85%N15%SP', '170+/-5GSM', 'M', '海宁答案', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0175', '335斜纹尼龙70D*200D', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0176', 'YW330 锦涤斜', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0177', '尼龙面料+超厚涂层', '', '', '', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0178', '尼龙面料-PPL-YXF-DS2513-1', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0179', '丰岛 再生尼龙三层防水面料-R907', '', '', '100% NYLON', '', 'M', '丰岛国际', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0180', '再生尼龙面料 泷定016S0070312', '', '', '100% NYLON', '', 'M', '时代梦商贸（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0181', '70D*70D 210T 0.5尼龙小方格-PPL-GH-70D NYGE', '', '', '100% NYLON', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0182', '20D*20D 271*198 压光尼丝纺-SL8224B', '', '', '100% NYLON', '', 'M', '苏州舜得来', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0183', '40FD*40FD 190*112 压光尼丝纺-SL8201B', '', '', '100% NYLON', '', 'M', '苏州舜得来', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0184', '70D*140D 240T斜纹尼龙', '', '', '100% NYLON', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0185', 'TH21PAK052-NEW 10D无氟防水尼龙小方格', '', '', '100% NYLON', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0186', '210T半光尼丝纺涂层 70D*70D', '', '', '100% NYLON', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0187', 'SQ232 尼龙小方格涂层面料', '', '', '100% NYLON', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0188', 'SQ801 尼龙亮面涂层', '', '', '100% NYLON', '', 'M', '苏州羽胆纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0189', 'Art DH GRAHAM PUM', '', '', '100%NYLON尼龙', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0190', 'Art SUPER WALT CHANGING', '', '', '55%NYLON 45%POLY', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0191', 'Art SKY WRC', '', '', '100%NYLON尼龙', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0192', 'DK-JL161017N-15尼龙色丁面料', '', '', '100%尼龙', '', 'M', '迪尚', 'NICOLE - 骆飞华'
    UNION ALL SELECT 'WO-0193', 'DL-908 尼龙', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0194', 'DL-2139 尼龙小方格', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0195', 'DL-1001 素色尼龙帆布', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0196', 'DL-2162 尼龙格子', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0197', '防泼水尼龙', '', '', '', '', 'YD', '黄山昱之锦新材料科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0198', 'DL-4208 方格尼龙布', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0199', 'DL-4240 细条子', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0200', 'DS-2481-2 小格子衬布复合版', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0201', 'DL-2137 尼龙格子', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0202', '70D尼丝皱 S0222', '150CM', '145/146cm', '100%NY', '', 'YD', '黄山昱之锦新材料科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0203', '100% 尼龙', '', '', '100% 尼龙', '', 'M', '苏州羽胆纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0204', 'PPL-KJ25031181 全涤牛津纺（防水+涂层）', '', '', '', '', 'M', '昆山聚成纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0205', '全涤 PPL-HY-TTA180', '', '', '', '', 'M', '昆山华阳新材料股份有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0206', '210T 涤丝纺染色', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0207', '300T 涤丝纺染色', '', '145 cm', '100PL', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0208', '75*150 仿记忆染色', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0209', '全涤色丁布', '', '', '', '', 'M', '苏州隆创', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0210', '小颗粒羊羔绒', '', '', '', '', 'PCS', '崇福新东方', 'SPRING - 戎鹏如'
    UNION ALL SELECT 'WO-0211', '75D*150D 全涤哑光色丁', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0212', '全涤摇粒绒PPL-YZ27150', '', '145CM', '100%涤', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0213', 'Art AMADEUS WR防水面料', '', '144cm', '100%PL (聚氨酯）', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0214', 'Art TARTARUGA BREATHABLE TH TPU 透气TPU面料', '', '', '66%化纤16.5%粘胶17.5%聚氨酯', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0215', 'Art FUTURE HPU TRP(DH5434)', '', '142cm', '70%化纤,30%聚氨酯', '', 'M', '苏州羽胆纺织有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0216', '经编针织布', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0217', '涤纶里布', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0218', '涤纶网布', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0219', '63D*75D,(BA2075)', '', '142CM', '100%P', '75GSM', 'M', '苏州市本森纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0220', '舒美绸68D*75D 108GSM', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0221', '全涤小方格-同原样', '', '', '', '', 'M', '苏州舜来', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0222', '50D*75D全涤色丁布', '', '145cm', '100 PL', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0223', '012S0084580 涤塔夫', '', '140cm', '100 PL', '', 'M', '泷定大阪', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0224', 'PPL-YZ-19137 全涤双面摇粒绒', '', '160 cm', '100PL', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0225', '全涤背胶斜纹贴布面料', '', '', '', '', 'M', '南通万誉服饰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0226', 'SQ502 涤纶牛津布三合一复合面料', '', '140 cm', '100PL', '', 'M', '苏州羽胆纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0227', 'SQ222 涤纶Sorona斜纹三层复合面料', '', '140 cm', '100PL', '', 'M', '苏州羽胆纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0228', 'SQ238 涤纶平纹Sorona三层复合面料', '', '140 cm', '100PL', '', 'M', '苏州羽胆纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0229', 'DB10042C 75D平纹贴可特T800 抗静电/防水', '', '145cm', '100PL', '', 'YD', '深圳市和盛同诚纺织供应链有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0230', 'RD25514全涤大提花', '', '', '', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0231', '全涤拉绒布印花-同原样', '', '', '', '', 'M', '上海木风实业有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0232', '仿麂皮绒', '', '', '', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0233', 'DL-625 再生涤纶格子面料', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0234', 'DL-908 涤纶面料', '', '', '', '', 'M', '东莞源鑫丰', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0235', '50D*75D全涤哑光色丁布', '', '145cm', '100 PL', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0236', '350g 全涤羊羔绒 YZ81980', '160cm', '158cm', '100PL', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0237', 'PU面料 涤纶底布', '', '', '表：100 PU 底：100 PL', '', 'M', '南京万泰纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0238', '50D*50D 蚕丝缎', '150cm', '145cm', '100 PL', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0239', '63D*66D 细斜纹色丁', '148cm', '145cm', '100 PL', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0240', '涤纶厚色丁数码印花', '', '140cm', '100%涤', '', 'M', '吴江歌华', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0241', '60s/2 TC真记忆牛津 75D*60/2 199*99', '', '', '52T48C', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0242', 'VISCOSE RAYON', '', '', '', '', 'M', '三缬纺织(上海)有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0243', '75D*40s 醋酸人棉提花面料', '', '', '', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0244', '人造毛', '', '', '', '', 'M', '慈溪市海腾毛绒制品有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0245', '羊羔绒-同原样', '', '', '', '', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0246', '毛料面料 PALACE 800g，', '', '', '50羊毛，50涤', '', 'M', '绍兴润豆', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0247', '毛涤混纺Takisada -82-7808R', '', '', '', '', 'M', '泷定纺织品(上海)有限公司', 'ZHULY - 朱利亚'
    UNION ALL SELECT 'WO-0248', '13MM涤腈假毛染色 -YZ8016', '153/155 cm', '', '15%腈纶 85%涤纶', '550GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0249', '13MM涤腈假毛提花-YZ9182', '153/155 cm', '', '15%腈纶 85%涤纶', '550GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0250', '13MM6040涤腈假毛 -YZ60405', '150cm', '', '60涤纶40腈纶', '450-480GSM', 'M', '缘章纺织科技（上海）有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0251', '100% WOOL', '', '', '', '', 'M', '余姚辉煌', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0252', 'ZhanFa Beta Lt 顶级硬壳', '150cm', '148cm', '90NY10SP', '180GSSM', 'M', '广州展发纺织科技有限公司', 'WEIFF - 魏芳芳'
    UNION ALL SELECT 'WO-0253', '10S*10S/30*30,150CM涤纱+1.2尼龙植绒印花', '', '', '', '', 'M', '苏州榕树纺织有限公司', 'WEIFF - 魏芳芳'
) AS seed
JOIN base_material_type mt ON mt.code = 'WO'
LEFT JOIN base_measurement_unit u ON u.code = seed.unit_code
WHERE NOT EXISTS (
    SELECT 1 FROM base_material existing WHERE existing.code = seed.code
);
