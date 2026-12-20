package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialTypeFilter;
import com.ppl.erp.dto.MaterialTypeForm;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.mapper.MaterialTypeMapper;
import com.ppl.erp.vo.MaterialTypeNode;
import com.ppl.erp.vo.MaterialTypeTreeResponse;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
public class MaterialTypeService {

    public static final int MAX_LEVEL = 2;

    private final MaterialTypeMapper mapper;
    @Nullable
    private final MaterialSearchService materialSearchService;

    public MaterialTypeService(MaterialTypeMapper mapper) {
        this(mapper, null);
    }

    @Autowired
    public MaterialTypeService(MaterialTypeMapper mapper, @Nullable MaterialSearchService materialSearchService) {
        this.mapper = mapper;
        this.materialSearchService = materialSearchService;
    }

    public MaterialTypeTreeResponse tree(MaterialTypeFilter filter) {
        List<MaterialType> all = loadAllOrdered();
        TreeContext ctx = TreeContext.from(all);

        boolean hasFilter = hasFilter(filter);
        Set<Long> matchedIds = new HashSet<>();
        Set<Long> visibleIds = new HashSet<>();

        long level1Count = 0;
        long level2Count = 0;
        long level3Count = 0;

        for (MaterialType row : all) {
            if (!hasFilter || matches(row, filter)) {
                matchedIds.add(row.getId());
                if (row.getLevel() == 1) {
                    level1Count++;
                } else if (row.getLevel() == 2) {
                    level2Count++;
                } else if (row.getLevel() == 3) {
                    level3Count++;
                }
                Long cursor = row.getId();
                while (cursor != null && visibleIds.add(cursor)) {
                    MaterialType current = ctx.byId.get(cursor);
                    cursor = current == null ? null : current.getParentId();
                }
            }
        }

        List<MaterialTypeNode> roots = buildTree(ctx, null, visibleIds, matchedIds);
        return new MaterialTypeTreeResponse(roots, matchedIds.size(), level1Count, level2Count, level3Count);
    }

    public List<MaterialTypeNode> parents() {
        List<MaterialType> all = loadAllOrdered();
        TreeContext ctx = TreeContext.from(all);
        Set<Long> parentEligibleIds = new HashSet<>();
        for (MaterialType row : all) {
            if (row.getLevel() != null && row.getLevel() < MAX_LEVEL) {
                parentEligibleIds.add(row.getId());
            }
        }
        return buildTree(ctx, null, parentEligibleIds, parentEligibleIds);
    }

    @Transactional
    public void create(MaterialTypeForm form) {
        MaterialType parent = resolveParent(form.parentId());
        int level = parent == null ? 1 : parent.getLevel() + 1;
        String majorCategory = parent != null ? normalizeMajorCategory(parent.getMajorCategory()) : form.majorCategory();
        int sortOrder = nextSortOrder(form.parentId());
        MaterialType entity = toEntity(form, level, sortOrder, majorCategory);
        try {
            mapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException("物料种类代码已存在");
        }
    }

