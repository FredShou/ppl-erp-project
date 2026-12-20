package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.dto.MaterialForm;
import com.ppl.erp.entity.Currency;
import com.ppl.erp.entity.Material;
import com.ppl.erp.entity.MaterialPlanningLevel;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.entity.MeasurementUnit;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.entity.ZipperOptionType;
import com.ppl.erp.mapper.CurrencyMapper;
import com.ppl.erp.mapper.MaterialMapper;
import com.ppl.erp.mapper.MaterialTypeMapper;
import com.ppl.erp.mapper.MeasurementUnitMapper;
import com.ppl.erp.mapper.PartnerRepository;
import com.ppl.erp.vo.MaterialDetailVO;
import com.ppl.erp.vo.MaterialItemVO;
import com.ppl.erp.vo.MaterialOptionsVO;
import com.ppl.erp.vo.MaterialPage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
public class MaterialService {

    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {};

    public static final List<String> ZIPPER_BRANDS = List.of(
            "YKK",
            "RIRI",
            "Lampo",
            "IDEAL Fastener",
            "YBS",
            "Talon",
            "SBS（浔兴）",
            "SAB（伟星）",
            "YCC（东龙）",
            "HSD（华圣达）",
            "CMZ（驰马）",
            "3F（福兴）",
            "KEE（开易）",
            "和合（HEHE）"
    );

    public static final List<String> ZIPPER_MATERIALS = List.of(
            "尼龙",
            "尼龙隐形",
            "尼龙防水",
            "树脂",
            "金属"
    );

    private final MaterialMapper mapper;
    private final MaterialTypeMapper materialTypeMapper;
    private final MeasurementUnitMapper measurementUnitMapper;
    private final PartnerRepository partnerRepository;
    private final CurrencyMapper currencyMapper;
    private final ObjectMapper objectMapper;
    @Nullable
    private final MaterialSearchService searchService;
    @Nullable
    private final ZipperOptionService zipperOptionService;

    public MaterialService(
            MaterialMapper mapper,
            MaterialTypeMapper materialTypeMapper,
            MeasurementUnitMapper measurementUnitMapper,
            PartnerRepository partnerRepository,
            CurrencyMapper currencyMapper,
            ObjectMapper objectMapper
    ) {
        this(mapper, materialTypeMapper, measurementUnitMapper, partnerRepository, currencyMapper, objectMapper, null, null);
    }

    public MaterialService(
            MaterialMapper mapper,
            MaterialTypeMapper materialTypeMapper,
            MeasurementUnitMapper measurementUnitMapper,
            PartnerRepository partnerRepository,
            CurrencyMapper currencyMapper,
            ObjectMapper objectMapper,
            @Nullable MaterialSearchService searchService
    ) {
        this(mapper, materialTypeMapper, measurementUnitMapper, partnerRepository, currencyMapper, objectMapper, searchService, null);
    }

    @Autowired
    public MaterialService(
            MaterialMapper mapper,
            MaterialTypeMapper materialTypeMapper,
            MeasurementUnitMapper measurementUnitMapper,
            PartnerRepository partnerRepository,
            CurrencyMapper currencyMapper,
            ObjectMapper objectMapper,
            @Nullable MaterialSearchService searchService,
            @Nullable ZipperOptionService zipperOptionService
    ) {
        this.mapper = mapper;
        this.materialTypeMapper = materialTypeMapper;
        this.measurementUnitMapper = measurementUnitMapper;
        this.partnerRepository = partnerRepository;
        this.currencyMapper = currencyMapper;
        this.objectMapper = objectMapper;
        this.searchService = searchService;
        this.zipperOptionService = zipperOptionService;
    }

