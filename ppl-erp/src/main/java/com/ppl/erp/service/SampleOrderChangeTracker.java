package com.ppl.erp.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.entity.SampleOrder;
import com.ppl.erp.vo.SampleOrderChangeItemVO;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

final class SampleOrderChangeTracker {

    static final String ACTION_CREATE = "CREATE";
    static final String ACTION_SAVE_DRAFT = "SAVE_DRAFT";
    static final String ACTION_PROMOTE = "PROMOTE";
    static final String ACTION_UPDATE = "UPDATE";
    static final String ACTION_UPDATE_DRAFT = "UPDATE_DRAFT";

    private static final String SECTION_HEADER = "主表";
    private static final String SECTION_STYLE = "款式";
    private static final String SECTION_BOM = "物料单";
    private static final String SECTION_IMAGE = "图片";
    private static final String SECTION_INSTRUCTION = "生产指令";

    private static final String CHANGE_ADD = "ADD";
    private static final String CHANGE_UPDATE = "UPDATE";
    private static final String CHANGE_REMOVE = "REMOVE";

    private static final int MAX_TEXT_PREVIEW = 120;
    private static final int MAX_SUMMARY_LENGTH = 480;
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private static final Map<String, String> INSTRUCTION_LABELS = Map.ofEntries(
            Map.entry("inst-customer", "客人要求"),
            Map.entry("inst-wash", "水洗要求"),
            Map.entry("inst-dye", "染色要求"),
            Map.entry("inst-embroidery", "绣花要求"),
            Map.entry("inst-quilting-cotton", "绗棉要求"),
            Map.entry("inst-printing", "印花要求"),
            Map.entry("inst-cutting", "裁剪指示"),
            Map.entry("inst-finishing", "后道指示"),
            Map.entry("inst-thread", "用线指示"),
            Map.entry("inst-ironing", "整烫指示"),
            Map.entry("inst-sewing", "缝制工艺指示"),
            Map.entry("inst-packing", "包装要求"),
            Map.entry("inst-carton", "装箱要求"),
            Map.entry("inst-quilting", "绗缝要求"),
            Map.entry("inst-gst", "GST说明"),
            Map.entry("inst-pre-prod", "预生产业务确认单"),
            Map.entry("inst-fabric-qc", "面料检品综合结论")
    );

    private static final List<FieldSpec> STYLE_TEXT_FIELDS = List.of(
            new FieldSpec("styleNo", "款号"),
            new FieldSpec("orderGroup", "订单组"),
            new FieldSpec("customerStyleNo", "客户款号"),
            new FieldSpec("garmentType", "成衣类型"),
            new FieldSpec("description", "描述"),
            new FieldSpec("detailDescription", "详细描述"),
            new FieldSpec("sewingGst", "车缝 GST"),
            new FieldSpec("finishingGst", "后道 GST"),
            new FieldSpec("workTimeRemark", "工时备注"),
            new FieldSpec("technician", "工艺员"),
            new FieldSpec("quantityUnit", "数量单位")
    );

    private static final List<FieldSpec> BOM_TEXT_FIELDS = List.of(
            new FieldSpec("materialType", "物料种类"),
            new FieldSpec("itemNo", "货号"),
            new FieldSpec("materialNo", "物料编号"),
            new FieldSpec("description", "描述"),
            new FieldSpec("detailDescription", "详细描述"),
            new FieldSpec("position", "部位"),
            new FieldSpec("usage", "用途"),
            new FieldSpec("colorGroup", "颜色组"),
            new FieldSpec("materialColor", "物料颜色"),
            new FieldSpec("materialSize", "物料尺码"),
            new FieldSpec("consumption", "单耗"),
            new FieldSpec("consumptionUnit", "用量单位"),
            new FieldSpec("garmentQty", "件数"),
            new FieldSpec("wastagePct", "损耗%"),
            new FieldSpec("purchaseUnit", "采购单位"),
            new FieldSpec("conversionRate", "换算率"),
            new FieldSpec("conversionOp", "换算方式"),
            new FieldSpec("buyer", "采购员"),
            new FieldSpec("supplier", "供应商编号"),
            new FieldSpec("supplierName", "供应商名称"),
            new FieldSpec("suggestedCurrency", "建议币种"),
            new FieldSpec("suggestedPrice", "建议单价"),
            new FieldSpec("priceUnit", "单价单位"),
            new FieldSpec("remark", "备注"),
            new FieldSpec("zipperSpec", "拉链规格"),
            new FieldSpec("zipperSliderModel", "拉头型号"),
            new FieldSpec("zipperOpenCloseType", "拉链开闭"),
            new FieldSpec("zipperOpenWay", "单双开"),
            new FieldSpec("zipperInsertDirection", "插销方向")
    );