    @Transactional
    public void update(long id, MaterialTypeForm form) {
        MaterialType existing = mapper.selectById(id);
        if (existing == null) {
            throw new BizException("该记录已不存在，请刷新列表");
        }

        Long newParentId = form.parentId();
        if (Objects.equals(newParentId, id)) {
            throw new BizException("上级物料种类不能选择自身");
        }

        List<MaterialType> all = loadAllOrdered();
        TreeContext ctx = TreeContext.from(all);

        int newLevel;
        String majorCategory = form.majorCategory();
        if (newParentId == null) {
            newLevel = 1;
        } else {
            MaterialType parent = ctx.byId.get(newParentId);
            if (parent == null) {
                throw new BizException("上级物料种类不存在");
            }
            if (isDescendant(ctx, id, newParentId)) {
                throw new BizException("上级物料种类不能选择当前分类的子分类");
            }
            newLevel = parent.getLevel() + 1;
            majorCategory = normalizeMajorCategory(parent.getMajorCategory());
        }

        int subtreeHeight = subtreeHeight(ctx, id);
        if (newLevel + subtreeHeight > MAX_LEVEL) {
            throw new BizException("调整上级后将超过两级分类限制，请先调整子分类");
        }

        int sortOrder = Objects.equals(existing.getParentId(), newParentId)
                ? (existing.getSortOrder() == null ? nextSortOrder(newParentId) : existing.getSortOrder())
                : nextSortOrder(newParentId);

        MaterialType updated = toEntity(form, newLevel, sortOrder, majorCategory);
        updated.setId(id);
        updated.setWarehouseManaged(Boolean.TRUE.equals(existing.getWarehouseManaged()));
        updated.setUniqueCode(existing.getUniqueCode() == null || existing.getUniqueCode());
        updated.setAttr1(nullToEmpty(existing.getAttr1()));
        updated.setAttr2(nullToEmpty(existing.getAttr2()));
        updated.setAttr3(nullToEmpty(existing.getAttr3()));
        updated.setAttr4(nullToEmpty(existing.getAttr4()));
        updated.setAttr5(nullToEmpty(existing.getAttr5()));
        updated.setAttr6(nullToEmpty(existing.getAttr6()));
        updated.setAttr7(nullToEmpty(existing.getAttr7()));
        updated.setAttr8(nullToEmpty(existing.getAttr8()));
        updated.setAttr9(nullToEmpty(existing.getAttr9()));
        updated.setAttr10(nullToEmpty(existing.getAttr10()));
        updated.setItemAttr1(nullToEmpty(existing.getItemAttr1()));
        updated.setItemAttr2(nullToEmpty(existing.getItemAttr2()));
        updated.setItemAttr3(nullToEmpty(existing.getItemAttr3()));
        updated.setItemAttr4(nullToEmpty(existing.getItemAttr4()));
        try {
            requireExisting(mapper.updateById(updated));
        } catch (DuplicateKeyException ex) {
            throw new BizException("物料种类代码已存在");
        }

        int levelDelta = newLevel - existing.getLevel();
        if (levelDelta != 0) {
            updateDescendantLevels(ctx, id, levelDelta);
        }
        if (!Objects.equals(existing.getMajorCategory(), majorCategory)) {
            updateDescendantMajorCategory(ctx, id, majorCategory);
        }
        if (materialSearchService != null) {
            materialSearchService.syncByMaterialTypeAfterCommit(id);
        }
    }