    @Transactional(readOnly = true)
    public MaterialPage list(MaterialFilter filter, int page, int size) {
        if (searchService != null && searchService.isEnabled()) {
            var esResult = searchService.search(filter, page, size);
            if (esResult.isPresent()) {
                var hitPage = esResult.get();
                if (hitPage.ids().isEmpty()) {
                    return new MaterialPage(List.of(), hitPage.total());
                }
                Map<Long, Material> rowById = mapper.selectByIds(hitPage.ids()).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity()));
                List<Material> ordered = hitPage.ids().stream()
                        .map(rowById::get)
                        .filter(Objects::nonNull)
                        .toList();
                return new MaterialPage(toItemVOs(ordered), hitPage.total());
            }
        }
        List<Long> categoryTypeIds = resolveCategoryTypeIds(filter.majorCategory());
        if (categoryTypeIds != null && categoryTypeIds.isEmpty()) {
            return new MaterialPage(List.of(), 0);
        }
        Page<Material> result = mapper.selectPage(new Page<>(page, size), query(filter, categoryTypeIds));
        List<MaterialItemVO> items = toItemVOs(result.getRecords());
        return new MaterialPage(items, result.getTotal());
    }

    @Transactional(readOnly = true)
    public MaterialDetailVO detail(long id) {
        Material row = mapper.selectById(id);
        requireExisting(row != null);
        MaterialType type = materialTypeMapper.selectById(row.getMaterialTypeId());
        Map<Long, MeasurementUnit> units = loadUnitMap(List.of(row));
        return toDetailVO(row, type, units);
    }

    @Transactional(readOnly = true)
    public MaterialDetailVO detailByCode(String code) {
        if (!StringUtils.hasText(code)) {
            throw new BizException("物料编号不能为空");
        }
        Material row = mapper.selectOne(
                Wrappers.<Material>lambdaQuery()
                        .eq(Material::getCode, code.strip().toUpperCase())
                        .last("LIMIT 1")
        );
        if (row == null) {
            throw new BizException("未找到编号为「" + code.strip() + "」的物料");
        }
        MaterialType type = materialTypeMapper.selectById(row.getMaterialTypeId());
        Map<Long, MeasurementUnit> units = loadUnitMap(List.of(row));
        return toDetailVO(row, type, units);
    }

    @Transactional(readOnly = true)
    public MaterialOptionsVO options() {
        List<MaterialType> allTypes = materialTypeMapper.selectList(
                Wrappers.<MaterialType>lambdaQuery()
                        .orderByAsc(MaterialType::getLevel)
                        .orderByAsc(MaterialType::getSortOrder)
                        .orderByAsc(MaterialType::getCode)
        );
        Map<Long, MaterialType> typeById = allTypes.stream()
                .collect(Collectors.toMap(MaterialType::getId, Function.identity()));
        Set<Long> parentIds = allTypes.stream()
                .map(MaterialType::getParentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<MaterialOptionsVO.MaterialTypeOption> materialTypes = allTypes.stream()
                .map(t -> new MaterialOptionsVO.MaterialTypeOption(
                        t.getId(),
                        t.getParentId(),
                        t.getLevel(),
                        t.getCode(),
                        t.getCodePrefix() == null ? "" : t.getCodePrefix(),
                        normalizeMajorCategory(t.getMajorCategory()),
                        t.getName(),
                        t.getName2(),
                        buildPathName(t, typeById),
                        !parentIds.contains(t.getId()),
                        extractAttributeDefs(t),
                        Boolean.TRUE.equals(t.getDisabled())
                ))
                .toList();

        List<MaterialOptionsVO.UnitOption> measurementUnits = measurementUnitMapper.selectList(
                        Wrappers.<MeasurementUnit>lambdaQuery()
                                .orderByAsc(MeasurementUnit::getDisabled)
                                .orderByAsc(MeasurementUnit::getCode)
                ).stream()
                .map(u -> new MaterialOptionsVO.UnitOption(
                        u.getId(),
                        u.getCode(),
                        u.getName(),
                        u.getUnitType(),
                        u.getUnitType() != null ? u.getUnitType().label() : "",
                        Boolean.TRUE.equals(u.getDisabled())
                ))
                .toList();

        List<MaterialOptionsVO.PartnerOption> customers = loadPartnerOptions(PartnerKind.CUSTOMER);
        List<MaterialOptionsVO.PartnerOption> suppliers = loadPartnerOptions(PartnerKind.SUPPLIER);

        List<MaterialOptionsVO.CurrencyOption> currencies = currencyMapper.selectList(
                        Wrappers.<Currency>lambdaQuery()
                                .orderByAsc(Currency::getDisabled)
                                .orderByAsc(Currency::getCode)
                ).stream()
                .map(c -> new MaterialOptionsVO.CurrencyOption(
                        c.getCode(),
                        c.getName(),
                        Boolean.TRUE.equals(c.getDisabled())
                ))
                .toList();

        List<String> zipperBrands = zipperOptionService != null
                ? zipperOptionService.listEnabledValues(ZipperOptionType.BRAND)
                : ZIPPER_BRANDS;
        List<String> zipperMaterials = zipperOptionService != null
                ? zipperOptionService.listEnabledValues(ZipperOptionType.MATERIAL)
                : ZIPPER_MATERIALS;
        List<String> zipperSliders = zipperOptionService != null
                ? zipperOptionService.listEnabledValues(ZipperOptionType.SLIDER)
                : List.of();
        List<String> zipperTeethColors = zipperOptionService != null
                ? zipperOptionService.listEnabledValues(ZipperOptionType.TEETH_COLOR)
                : List.of();

        return new MaterialOptionsVO(
                materialTypes,
                measurementUnits,
                customers,
                suppliers,
                currencies,
                zipperBrands,
                zipperMaterials,
                zipperSliders,
                zipperTeethColors
        );
    }

    @Transactional(readOnly = true)
    public String nextCode(long materialTypeId) {
        MaterialType type = materialTypeMapper.selectById(materialTypeId);
        if (type == null) {
            throw new BizException("所选物料种类不存在");
        }
        String prefix = resolveCodePrefix(type);
        if (prefix.isEmpty()) {
            return "";
        }
        return formatGeneratedCode(prefix, nextSequenceForPrefix(prefix));
    }

    @Transactional
    public MaterialDetailVO create(MaterialForm form, String operator) {
        MaterialType type = validateReferences(form);
        String prefix = resolveCodePrefix(type);
        if (prefix.isEmpty()) {
            throw new BizException("所选物料种类未配置编号开头或代码，无法自动生成物料编号");
        }
        int nextSeq = nextSequenceForPrefix(prefix);
        Material entity = toEntity(form, type, formatGeneratedCode(prefix, nextSeq), operator);
        entity.setDisabled(false);

        int maxAttempts = 5;
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            entity.setCode(formatGeneratedCode(prefix, nextSeq + attempt));
            try {
                mapper.insert(entity);
                if (searchService != null) {
                    searchService.syncAfterCommit(entity.getId());
                }
                return detail(entity.getId());
            } catch (DuplicateKeyException ex) {
                if (attempt == maxAttempts - 1) {
                    throw new BizException("物料编号生成冲突，请重试");
                }
            }
        }
        throw new BizException("物料编号生成失败，请重试");
    }

    @Transactional
    public MaterialDetailVO update(long id, MaterialForm form, String operator) {
        Material existing = mapper.selectById(id);
        requireExisting(existing != null);
        MaterialType type = validateReferences(form);
        String resolvedCode = StringUtils.hasText(form.code())
                ? form.code().strip().toUpperCase()
                : existing.getCode();
        Material entity = toEntity(form, type, resolvedCode, operator);
        entity.setId(id);
        entity.setDisabled(existing.getDisabled());
        try {
            mapper.updateById(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException("物料编号已存在");
        }
        if (searchService != null) {
            searchService.syncAfterCommit(id);
        }
        return detail(id);
    }

    public void setDisabled(long id, boolean disabled, String operator) {
        requireExisting(mapper.update(Wrappers.<Material>lambdaUpdate()
                .eq(Material::getId, id)
                .set(Material::getDisabled, disabled)
                .set(Material::getUpdatedBy, safeOperator(operator))) > 0);
        if (searchService != null) {
            searchService.syncAfterCommit(id);
        }
    }

    @Transactional
    public void delete(long id) {
        requireExisting(mapper.deleteById(id) > 0);
        if (searchService != null) {
            searchService.deleteAfterCommit(id);
        }
    }

    @Transactional(readOnly = true)
    public String export(MaterialFilter filter) {
        List<Long> categoryTypeIds = resolveCategoryTypeIds(filter.majorCategory());
        List<Material> rows = (categoryTypeIds != null && categoryTypeIds.isEmpty())
                ? List.of()
                : mapper.selectList(query(filter, categoryTypeIds));
        List<MaterialItemVO> items = toItemVOs(rows);
        String majorCategory = filter.majorCategory() == null ? "" : filter.majorCategory().strip();
        boolean fabricOnly = "01".equals(majorCategory);
        boolean accessoryOnly = "02".equals(majorCategory);

        StringBuilder csv = new StringBuilder("\uFEFF物料编号,物料种类,");
        if (fabricOnly) {
            csv.append("描述(织法 供应商编号),边到边门幅,可裁门幅,成份,克重,");
        } else if (accessoryOnly) {
            csv.append("规格,品牌,材质,");
        } else {
            csv.append("大类,描述(织法 供应商编号),边到边门幅,可裁门幅,成份,克重,规格,品牌,材质,");
        }
        csv.append("物料清单单位,采购单位,库存单位,计划等级,一次收货,少收百分比,超收百分比,状态,经办人,最后修改日期\r\n");

        for (MaterialItemVO item : items) {
            csv.append(csvCell(item.code())).append(',')
                    .append(csvCell(formatType(item.materialTypeCode(), item.materialTypeName()))).append(',');
            if (fabricOnly) {
                csv.append(csvCell(item.description())).append(',')
                        .append(csvCell(item.edgeToEdgeWidth())).append(',')
                        .append(csvCell(item.cuttableWidth())).append(',')
                        .append(csvCell(item.composition())).append(',')
                        .append(csvCell(item.gramWeight())).append(',');
            } else if (accessoryOnly) {
                csv.append(csvCell(item.specification())).append(',')
                        .append(csvCell(item.zipperBrand())).append(',')
                        .append(csvCell(item.zipperMaterial())).append(',');
            } else {
                csv.append(csvCell("01".equals(item.majorCategory()) ? "面料" : "辅料")).append(',')
                        .append(csvCell(item.description())).append(',')
                        .append(csvCell(item.edgeToEdgeWidth())).append(',')
                        .append(csvCell(item.cuttableWidth())).append(',')
                        .append(csvCell(item.composition())).append(',')
                        .append(csvCell(item.gramWeight())).append(',')
                        .append(csvCell(item.specification())).append(',')
                        .append(csvCell(item.zipperBrand())).append(',')
                        .append(csvCell(item.zipperMaterial())).append(',');
            }
            csv.append(csvCell(formatType(item.bomUnitCode(), item.bomUnitName()))).append(',')
                    .append(csvCell(formatType(item.purchaseUnitCode(), item.purchaseUnitName()))).append(',')
                    .append(csvCell(formatType(item.inventoryUnitCode(), item.inventoryUnitName()))).append(',')
                    .append(csvCell(item.planningLevel() != null ? item.planningLevel().label() : "")).append(',')
                    .append(Boolean.TRUE.equals(item.oneTimeReceipt()) ? "是" : "否").append(',')
                    .append(formatDecimal(item.underReceiptPercent())).append(',')
                    .append(formatDecimal(item.overReceiptPercent())).append(',')
                    .append(Boolean.TRUE.equals(item.disabled()) ? "已停用" : "已启用").append(',')
                    .append(csvCell(item.updatedBy())).append(',')
                    .append(item.updatedAt() != null ? item.updatedAt().format(CSV_DATE_FORMAT) : "")
                    .append("\r\n");
        }
        return csv.toString();
    }

    private List<Long> resolveCategoryTypeIds(String majorCategory) {
        if (!StringUtils.hasText(majorCategory)) {
            return null;
        }
        String normalized = majorCategory.strip();
        return materialTypeMapper.selectList(
                        Wrappers.<MaterialType>lambdaQuery()
                                .select(MaterialType::getId)
                                .eq(MaterialType::getMajorCategory, normalized)
                ).stream()
                .map(MaterialType::getId)
                .toList();
    }

    private LambdaQueryWrapper<Material> query(MaterialFilter filter, List<Long> categoryTypeIds) {
        LambdaQueryWrapper<Material> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("specification LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("zipper_brand LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("zipper_material LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("composition LIKE {0} ESCAPE '!'", pattern));
        }
        if (categoryTypeIds != null) {
            query.in(Material::getMaterialTypeId, categoryTypeIds);
        }
        return query
                .eq(filter.materialTypeId() != null, Material::getMaterialTypeId, filter.materialTypeId())
                .eq(filter.planningLevel() != null, Material::getPlanningLevel, filter.planningLevel())
                .eq(filter.disabled() != null, Material::getDisabled, filter.disabled())
                .orderByAsc(Material::getCode);
    }

    private MaterialType validateReferences(MaterialForm form) {
        MaterialType type = materialTypeMapper.selectById(form.materialTypeId());
        if (type == null) {
            throw new BizException("所选物料种类不存在");
        }
        Set<Long> unitIds = Stream.of(form.bomUnitId(), form.purchaseUnitId(), form.inventoryUnitId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!unitIds.isEmpty()) {
            Map<Long, MeasurementUnit> found = measurementUnitMapper.selectByIds(unitIds).stream()
                    .collect(Collectors.toMap(MeasurementUnit::getId, Function.identity()));
            if (form.bomUnitId() != null && !found.containsKey(form.bomUnitId())) {
                throw new BizException("所选物料清单单位不存在");
            }
            if (form.purchaseUnitId() != null && !found.containsKey(form.purchaseUnitId())) {
                throw new BizException("所选采购单位不存在");
            }
            if (form.inventoryUnitId() != null && !found.containsKey(form.inventoryUnitId())) {
                throw new BizException("所选库存单位不存在");
            }
        }
        if (StringUtils.hasText(form.imageObjectKey())) {
            MaterialImageService.validateObjectKey(form.imageObjectKey().strip());
        }
        return type;
    }

    private Material toEntity(MaterialForm form, MaterialType type, String code, String operator) {
        boolean isFabric = "01".equals(normalizeMajorCategory(type.getMajorCategory()));
        boolean isZipper = !isFabric && isZipperType(type);
        Material row = new Material();
        row.setMaterialTypeId(form.materialTypeId());
        row.setCode(code);
        row.setDescription(isFabric ? trimToEmpty(form.description()) : "");
        row.setEdgeToEdgeWidth(isFabric ? trimToEmpty(form.edgeToEdgeWidth()) : "");
        row.setCuttableWidth(isFabric ? trimToEmpty(form.cuttableWidth()) : "");
        row.setComposition(isFabric ? trimToEmpty(form.composition()) : "");
        row.setGramWeight(isFabric ? trimToEmpty(form.gramWeight()) : "");
        row.setSpecification(isFabric ? "" : trimToEmpty(form.specification()));
        row.setZipperBrand(isZipper ? trimToEmpty(form.zipperBrand()) : "");
        row.setZipperMaterial(isZipper ? trimToEmpty(form.zipperMaterial()) : "");
        row.setBomUnitId(form.bomUnitId());
        row.setPurchaseUnitId(form.purchaseUnitId());
        row.setInventoryUnitId(form.inventoryUnitId());
        row.setPlanningLevel(form.planningLevel() != null ? form.planningLevel() : MaterialPlanningLevel.WORK_ORDER);
        row.setDeliveryDays(form.deliveryDays());
        row.setOneTimeReceipt(Boolean.TRUE.equals(form.oneTimeReceipt()));
        row.setUnderReceiptPercent(form.underReceiptPercent());
        row.setOverReceiptPercent(form.overReceiptPercent());
        row.setDetailDescription(trimToEmpty(form.detailDescription()));
        row.setImageObjectKey(trimToEmpty(form.imageObjectKey()));
        row.setAttributesJson(writeJson(cleanAttributes(form.attributes())));
        row.setCustomersJson("[]");
        row.setSuppliersJson("[]");
        row.setUpdatedBy(safeOperator(operator));
        return row;
    }

    static boolean isZipperType(MaterialType type) {
        if (type == null || "01".equals(normalizeMajorCategory(type.getMajorCategory()))) {
            return false;
        }
        String code = trimToEmpty(type.getCode());
        String codePrefix = trimToEmpty(type.getCodePrefix());
        String name = trimToEmpty(type.getName());
        return "ZP".equalsIgnoreCase(code)
                || "ZP".equalsIgnoreCase(codePrefix)
                || name.contains("拉链");
    }

    private int nextSequenceForPrefix(String prefix) {
        String head = prefix + "-";
        List<Material> existing = mapper.selectList(
                Wrappers.<Material>query()
                        .select("code")
                        .likeRight("code", head)
        );
        int maxSeq = 0;
        for (Material row : existing) {
            String code = row.getCode();
            if (code == null || code.length() <= head.length()) {
                continue;
            }
            String suffix = code.substring(head.length());
            if (suffix.matches("\\d{1,8}")) {
                int seq = Integer.parseInt(suffix);
                if (seq > maxSeq) {
                    maxSeq = seq;
                }
            }
        }
        return maxSeq + 1;
    }

    private static String resolveCodePrefix(MaterialType type) {
        if (StringUtils.hasText(type.getCodePrefix())) {
            return type.getCodePrefix().strip().toUpperCase();
        }
        if (StringUtils.hasText(type.getCode())) {
            return type.getCode().strip().toUpperCase();
        }
        return "";
    }

    private static String formatGeneratedCode(String prefix, int sequence) {
        return String.format("%s-%04d", prefix, sequence);
    }

    private static String normalizeMajorCategory(String majorCategory) {
        return "01".equals(majorCategory) ? "01" : "02";
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.strip();
    }

    private static <V> V lookup(Map<Long, V> map, Long key) {
        return key == null ? null : map.get(key);
    }

    private List<MaterialItemVO> toItemVOs(List<Material> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> typeIds = rows.stream().map(Material::getMaterialTypeId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, MaterialType> typeMap = typeIds.isEmpty() ? Map.of()
                : materialTypeMapper.selectByIds(typeIds).stream()
                        .collect(Collectors.toMap(MaterialType::getId, Function.identity()));
        Map<Long, MeasurementUnit> unitMap = loadUnitMap(rows);

        return rows.stream().map(row -> {
            MaterialType type = lookup(typeMap, row.getMaterialTypeId());
            MeasurementUnit bomUnit = lookup(unitMap, row.getBomUnitId());
            MeasurementUnit purchaseUnit = lookup(unitMap, row.getPurchaseUnitId());
            MeasurementUnit inventoryUnit = lookup(unitMap, row.getInventoryUnitId());
            return new MaterialItemVO(
                    row.getId(),
                    row.getMaterialTypeId(),
                    type != null ? type.getCode() : "",
                    type != null ? type.getName() : "",
                    type != null ? normalizeMajorCategory(type.getMajorCategory()) : "02",
                    row.getCode(),
                    trimToEmpty(row.getDescription()),
                    trimToEmpty(row.getEdgeToEdgeWidth()),
                    trimToEmpty(row.getCuttableWidth()),
                    trimToEmpty(row.getComposition()),
                    trimToEmpty(row.getGramWeight()),
                    trimToEmpty(row.getSpecification()),
                    trimToEmpty(row.getZipperBrand()),
                    trimToEmpty(row.getZipperMaterial()),
                    row.getBomUnitId(),
                    bomUnit != null ? bomUnit.getCode() : "",
                    bomUnit != null ? bomUnit.getName() : "",
                    row.getPurchaseUnitId(),
                    purchaseUnit != null ? purchaseUnit.getCode() : "",
                    purchaseUnit != null ? purchaseUnit.getName() : "",
                    row.getInventoryUnitId(),
                    inventoryUnit != null ? inventoryUnit.getCode() : "",
                    inventoryUnit != null ? inventoryUnit.getName() : "",
                    row.getPlanningLevel(),
                    row.getDeliveryDays(),
                    Boolean.TRUE.equals(row.getOneTimeReceipt()),
                    row.getUnderReceiptPercent(),
                    row.getOverReceiptPercent(),
                    MaterialImageService.buildContentUrl(row.getImageObjectKey()),
                    Boolean.TRUE.equals(row.getDisabled()),
                    row.getUpdatedBy(),
                    row.getUpdatedAt()
            );
        }).toList();
    }

    private MaterialDetailVO toDetailVO(Material row, MaterialType type, Map<Long, MeasurementUnit> unitMap) {
        MeasurementUnit bomUnit = lookup(unitMap, row.getBomUnitId());
        MeasurementUnit purchaseUnit = lookup(unitMap, row.getPurchaseUnitId());
        MeasurementUnit inventoryUnit = lookup(unitMap, row.getInventoryUnitId());
        return new MaterialDetailVO(
                row.getId(),
                row.getMaterialTypeId(),
                type != null ? type.getCode() : "",
                type != null ? type.getName() : "",
                type != null ? normalizeMajorCategory(type.getMajorCategory()) : "02",
                row.getCode(),
                trimToEmpty(row.getDescription()),
                trimToEmpty(row.getEdgeToEdgeWidth()),
                trimToEmpty(row.getCuttableWidth()),
                trimToEmpty(row.getComposition()),
                trimToEmpty(row.getGramWeight()),
                trimToEmpty(row.getSpecification()),
                trimToEmpty(row.getZipperBrand()),
                trimToEmpty(row.getZipperMaterial()),
                row.getBomUnitId(),
                bomUnit != null ? bomUnit.getCode() : "",
                bomUnit != null ? bomUnit.getName() : "",
                row.getPurchaseUnitId(),
                purchaseUnit != null ? purchaseUnit.getCode() : "",
                purchaseUnit != null ? purchaseUnit.getName() : "",
                row.getInventoryUnitId(),
                inventoryUnit != null ? inventoryUnit.getCode() : "",
                inventoryUnit != null ? inventoryUnit.getName() : "",
                row.getPlanningLevel(),
                row.getDeliveryDays(),
                Boolean.TRUE.equals(row.getOneTimeReceipt()),
                row.getUnderReceiptPercent(),
                row.getOverReceiptPercent(),
                row.getDetailDescription() == null ? "" : row.getDetailDescription(),
                row.getImageObjectKey() == null ? "" : row.getImageObjectKey(),
                MaterialImageService.buildContentUrl(row.getImageObjectKey()),
                readJson(row.getAttributesJson(), MAP_TYPE, Map.of()),
                Boolean.TRUE.equals(row.getDisabled()),
                row.getUpdatedBy(),
                row.getUpdatedAt()
        );
    }

    private Map<Long, MeasurementUnit> loadUnitMap(List<Material> rows) {
        Set<Long> unitIds = rows.stream()
                .flatMap(r -> Stream.of(r.getBomUnitId(), r.getPurchaseUnitId(), r.getInventoryUnitId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (unitIds.isEmpty()) {
            return Map.of();
        }
        return measurementUnitMapper.selectByIds(unitIds).stream()
                .collect(Collectors.toMap(MeasurementUnit::getId, Function.identity()));
    }

    private List<MaterialOptionsVO.PartnerOption> loadPartnerOptions(PartnerKind kind) {
        var companies = partnerRepository.search(
                new PartnerRepository.Search("", List.of(kind.name()), null),
                null,
                0
        );
        if (companies.isEmpty()) {
            return List.of();
        }
        List<Long> ids = companies.stream().map(PartnerRepository.Company::id).toList();
        Map<Long, Boolean> disabledByPartnerId = new HashMap<>();
        for (var role : partnerRepository.roles(ids, List.of(kind))) {
            disabledByPartnerId.put(role.partnerId(), role.disabled());
        }
        return companies.stream()
                .map(c -> new MaterialOptionsVO.PartnerOption(
                        c.id(),
                        c.code(),
                        c.name(),
                        c.currencyCode(),
                        disabledByPartnerId.getOrDefault(c.id(), false)
                ))
                .sorted(Comparator.comparing(MaterialOptionsVO.PartnerOption::disabled)
                        .thenComparing(MaterialOptionsVO.PartnerOption::code))
                .toList();
    }

    private static String buildPathName(MaterialType type, Map<Long, MaterialType> byId) {
        List<String> parts = new ArrayList<>();
        MaterialType cursor = type;
        int guard = 0;
        while (cursor != null && guard++ < 5) {
            parts.add(0, cursor.getName());
            cursor = cursor.getParentId() != null ? byId.get(cursor.getParentId()) : null;
        }
        return String.join(" / ", parts);
    }

    private static List<MaterialOptionsVO.AttributeDef> extractAttributeDefs(MaterialType type) {
        List<MaterialOptionsVO.AttributeDef> defs = new ArrayList<>();
        addAttr(defs, "attr1", type.getAttr1());
        addAttr(defs, "attr2", type.getAttr2());
        addAttr(defs, "attr3", type.getAttr3());
        addAttr(defs, "attr4", type.getAttr4());
        addAttr(defs, "attr5", type.getAttr5());
        addAttr(defs, "attr6", type.getAttr6());
        addAttr(defs, "attr7", type.getAttr7());
        addAttr(defs, "attr8", type.getAttr8());
        addAttr(defs, "attr9", type.getAttr9());
        addAttr(defs, "attr10", type.getAttr10());
        addAttr(defs, "itemAttr1", type.getItemAttr1());
        addAttr(defs, "itemAttr2", type.getItemAttr2());
        addAttr(defs, "itemAttr3", type.getItemAttr3());
        addAttr(defs, "itemAttr4", type.getItemAttr4());
        return defs;
    }

    private static void addAttr(List<MaterialOptionsVO.AttributeDef> defs, String key, String label) {
        if (StringUtils.hasText(label)) {
            defs.add(new MaterialOptionsVO.AttributeDef(key, label.strip()));
        }
    }

    private static Map<String, String> cleanAttributes(Map<String, String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, String> cleaned = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (StringUtils.hasText(k) && v != null && !v.strip().isEmpty()) {
                cleaned.put(k.strip(), v.strip());
            }
        });
        return cleaned;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BizException("序列化物料扩展数据失败");
        }
    }

    private <T> T readJson(String json, TypeReference<T> typeRef, T fallback) {
        if (!StringUtils.hasText(json)) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException ex) {
            return fallback;
        }
    }

    private static String safeOperator(String operator) {
        return StringUtils.hasText(operator) ? operator.strip() : "";
    }

    private static String formatType(String code, String name) {
        if (!StringUtils.hasText(code) && !StringUtils.hasText(name)) return "";
        if (!StringUtils.hasText(code)) return name;
        return "(" + code + ") -- " + name;
    }

    private static String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static void requireExisting(boolean exists) {
        if (!exists) {
            throw new BizException("该物料记录已不存在，请刷新列表");
        }
    }
}