    private final ObjectMapper objectMapper;

    SampleOrderChangeTracker(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    static SampleOrder copySnapshot(SampleOrder source) {
        SampleOrder copy = new SampleOrder();
        copy.setId(source.getId());
        copy.setSampleOrderNo(source.getSampleOrderNo());
        copy.setGroupName(source.getGroupName());
        copy.setOrderDate(source.getOrderDate());
        copy.setSeason(source.getSeason());
        copy.setCode(source.getCode());
        copy.setStyleName(source.getStyleName());
        copy.setCustomer(source.getCustomer());
        copy.setAgent(source.getAgent());
        copy.setFactory(source.getFactory());
        copy.setSampleType(source.getSampleType());
        copy.setDeliveryDate(source.getDeliveryDate());
        copy.setMerchandiser(source.getMerchandiser());
        copy.setPatternMaker(source.getPatternMaker());
        copy.setCurrency(source.getCurrency());
        copy.setExchangeRate(source.getExchangeRate());
        copy.setPatternFinishDate(source.getPatternFinishDate());
        copy.setSampleFinishDate(source.getSampleFinishDate());
        copy.setRoundNo(source.getRoundNo());
        copy.setWorkSeconds(source.getWorkSeconds());
        copy.setGst(source.getGst());
        copy.setLaborPrice(source.getLaborPrice());
        copy.setStyleNo(source.getStyleNo());
        copy.setStyleJson(source.getStyleJson());
        copy.setBomItemsJson(source.getBomItemsJson());
        copy.setImagesJson(source.getImagesJson());
        copy.setInstructionsJson(source.getInstructionsJson());
        copy.setOrderStatus(source.getOrderStatus());
        copy.setStatusDate(source.getStatusDate());
        copy.setStatusRemark(source.getStatusRemark());
        copy.setVersion(source.getVersion());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static String actionLabelOf(String action) {
        return switch (action) {
            case ACTION_CREATE -> "新建保存";
            case ACTION_SAVE_DRAFT -> "新建暂存";
            case ACTION_PROMOTE -> "暂存转正式";
            case ACTION_UPDATE_DRAFT -> "暂存更新";
            default -> "修改保存";
        };
    }

    List<SampleOrderChangeItemVO> buildCreateChanges(SampleOrder created) {
        List<SampleOrderChangeItemVO> changes = new ArrayList<>();
        addIfPresent(changes, SECTION_HEADER, "样板单号", created.getSampleOrderNo());
        addIfPresent(changes, SECTION_HEADER, "单据状态", created.getOrderStatus());
        addIfPresent(changes, SECTION_HEADER, "组别", created.getGroupName());
        addIfPresent(changes, SECTION_HEADER, "季节", created.getSeason());
        addIfPresent(changes, SECTION_HEADER, "订单日期", created.getOrderDate());
        addIfPresent(changes, SECTION_HEADER, "式样", created.getStyleName());
        addIfPresent(changes, SECTION_HEADER, "客户", created.getCustomer());
        addIfPresent(changes, SECTION_HEADER, "厂商", created.getFactory());
        addIfPresent(changes, SECTION_HEADER, "样板类型", created.getSampleType());
        addIfPresent(changes, SECTION_HEADER, "交付日期", created.getDeliveryDate());
        addIfPresent(changes, SECTION_HEADER, "外销员", created.getMerchandiser());
        addIfPresent(changes, SECTION_STYLE, "款号", created.getStyleNo());

        JsonNode bom = readTree(created.getBomItemsJson());
        if (bom != null && bom.isArray() && !bom.isEmpty()) {
            changes.add(new SampleOrderChangeItemVO(SECTION_BOM, "初始物料", CHANGE_ADD, "", bom.size() + " 项"));
        }
        JsonNode images = readTree(created.getImagesJson());
        if (images != null && images.isArray() && !images.isEmpty()) {
            changes.add(new SampleOrderChangeItemVO(SECTION_IMAGE, "初始图片", CHANGE_ADD, "", images.size() + " 张"));
        }
        JsonNode instructions = readTree(created.getInstructionsJson());
        if (instructions != null && instructions.isObject()) {
            int filledCount = 0;
            for (var entry : instructions.properties()) {
                if (!extractPlainText(entry.getValue().asText("")).isEmpty()) {
                    filledCount++;
                }
            }
            if (filledCount > 0) {
                changes.add(new SampleOrderChangeItemVO(SECTION_INSTRUCTION, "初始生产指令", CHANGE_ADD, "", filledCount + " 项"));
            }
        }
        return changes;
    }

    List<SampleOrderChangeItemVO> diff(SampleOrder before, SampleOrder after) {
        List<SampleOrderChangeItemVO> changes = new ArrayList<>();
        diffHeader(before, after, changes);
        diffStyle(readTree(before.getStyleJson()), readTree(after.getStyleJson()), changes);
        diffBomItems(readTree(before.getBomItemsJson()), readTree(after.getBomItemsJson()), changes);
        diffImages(readTree(before.getImagesJson()), readTree(after.getImagesJson()), changes);
        diffInstructions(readTree(before.getInstructionsJson()), readTree(after.getInstructionsJson()), changes);
        return changes;
    }

    String buildSummary(String action, SampleOrder after, List<SampleOrderChangeItemVO> changes) {
        String orderNo = norm(after.getSampleOrderNo());
        if (ACTION_CREATE.equals(action)) {
            return orderNo.isEmpty() ? "新建样板单" : "新建样板单 " + orderNo;
        }
        if (ACTION_SAVE_DRAFT.equals(action)) {
            return "新建暂存样板单";
        }
        if (ACTION_PROMOTE.equals(action)) {
            String base = orderNo.isEmpty() ? "暂存单转为正式样板单" : "暂存单转为正式样板单 " + orderNo;
            if (changes.size() > 2) {
                return truncate(base + "，共变更 " + changes.size() + " 项", MAX_SUMMARY_LENGTH);
            }
            return base;
        }
        if (changes.isEmpty()) {
            return "保存样板单";
        }
        List<String> labels = new ArrayList<>();
        int limit = Math.min(4, changes.size());
        for (int i = 0; i < limit; i++) {
            SampleOrderChangeItemVO item = changes.get(i);
            labels.add(item.section() + "·" + item.field());
        }
        String joined = String.join("、", labels);
        String suffix = changes.size() > limit ? " 等" : "";
        String prefix = ACTION_UPDATE_DRAFT.equals(action) ? "暂存更新了 " : "修改了 ";
        return truncate(prefix + changes.size() + " 项：" + joined + suffix, MAX_SUMMARY_LENGTH);
    }

    private void diffHeader(SampleOrder before, SampleOrder after, List<SampleOrderChangeItemVO> changes) {
        compareText(changes, SECTION_HEADER, "样板单号", before.getSampleOrderNo(), after.getSampleOrderNo());
        compareText(changes, SECTION_HEADER, "组别", before.getGroupName(), after.getGroupName());
        compareText(changes, SECTION_HEADER, "订单日期", before.getOrderDate(), after.getOrderDate());
        compareText(changes, SECTION_HEADER, "季节", before.getSeason(), after.getSeason());
        compareText(changes, SECTION_HEADER, "编号", before.getCode(), after.getCode());
        compareText(changes, SECTION_HEADER, "式样", before.getStyleName(), after.getStyleName());
        compareText(changes, SECTION_HEADER, "客户", before.getCustomer(), after.getCustomer());
        compareText(changes, SECTION_HEADER, "代理商", before.getAgent(), after.getAgent());
        compareText(changes, SECTION_HEADER, "厂商", before.getFactory(), after.getFactory());
        compareText(changes, SECTION_HEADER, "样板类型", before.getSampleType(), after.getSampleType());
        compareText(changes, SECTION_HEADER, "交付日期", before.getDeliveryDate(), after.getDeliveryDate());
        compareText(changes, SECTION_HEADER, "外销员", before.getMerchandiser(), after.getMerchandiser());
        compareText(changes, SECTION_HEADER, "版师", before.getPatternMaker(), after.getPatternMaker());
        compareText(changes, SECTION_HEADER, "货币", before.getCurrency(), after.getCurrency());
        compareText(changes, SECTION_HEADER, "汇率", before.getExchangeRate(), after.getExchangeRate());
        compareText(changes, SECTION_HEADER, "制版完成日期", before.getPatternFinishDate(), after.getPatternFinishDate());
        compareText(changes, SECTION_HEADER, "样衣完成日期", before.getSampleFinishDate(), after.getSampleFinishDate());
        compareText(changes, SECTION_HEADER, "轮次", before.getRoundNo(), after.getRoundNo());
        compareText(changes, SECTION_HEADER, "工时(秒)", before.getWorkSeconds(), after.getWorkSeconds());
        compareText(changes, SECTION_HEADER, "GST", before.getGst(), after.getGst());
        compareText(changes, SECTION_HEADER, "工价", before.getLaborPrice(), after.getLaborPrice());
        compareText(changes, SECTION_HEADER, "单据状态", before.getOrderStatus(), after.getOrderStatus());
        compareText(changes, SECTION_HEADER, "状态日期", before.getStatusDate(), after.getStatusDate());
        compareText(changes, SECTION_HEADER, "状态备注", before.getStatusRemark(), after.getStatusRemark());
    }

    private void diffStyle(JsonNode before, JsonNode after, List<SampleOrderChangeItemVO> changes) {
        if ((before == null || before.isNull()) && (after == null || after.isNull())) {
            return;
        }
        for (FieldSpec field : STYLE_TEXT_FIELDS) {
            compareText(changes, SECTION_STYLE, field.label(), textField(before, field.key()), textField(after, field.key()));
        }

        String beforeColors = formatStyleColors(before);
        String afterColors = formatStyleColors(after);
        compareText(changes, SECTION_STYLE, "颜色列表", beforeColors, afterColors);

        String beforeSizes = formatStyleSizes(before);
        String afterSizes = formatStyleSizes(after);
        compareText(changes, SECTION_STYLE, "尺码列表", beforeSizes, afterSizes);

        Map<String, String> beforeQty = extractQuantities(before);
        Map<String, String> afterQty = extractQuantities(after);
        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(beforeQty.keySet());
        allKeys.addAll(afterQty.keySet());
        for (String key : allKeys) {
            compareText(changes, SECTION_STYLE, "数量 [" + key + "]", beforeQty.getOrDefault(key, ""), afterQty.getOrDefault(key, ""));
        }
    }

    private void diffBomItems(JsonNode before, JsonNode after, List<SampleOrderChangeItemVO> changes) {
        Map<String, JsonNode> beforeMap = indexArrayByKey(before, "id");
        Map<String, JsonNode> afterMap = indexArrayByKey(after, "id");

        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(beforeMap.keySet());
        allKeys.addAll(afterMap.keySet());

        for (String key : allKeys) {
            JsonNode oldItem = beforeMap.get(key);
            JsonNode newItem = afterMap.get(key);
            if (oldItem == null && newItem != null) {
                changes.add(new SampleOrderChangeItemVO(
                        SECTION_BOM,
                        "新增" + formatBomLabel(newItem),
                        CHANGE_ADD,
                        "",
                        summarizeBomItem(newItem)
                ));
            } else if (oldItem != null && newItem == null) {
                changes.add(new SampleOrderChangeItemVO(
                        SECTION_BOM,
                        "删除" + formatBomLabel(oldItem),
                        CHANGE_REMOVE,
                        summarizeBomItem(oldItem),
                        ""
                ));
            } else if (oldItem != null) {
                String label = formatBomLabel(newItem);
                for (FieldSpec field : BOM_TEXT_FIELDS) {
                    compareText(
                            changes,
                            SECTION_BOM,
                            label + " · " + field.label(),
                            textField(oldItem, field.key()),
                            textField(newItem, field.key())
                    );
                }
                compareBoolean(
                        changes,
                        SECTION_BOM,
                        label + " · 尺码变化",
                        boolField(oldItem, "sizeVariation"),
                        boolField(newItem, "sizeVariation")
                );
                compareText(
                        changes,
                        SECTION_BOM,
                        label + " · 颜色组配色",
                        formatBomColorMappings(oldItem.path("colorGroupMappings")),
                        formatBomColorMappings(newItem.path("colorGroupMappings"))
                );
                compareText(
                        changes,
                        SECTION_BOM,
                        label + " · 尺码明细",
                        formatBomSizes(oldItem.path("materialSizes")),
                        formatBomSizes(newItem.path("materialSizes"))
                );
                compareText(
                        changes,
                        SECTION_BOM,
                        label + " · 拉链配色",
                        formatZipperColorMappings(oldItem.path("zipperColorMappings")),
                        formatZipperColorMappings(newItem.path("zipperColorMappings"))
                );
            }
        }
    }

    private void diffImages(JsonNode before, JsonNode after, List<SampleOrderChangeItemVO> changes) {
        Map<String, JsonNode> beforeMap = indexArrayByKey(before, "id", "objectKey");
        Map<String, JsonNode> afterMap = indexArrayByKey(after, "id", "objectKey");

        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(beforeMap.keySet());
        allKeys.addAll(afterMap.keySet());

        for (String key : allKeys) {
            JsonNode oldImg = beforeMap.get(key);
            JsonNode newImg = afterMap.get(key);
            if (oldImg == null && newImg != null) {
                changes.add(new SampleOrderChangeItemVO(
                        SECTION_IMAGE,
                        "新增图片",
                        CHANGE_ADD,
                        "",
                        formatImageLabel(newImg)
                ));
            } else if (oldImg != null && newImg == null) {
                changes.add(new SampleOrderChangeItemVO(
                        SECTION_IMAGE,
                        "删除图片",
                        CHANGE_REMOVE,
                        formatImageLabel(oldImg),
                        ""
                ));
            } else if (oldImg != null) {
                String label = formatImageLabel(newImg);
                compareBoolean(changes, SECTION_IMAGE, label + " · 默认图", boolField(oldImg, "isDefault"), boolField(newImg, "isDefault"));
                compareText(changes, SECTION_IMAGE, label + " · 名称", textField(oldImg, "name"), textField(newImg, "name"));
                compareText(changes, SECTION_IMAGE, label + " · 图片类型", textField(oldImg, "imageType"), textField(newImg, "imageType"));
                compareText(changes, SECTION_IMAGE, label + " · 备注", textField(oldImg, "remark"), textField(newImg, "remark"));
                compareText(changes, SECTION_IMAGE, label + " · 说明", textField(oldImg, "description"), textField(newImg, "description"));
            }
        }
    }

    private void diffInstructions(JsonNode before, JsonNode after, List<SampleOrderChangeItemVO> changes) {
        Set<String> keys = new LinkedHashSet<>();
        if (before != null && before.isObject()) {
            before.fieldNames().forEachRemaining(keys::add);
        }
        if (after != null && after.isObject()) {
            after.fieldNames().forEachRemaining(keys::add);
        }
        for (String key : keys) {
            String oldRaw = before != null && before.isObject() ? norm(before.path(key).asText("")) : "";
            String newRaw = after != null && after.isObject() ? norm(after.path(key).asText("")) : "";
            if (Objects.equals(oldRaw, newRaw)) {
                continue;
            }
            String oldText = truncate(extractPlainText(oldRaw), MAX_TEXT_PREVIEW);
            String newText = truncate(extractPlainText(newRaw), MAX_TEXT_PREVIEW);
            if (oldText.isEmpty() && newText.isEmpty()) {
                continue;
            }
            String label = INSTRUCTION_LABELS.getOrDefault(key, key);
            String changeType = oldText.isEmpty() ? CHANGE_ADD : (newText.isEmpty() ? CHANGE_REMOVE : CHANGE_UPDATE);
            changes.add(new SampleOrderChangeItemVO(SECTION_INSTRUCTION, label, changeType, oldText, newText));
        }
    }

    private static void addIfPresent(List<SampleOrderChangeItemVO> changes, String section, String field, String value) {
        String normalized = norm(value);
        if (!normalized.isEmpty()) {
            changes.add(new SampleOrderChangeItemVO(section, field, CHANGE_ADD, "", truncate(normalized, MAX_TEXT_PREVIEW)));
        }
    }

    private static void compareText(
            List<SampleOrderChangeItemVO> changes,
            String section,
            String field,
            String oldVal,
            String newVal
    ) {
        String before = norm(oldVal);
        String after = norm(newVal);
        if (Objects.equals(before, after)) {
            return;
        }
        String changeType = before.isEmpty() ? CHANGE_ADD : (after.isEmpty() ? CHANGE_REMOVE : CHANGE_UPDATE);
        changes.add(new SampleOrderChangeItemVO(
                section,
                field,
                changeType,
                truncate(before, MAX_TEXT_PREVIEW),
                truncate(after, MAX_TEXT_PREVIEW)
        ));
    }

    private static void compareBoolean(
            List<SampleOrderChangeItemVO> changes,
            String section,
            String field,
            boolean oldVal,
            boolean newVal
    ) {
        if (oldVal == newVal) {
            return;
        }
        changes.add(new SampleOrderChangeItemVO(
                section,
                field,
                CHANGE_UPDATE,
                oldVal ? "是" : "否",
                newVal ? "是" : "否"
        ));
    }

    private static Map<String, JsonNode> indexArrayByKey(JsonNode arrayNode, String... keyFields) {
        Map<String, JsonNode> result = new LinkedHashMap<>();
        if (arrayNode == null || !arrayNode.isArray()) {
            return result;
        }
        int idx = 0;
        for (JsonNode item : arrayNode) {
            if (item == null || !item.isObject()) {
                idx++;
                continue;
            }
            String key = "";
            for (String field : keyFields) {
                key = textField(item, field);
                if (!key.isEmpty()) {
                    break;
                }
            }
            if (key.isEmpty()) {
                key = "idx-" + idx;
            }
            result.put(key, item);
            idx++;
        }
        return result;
    }

    private static String formatStyleColors(JsonNode styleNode) {
        if (styleNode == null || !styleNode.isObject()) {
            return "";
        }
        JsonNode colors = styleNode.path("colors");
        if (!colors.isArray() || colors.isEmpty()) {
            return "";
        }
        List<String> labels = new ArrayList<>();
        for (JsonNode color : colors) {
            String label = formatColorItem(color);
            if (!label.isEmpty()) {
                labels.add(label);
            }
        }
        return String.join("、", labels);
    }

    private static String formatColorItem(JsonNode color) {
        if (color == null || !color.isObject()) {
            return "";
        }
        String base = textField(color, "color");
        String c2 = textField(color, "color2");
        String ext = textField(color, "colorExt");
        String label = base;
        if (!c2.isEmpty()) {
            label = label.isEmpty() ? c2 : label + " (" + c2 + ")";
        }
        if (!ext.isEmpty()) {
            label = label.isEmpty() ? ext : label + " " + ext;
        }
        return label;
    }

    private static String formatStyleSizes(JsonNode styleNode) {
        if (styleNode == null || !styleNode.isObject()) {
            return "";
        }
        JsonNode sizes = styleNode.path("sizes");
        if (!sizes.isArray() || sizes.isEmpty()) {
            return "";
        }
        List<String> labels = new ArrayList<>();
        for (JsonNode size : sizes) {
            String s = textField(size, "size");
            if (!s.isEmpty()) {
                labels.add(s);
            }
        }
        return String.join("、", labels);
    }

    private static Map<String, String> extractQuantities(JsonNode styleNode) {
        Map<String, String> result = new LinkedHashMap<>();
        if (styleNode == null || !styleNode.isObject()) {
            return result;
        }
        Map<String, String> colorNames = new LinkedHashMap<>();
        JsonNode colors = styleNode.path("colors");
        if (colors.isArray()) {
            for (JsonNode c : colors) {
                String id = textField(c, "id");
                String label = formatColorItem(c);
                if (!id.isEmpty()) {
                    colorNames.put(id, label.isEmpty() ? id : label);
                }
            }
        }
        Map<String, String> sizeNames = new LinkedHashMap<>();
        JsonNode sizes = styleNode.path("sizes");
        if (sizes.isArray()) {
            for (JsonNode s : sizes) {
                String id = textField(s, "id");
                String label = textField(s, "size");
                if (!id.isEmpty()) {
                    sizeNames.put(id, label.isEmpty() ? id : label);
                }
            }
        }
        JsonNode quantities = styleNode.path("quantities");
        if (!quantities.isObject()) {
            return result;
        }
        for (var colorEntry : quantities.properties()) {
            JsonNode row = colorEntry.getValue();
            if (row == null || !row.isObject()) {
                continue;
            }
            String colorLabel = colorNames.getOrDefault(colorEntry.getKey(), colorEntry.getKey());
            for (var sizeEntry : row.properties()) {
                String qty = norm(sizeEntry.getValue().asText(""));
                if (!qty.isEmpty()) {
                    String sizeLabel = sizeNames.getOrDefault(sizeEntry.getKey(), sizeEntry.getKey());
                    result.put(colorLabel + " / " + sizeLabel, qty);
                }
            }
        }
        return result;
    }

    private static String formatBomLabel(JsonNode item) {
        String seq = textField(item, "seq");
        String materialNo = textField(item, "materialNo");
        String materialType = textField(item, "materialType");
        String desc = textField(item, "description");
        String prefix = seq.isEmpty() ? "物料" : "物料 #" + seq;
        String detail = !materialNo.isEmpty() ? materialNo : (!desc.isEmpty() ? truncate(desc, 20) : materialType);
        return detail.isEmpty() ? prefix : prefix + " (" + detail + ")";
    }

    private static String summarizeBomItem(JsonNode item) {
        List<String> parts = new ArrayList<>();
        String type = textField(item, "materialType");
        String no = textField(item, "materialNo");
        String desc = textField(item, "description");
        String usage = textField(item, "usage");
        String consumption = textField(item, "consumption");
        String unit = textField(item, "consumptionUnit");
        if (!type.isEmpty()) parts.add("种类:" + type);
        if (!no.isEmpty()) parts.add("编号:" + no);
        if (!desc.isEmpty()) parts.add(truncate(desc, 40));
        if (!usage.isEmpty()) parts.add("用途:" + usage);
        if (!consumption.isEmpty()) parts.add("单耗:" + consumption + (unit.isEmpty() ? "" : " " + unit));
        return parts.isEmpty() ? "物料明细" : String.join("，", parts);
    }

    private static String formatBomColorMappings(JsonNode node) {
        if (node == null || !node.isArray() || node.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (JsonNode row : node) {
            String garment = textField(row, "garmentColor");
            String mat = textField(row, "materialColor");
            if (!garment.isEmpty() || !mat.isEmpty()) {
                parts.add(garment + ":" + mat);
            }
        }
        return String.join(" / ", parts);
    }

    private static String formatBomSizes(JsonNode node) {
        if (node == null || !node.isArray() || node.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (JsonNode row : node) {
            String size = textField(row, "garmentSize");
            String spec = textField(row, "spec");
            String consumption = textField(row, "consumption");
            if (!size.isEmpty() || !spec.isEmpty() || !consumption.isEmpty()) {
                String entry = size + (spec.isEmpty() ? "" : ":" + spec) + (consumption.isEmpty() ? "" : "(" + consumption + ")");
                parts.add(entry);
            }
        }
        return String.join(" / ", parts);
    }

    private static String formatZipperColorMappings(JsonNode node) {
        if (node == null || !node.isArray() || node.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (JsonNode row : node) {
            String garment = textField(row, "garmentColor");
            String teeth = textField(row, "teethColor");
            String tapeCode = textField(row, "tapeColorCode");
            String tapeName = textField(row, "tapeColorName");
            if (!garment.isEmpty() || !teeth.isEmpty() || !tapeCode.isEmpty() || !tapeName.isEmpty()) {
                parts.add(garment + "[牙:" + teeth + ",带:" + tapeCode + (tapeName.isEmpty() ? "" : "/" + tapeName) + "]");
            }
        }
        return String.join(" / ", parts);
    }

    private static String formatImageLabel(JsonNode img) {
        String name = textField(img, "name");
        String type = textField(img, "imageType");
        String original = textField(img, "originalFilename");
        String base = !name.isEmpty() ? name : (!original.isEmpty() ? original : "未命名图片");
        return type.isEmpty() || "<Undefined>".equals(type) ? base : base + " (" + type + ")";
    }

    private JsonNode readTree(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static String textField(JsonNode node, String field) {
        if (node == null || !node.isObject()) {
            return "";
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        return norm(value.asText(""));
    }

    private static boolean boolField(JsonNode node, String field) {
        if (node == null || !node.isObject()) {
            return false;
        }
        JsonNode value = node.get(field);
        return value != null && value.asBoolean(false);
    }

    private static String extractPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String stripped = HTML_TAG_PATTERN.matcher(html).replaceAll(" ");
        stripped = stripped.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">");
        return WHITESPACE_PATTERN.matcher(stripped).replaceAll(" ").trim();
    }

    private static String norm(String value) {
        return value == null ? "" : value.trim();
    }

    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text == null ? "" : text;
        }
        return text.substring(0, maxLen) + "...";
    }

    private record FieldSpec(String key, String label) {
    }
}