    @Transactional
    public void reorder(Long parentId, List<Long> orderedIds) {
        if (orderedIds == null || orderedIds.isEmpty()) {
            throw new BizException("排序列表不能为空");
        }
        Set<Long> uniqueIds = new HashSet<>(orderedIds);
        if (uniqueIds.size() != orderedIds.size()) {
            throw new BizException("排序列表包含重复记录");
        }

        List<MaterialType> siblings = loadSiblings(parentId);
        Map<Long, MaterialType> siblingById = new LinkedHashMap<>();
        for (MaterialType sibling : siblings) {
            siblingById.put(sibling.getId(), sibling);
        }
        for (Long id : orderedIds) {
            if (!siblingById.containsKey(id)) {
                throw new BizException("仅支持在同一层级下拖动排序");
            }
        }

        List<Long> finalOrder = new ArrayList<>(orderedIds);
        for (MaterialType sibling : siblings) {
            if (!uniqueIds.contains(sibling.getId())) {
                finalOrder.add(sibling.getId());
            }
        }

        int seq = 1;
        for (Long id : finalOrder) {
            mapper.update(Wrappers.<MaterialType>update()
                    .eq("id", id)
                    .set("sort_order", seq++));
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<MaterialType>lambdaUpdate()
                .eq(MaterialType::getId, id)
                .set(MaterialType::getDisabled, disabled)));
    }

    @Transactional
    public void delete(long id) {
        Long childCount = mapper.selectCount(Wrappers.<MaterialType>lambdaQuery()
                .eq(MaterialType::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BizException("该物料种类下存在子分类，请先删除或移出子分类");
        }
        requireExisting(mapper.deleteById(id));
    }

    public String export(MaterialTypeFilter filter) {
        List<MaterialTypeNode> flat = flattenMatched(tree(filter).records());
        StringBuilder csv = new StringBuilder(
                "\uFEFF层级,上级代码,分类路径,大类,代码,物料编号开头,名称,英文/简称,禁止,最后修改日期\r\n");
        for (MaterialTypeNode row : flat) {
            csv.append(csvCell(levelLabel(row.level()))).append(',')
                    .append(csvCell(nullToEmpty(row.parentCode()))).append(',')
                    .append(csvCell(nullToEmpty(row.pathName()))).append(',')
                    .append(csvCell(majorCategoryLabel(row.majorCategory()))).append(',')
                    .append(csvCell(row.code())).append(',')
                    .append(csvCell(nullToEmpty(row.codePrefix()))).append(',')
                    .append(csvCell(row.name())).append(',')
                    .append(csvCell(nullToEmpty(row.name2()))).append(',')
                    .append(Boolean.TRUE.equals(row.disabled()) ? "是" : "否").append(',')
                    .append(row.updatedAt() == null ? "" : row.updatedAt().format(CSV_DATE_FORMAT))
                    .append("\r\n");
        }
        return csv.toString();
    }

    public byte[] exportWorkbook(MaterialTypeFilter filter) throws IOException {
        List<MaterialTypeNode> flat = flattenMatched(tree(filter).records());
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("物料种类");
            String[] headers = {
                    "层级", "上级代码", "分类路径", "大类", "代码", "物料编号开头", "名称", "英文/简称", "禁止", "最后修改日期"
            };
            Row header = sheet.createRow(0);
            for (int col = 0; col < headers.length; col++) {
                header.createCell(col).setCellValue(headers[col]);
            }
            sheet.setColumnWidth(0, 12 * 256);
            sheet.setColumnWidth(1, 14 * 256);
            sheet.setColumnWidth(2, 28 * 256);
            sheet.setColumnWidth(3, 12 * 256);
            sheet.setColumnWidth(4, 14 * 256);
            sheet.setColumnWidth(5, 16 * 256);
            sheet.setColumnWidth(6, 20 * 256);
            sheet.setColumnWidth(7, 18 * 256);
            sheet.setColumnWidth(8, 10 * 256);
            sheet.setColumnWidth(9, 22 * 256);

            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));

            int rowIndex = 1;
            for (MaterialTypeNode node : flat) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(levelLabel(node.level()));
                row.createCell(1).setCellValue(nullToEmpty(node.parentCode()));
                row.createCell(2).setCellValue(nullToEmpty(node.pathName()));
                row.createCell(3).setCellValue(majorCategoryLabel(node.majorCategory()));
                row.createCell(4).setCellValue(node.code());
                row.createCell(5).setCellValue(nullToEmpty(node.codePrefix()));
                row.createCell(6).setCellValue(node.name());
                row.createCell(7).setCellValue(nullToEmpty(node.name2()));
                row.createCell(8).setCellValue(Boolean.TRUE.equals(node.disabled()) ? "是" : "否");
                var dateCell = row.createCell(9);
                if (node.updatedAt() != null) {
                    dateCell.setCellValue(node.updatedAt());
                    dateCell.setCellStyle(dateStyle);
                }
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private List<MaterialType> loadAllOrdered() {
        return mapper.selectList(Wrappers.<MaterialType>lambdaQuery()
                .orderByAsc(MaterialType::getLevel)
                .orderByAsc(MaterialType::getSortOrder)
                .orderByAsc(MaterialType::getCode)
                .orderByAsc(MaterialType::getId));
    }

    private MaterialType resolveParent(Long parentId) {
        if (parentId == null) {
            return null;
        }
        MaterialType parent = mapper.selectById(parentId);
        if (parent == null) {
            throw new BizException("上级物料种类不存在");
        }
        if (parent.getLevel() >= MAX_LEVEL) {
            throw new BizException("物料种类最多支持两级分类，二级分类下不可继续添加子分类");
        }
        return parent;
    }

    private List<MaterialType> loadSiblings(Long parentId) {
        var wrapper = Wrappers.<MaterialType>query()
                .orderByAsc("sort_order")
                .orderByAsc("code")
                .orderByAsc("id");
        if (parentId == null) {
            wrapper.isNull("parent_id");
        } else {
            wrapper.eq("parent_id", parentId);
        }
        return mapper.selectList(wrapper);
    }

    private int nextSortOrder(Long parentId) {
        int maxOrder = 0;
        for (MaterialType sibling : loadSiblings(parentId)) {
            if (sibling.getSortOrder() != null && sibling.getSortOrder() > maxOrder) {
                maxOrder = sibling.getSortOrder();
            }
        }
        return maxOrder + 1;
    }

    private void updateDescendantLevels(TreeContext ctx, Long parentId, int delta) {
        for (MaterialType child : ctx.childrenByParent.getOrDefault(parentId, List.of())) {
            mapper.update(Wrappers.<MaterialType>lambdaUpdate()
                    .eq(MaterialType::getId, child.getId())
                    .set(MaterialType::getLevel, child.getLevel() + delta));
            updateDescendantLevels(ctx, child.getId(), delta);
        }
    }

    private void updateDescendantMajorCategory(TreeContext ctx, Long parentId, String majorCategory) {
        for (MaterialType child : ctx.childrenByParent.getOrDefault(parentId, List.of())) {
            mapper.update(Wrappers.<MaterialType>lambdaUpdate()
                    .eq(MaterialType::getId, child.getId())
                    .set(MaterialType::getMajorCategory, majorCategory));
            updateDescendantMajorCategory(ctx, child.getId(), majorCategory);
        }
    }

    private static boolean isDescendant(TreeContext ctx, Long ancestorId, Long candidateId) {
        Long cursor = candidateId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null && visited.add(cursor)) {
            MaterialType current = ctx.byId.get(cursor);
            if (current == null) {
                return false;
            }
            if (Objects.equals(current.getParentId(), ancestorId)) {
                return true;
            }
            cursor = current.getParentId();
        }
        return false;
    }

    private static int subtreeHeight(TreeContext ctx, Long nodeId) {
        int maxChildHeight = 0;
        for (MaterialType child : ctx.childrenByParent.getOrDefault(nodeId, List.of())) {
            maxChildHeight = Math.max(maxChildHeight, 1 + subtreeHeight(ctx, child.getId()));
        }
        return maxChildHeight;
    }

    private static List<MaterialTypeNode> buildTree(TreeContext ctx, Long parentId,
                                                    Set<Long> visibleIds, Set<Long> matchedIds) {
        List<MaterialType> children = ctx.childrenByParent.getOrDefault(parentId, List.of());
        List<MaterialTypeNode> nodes = new ArrayList<>();
        for (MaterialType row : children) {
            if (!visibleIds.contains(row.getId())) {
                continue;
            }
            MaterialType parent = row.getParentId() == null ? null : ctx.byId.get(row.getParentId());
            List<MaterialTypeNode> childNodes = buildTree(ctx, row.getId(), visibleIds, matchedIds);
            nodes.add(new MaterialTypeNode(
                    row.getId(),
                    row.getParentId(),
                    parent == null ? "" : parent.getCode(),
                    parent == null ? "" : parent.getName(),
                    ctx.pathName(row.getId()),
                    row.getLevel(),
                    row.getSortOrder(),
                    row.getCode(),
                    nullToEmpty(row.getCodePrefix()),
                    row.getName(),
                    nullToEmpty(row.getName2()),
                    nullToEmpty(row.getMajorCategory()),
                    nullToEmpty(row.getAttr1()),
                    nullToEmpty(row.getAttr2()),
                    nullToEmpty(row.getAttr3()),
                    nullToEmpty(row.getAttr4()),
                    nullToEmpty(row.getAttr5()),
                    nullToEmpty(row.getAttr6()),
                    nullToEmpty(row.getAttr7()),
                    nullToEmpty(row.getAttr8()),
                    nullToEmpty(row.getAttr9()),
                    nullToEmpty(row.getAttr10()),
                    Boolean.TRUE.equals(row.getWarehouseManaged()),
                    Boolean.TRUE.equals(row.getUniqueCode()),
                    nullToEmpty(row.getItemAttr1()),
                    nullToEmpty(row.getItemAttr2()),
                    nullToEmpty(row.getItemAttr3()),
                    nullToEmpty(row.getItemAttr4()),
                    Boolean.TRUE.equals(row.getDisabled()),
                    row.getUpdatedAt(),
                    matchedIds.contains(row.getId()),
                    childNodes
            ));
        }
        return nodes;
    }

    private static List<MaterialTypeNode> flattenMatched(List<MaterialTypeNode> nodes) {
        List<MaterialTypeNode> result = new ArrayList<>();
        for (MaterialTypeNode node : nodes) {
            if (node.matched()) {
                result.add(node);
            }
            if (node.children() != null && !node.children().isEmpty()) {
                result.addAll(flattenMatched(node.children()));
            }
        }
        return result;
    }

    private static boolean hasFilter(MaterialTypeFilter filter) {
        if (filter == null) {
            return false;
        }
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        String majorCategory = filter.majorCategory() == null ? "" : filter.majorCategory().strip();
        return !keyword.isEmpty() || filter.level() != null || !majorCategory.isEmpty() || filter.disabled() != null;
    }

    private static boolean matches(MaterialType row, MaterialTypeFilter filter) {
        if (filter.level() != null && !Objects.equals(row.getLevel(), filter.level())) {
            return false;
        }
        if (filter.disabled() != null && !Objects.equals(Boolean.TRUE.equals(row.getDisabled()), filter.disabled())) {
            return false;
        }
        String majorCategory = filter.majorCategory() == null ? "" : filter.majorCategory().strip();
        if (!majorCategory.isEmpty() && !majorCategory.equalsIgnoreCase(nullToEmpty(row.getMajorCategory()))) {
            return false;
        }
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip().toLowerCase(Locale.ROOT);
        if (!keyword.isEmpty()) {
            return containsIgnoreCase(row.getCode(), keyword)
                    || containsIgnoreCase(row.getCodePrefix(), keyword)
                    || containsIgnoreCase(row.getName(), keyword)
                    || containsIgnoreCase(row.getName2(), keyword)
                    || containsIgnoreCase(row.getMajorCategory(), keyword)
                    || containsIgnoreCase(row.getAttr1(), keyword)
                    || containsIgnoreCase(row.getAttr2(), keyword)
                    || containsIgnoreCase(row.getAttr3(), keyword)
                    || containsIgnoreCase(row.getAttr4(), keyword)
                    || containsIgnoreCase(row.getAttr5(), keyword)
                    || containsIgnoreCase(row.getAttr6(), keyword)
                    || containsIgnoreCase(row.getAttr7(), keyword)
                    || containsIgnoreCase(row.getAttr8(), keyword)
                    || containsIgnoreCase(row.getAttr9(), keyword)
                    || containsIgnoreCase(row.getAttr10(), keyword)
                    || containsIgnoreCase(row.getItemAttr1(), keyword)
                    || containsIgnoreCase(row.getItemAttr2(), keyword)
                    || containsIgnoreCase(row.getItemAttr3(), keyword)
                    || containsIgnoreCase(row.getItemAttr4(), keyword);
        }
        return true;
    }

    private static boolean containsIgnoreCase(String field, String lowerKeyword) {
        return field != null && !field.isEmpty() && field.toLowerCase(Locale.ROOT).contains(lowerKeyword);
    }

    private static MaterialType toEntity(MaterialTypeForm form, int level, int sortOrder, String majorCategory) {
        MaterialType row = new MaterialType();
        row.setParentId(form.parentId());
        row.setLevel(level);
        row.setSortOrder(sortOrder);
        row.setCode(form.code());
        row.setCodePrefix(form.codePrefix());
        row.setName(form.name());
        row.setName2(form.name2());
        row.setMajorCategory(majorCategory);
        row.setAttr1("");
        row.setAttr2("");
        row.setAttr3("");
        row.setAttr4("");
        row.setAttr5("");
        row.setAttr6("");
        row.setAttr7("");
        row.setAttr8("");
        row.setAttr9("");
        row.setAttr10("");
        row.setWarehouseManaged(false);
        row.setUniqueCode(true);
        row.setItemAttr1("");
        row.setItemAttr2("");
        row.setItemAttr3("");
        row.setItemAttr4("");
        row.setDisabled(Boolean.TRUE.equals(form.disabled()));
        return row;
    }

    private static String normalizeMajorCategory(String value) {
        return "01".equals(value) ? "01" : "02";
    }

    private static String majorCategoryLabel(String code) {
        if ("01".equals(code)) {
            return "面料";
        }
        if ("02".equals(code)) {
            return "辅料";
        }
        return nullToEmpty(code);
    }

    private static String levelLabel(Integer level) {
        if (level == null) {
            return "";
        }
        return switch (level) {
            case 1 -> "一级分类";
            case 2 -> "二级细分";
            default -> level + "级";
        };
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    private static final class TreeContext {
        final Map<Long, MaterialType> byId;
        final Map<Long, List<MaterialType>> childrenByParent;
        private final Map<Long, String> pathCache = new HashMap<>();

        private TreeContext(Map<Long, MaterialType> byId, Map<Long, List<MaterialType>> childrenByParent) {
            this.byId = byId;
            this.childrenByParent = childrenByParent;
        }

        static TreeContext from(List<MaterialType> rows) {
            Map<Long, MaterialType> byId = new LinkedHashMap<>();
            Map<Long, List<MaterialType>> childrenByParent = new HashMap<>();
            for (MaterialType row : rows) {
                byId.put(row.getId(), row);
                childrenByParent.computeIfAbsent(row.getParentId(), k -> new ArrayList<>()).add(row);
            }
            return new TreeContext(byId, childrenByParent);
        }

        String pathName(Long id) {
            return pathCache.computeIfAbsent(id, key -> {
                List<String> parts = new ArrayList<>();
                Long cursor = key;
                Set<Long> visited = new HashSet<>();
                while (cursor != null && visited.add(cursor)) {
                    MaterialType current = byId.get(cursor);
                    if (current == null) {
                        break;
                    }
                    parts.add(0, current.getName());
                    cursor = current.getParentId();
                }
                return String.join(" / ", parts);
            });
        }
    }
}
