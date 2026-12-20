package com.ppl.erp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ppl.erp.dto.SampleOrderSaveRequest;
import com.ppl.erp.vo.SampleOrderConflictItemVO;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

final class SampleOrderMerger {

    private static final String SECTION_HEADER = "主表";
    private static final String SECTION_STYLE = "款式";
    private static final String SECTION_BOM = "物料单";
    private static final String SECTION_IMAGE = "图片";
    private static final String SECTION_INSTRUCTION = "生产指令";

    private static final int MAX_PREVIEW = 120;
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

    private static final Map<String, String> STYLE_FIELD_LABELS = Map.ofEntries(
            Map.entry("styleNo", "款号"),
            Map.entry("orderGroup", "订单组"),
            Map.entry("customerStyleNo", "客户款号"),
            Map.entry("garmentType", "成衣类型"),
            Map.entry("description", "描述"),
            Map.entry("detailDescription", "详细描述"),
            Map.entry("sewingGst", "车缝 GST"),
            Map.entry("finishingGst", "后道 GST"),
            Map.entry("workTimeRemark", "工时备注"),
            Map.entry("technician", "工艺员"),
            Map.entry("quantityUnit", "数量单位")
    );

    private static final Map<String, String> BOM_FIELD_LABELS = Map.ofEntries(
            Map.entry("materialType", "物料种类"),
            Map.entry("itemNo", "货号"),
            Map.entry("materialNo", "物料编号"),
            Map.entry("description", "描述"),
            Map.entry("detailDescription", "详细描述"),
            Map.entry("position", "部位"),
            Map.entry("usage", "用途"),
            Map.entry("colorGroup", "颜色组"),
            Map.entry("colorGroupMappings", "颜色组配色"),
            Map.entry("materialColor", "物料颜色"),
            Map.entry("sizeVariation", "尺码变化"),
            Map.entry("materialSize", "物料尺码"),
            Map.entry("materialSizes", "尺码明细"),
            Map.entry("consumption", "单耗"),
            Map.entry("consumptionUnit", "用量单位"),
            Map.entry("garmentQty", "件数"),
            Map.entry("wastagePct", "损耗%"),
            Map.entry("purchaseUnit", "采购单位"),
            Map.entry("conversionRate", "换算率"),
            Map.entry("conversionOp", "换算方式"),
            Map.entry("buyer", "采购员"),
            Map.entry("supplier", "供应商编号"),
            Map.entry("supplierName", "供应商名称"),
            Map.entry("suggestedCurrency", "建议币种"),
            Map.entry("suggestedPrice", "建议单价"),
            Map.entry("priceUnit", "单价单位"),
            Map.entry("remark", "备注"),
            Map.entry("imageUrl", "物料图片"),
            Map.entry("zipperSpec", "拉链规格"),
            Map.entry("zipperSliderModel", "拉头型号"),
            Map.entry("zipperOpenCloseType", "拉链开闭"),
            Map.entry("zipperOpenCloseTypes", "拉链开闭"),
            Map.entry("zipperOpenWay", "单双开"),
            Map.entry("zipperInsertDirection", "插销方向"),
            Map.entry("zipperColorMappings", "拉链配色")
    );

    private static final Map<String, String> IMAGE_FIELD_LABELS = Map.ofEntries(
            Map.entry("isDefault", "默认图"),
            Map.entry("name", "名称"),
            Map.entry("imageType", "图片类型"),
            Map.entry("remark", "备注"),
            Map.entry("description", "说明")
    );

    private static final Set<String> STYLE_STRUCTURAL_KEYS = Set.of("colors", "sizes", "quantities");
    private static final Set<String> BOM_IGNORED_KEYS = Set.of("id", "seq");
    private static final Set<String> IMAGE_IGNORED_KEYS = Set.of("id", "selected");

    private final ObjectMapper objectMapper;

    SampleOrderMerger(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    record Snapshot(
            SampleOrderSaveRequest.FormData form,
            JsonNode style,
            JsonNode bomItems,
            JsonNode images,
            JsonNode instructions
    ) {
    }

    record MergeResult(
            Snapshot merged,
            List<SampleOrderConflictItemVO> conflicts
    ) {
        boolean hasConflicts() {
            return !conflicts.isEmpty();
        }
    }

    MergeResult merge(
            Snapshot base,
            Snapshot current,
            Snapshot incoming,
            String serverUpdatedBy,
            String serverUpdatedAt
    ) {
        List<SampleOrderConflictItemVO> conflicts = new ArrayList<>();
        ConflictCollector collector = new ConflictCollector(conflicts, serverUpdatedBy, serverUpdatedAt);

        SampleOrderSaveRequest.FormData mergedForm = mergeForm(base.form(), current.form(), incoming.form(), collector);
        JsonNode mergedStyle = mergeStyle(base.style(), current.style(), incoming.style(), collector);
        JsonNode mergedBom = mergeBomItems(base.bomItems(), current.bomItems(), incoming.bomItems(), collector);
        JsonNode mergedImages = mergeImages(base.images(), current.images(), incoming.images(), collector);
        JsonNode mergedInstructions = mergeInstructions(base.instructions(), current.instructions(), incoming.instructions(), collector);

        return new MergeResult(
                new Snapshot(mergedForm, mergedStyle, mergedBom, mergedImages, mergedInstructions),
                conflicts
        );
    }

    private SampleOrderSaveRequest.FormData mergeForm(
            SampleOrderSaveRequest.FormData base,
            SampleOrderSaveRequest.FormData current,
            SampleOrderSaveRequest.FormData incoming,
            ConflictCollector collector
    ) {
        SampleOrderSaveRequest.FormData b = base != null ? base : emptyForm();
        SampleOrderSaveRequest.FormData c = current != null ? current : emptyForm();
        SampleOrderSaveRequest.FormData i = incoming != null ? incoming : emptyForm();

        return new SampleOrderSaveRequest.FormData(
                norm(c.sampleOrderNo()),
                mergeText("form.groupName", SECTION_HEADER, "组别", b.groupName(), c.groupName(), i.groupName(), collector),
                mergeText("form.orderDate", SECTION_HEADER, "订单日期", b.orderDate(), c.orderDate(), i.orderDate(), collector),
                mergeText("form.season", SECTION_HEADER, "季节", b.season(), c.season(), i.season(), collector),
                mergeText("form.code", SECTION_HEADER, "编号", b.code(), c.code(), i.code(), collector),
                mergeText("form.styleName", SECTION_HEADER, "式样", b.styleName(), c.styleName(), i.styleName(), collector),
                mergeText("form.customer", SECTION_HEADER, "客户", b.customer(), c.customer(), i.customer(), collector),
                mergeText("form.agent", SECTION_HEADER, "代理商", b.agent(), c.agent(), i.agent(), collector),
                mergeText("form.factory", SECTION_HEADER, "厂商", b.factory(), c.factory(), i.factory(), collector),
                mergeText("form.sampleType", SECTION_HEADER, "样板类型", b.sampleType(), c.sampleType(), i.sampleType(), collector),
                mergeText("form.deliveryDate", SECTION_HEADER, "交付日期", b.deliveryDate(), c.deliveryDate(), i.deliveryDate(), collector),
                mergeText("form.merchandiser", SECTION_HEADER, "外销员", b.merchandiser(), c.merchandiser(), i.merchandiser(), collector),
                mergeText("form.patternMaker", SECTION_HEADER, "版师", b.patternMaker(), c.patternMaker(), i.patternMaker(), collector),
                mergeText("form.currency", SECTION_HEADER, "货币", b.currency(), c.currency(), i.currency(), collector),
                mergeText("form.exchangeRate", SECTION_HEADER, "汇率", b.exchangeRate(), c.exchangeRate(), i.exchangeRate(), collector),
                mergeText("form.patternFinishDate", SECTION_HEADER, "制版完成日期", b.patternFinishDate(), c.patternFinishDate(), i.patternFinishDate(), collector),
                mergeText("form.sampleFinishDate", SECTION_HEADER, "样衣完成日期", b.sampleFinishDate(), c.sampleFinishDate(), i.sampleFinishDate(), collector),
                mergeText("form.roundNo", SECTION_HEADER, "轮次", b.roundNo(), c.roundNo(), i.roundNo(), collector),
                mergeText("form.workSeconds", SECTION_HEADER, "工时(秒)", b.workSeconds(), c.workSeconds(), i.workSeconds(), collector),
                mergeText("form.gst", SECTION_HEADER, "GST", b.gst(), c.gst(), i.gst(), collector),
                mergeText("form.laborPrice", SECTION_HEADER, "工价", b.laborPrice(), c.laborPrice(), i.laborPrice(), collector),
                mergeText("form.orderStatus", SECTION_HEADER, "单据状态", b.orderStatus(), c.orderStatus(), i.orderStatus(), collector),
                mergeText("form.statusDate", SECTION_HEADER, "状态日期", b.statusDate(), c.statusDate(), i.statusDate(), collector),
                mergeText("form.statusRemark", SECTION_HEADER, "状态备注", b.statusRemark(), c.statusRemark(), i.statusRemark(), collector)
        );
    }

    private JsonNode mergeStyle(JsonNode base, JsonNode current, JsonNode incoming, ConflictCollector collector) {
        if (isNullOrMissing(base) && isNullOrMissing(current) && isNullOrMissing(incoming)) {
            return null;
        }
        ObjectNode b = asObject(base);
        ObjectNode c = asObject(current);
        ObjectNode i = asObject(incoming);
        ObjectNode merged = objectMapper.createObjectNode();

        Set<String> allFields = new LinkedHashSet<>();
        b.fieldNames().forEachRemaining(allFields::add);
        c.fieldNames().forEachRemaining(allFields::add);
        i.fieldNames().forEachRemaining(allFields::add);

        for (String key : allFields) {
            if (STYLE_STRUCTURAL_KEYS.contains(key)) {
                continue;
            }
            JsonNode bv = b.get(key);
            JsonNode cv = c.get(key);
            JsonNode iv = i.get(key);
            String label = STYLE_FIELD_LABELS.getOrDefault(key, key);
            JsonNode resolved = mergeJsonValue(
                    "style." + key,
                    SECTION_STYLE,
                    label,
                    bv,
                    cv,
                    iv,
                    collector
            );
            if (resolved != null) {
                merged.set(key, resolved);
            }
        }

        ArrayNode mergedColors = mergeStyleEntityArray(
                b.get("colors"),
                c.get("colors"),
                i.get("colors"),
                "style.colors",
                "颜色",
                SampleOrderMerger::formatColorLabel,
                collector
        );
        merged.set("colors", mergedColors);

        ArrayNode mergedSizes = mergeStyleEntityArray(
                b.get("sizes"),
                c.get("sizes"),
                i.get("sizes"),
                "style.sizes",
                "尺码",
                SampleOrderMerger::formatSizeLabel,
                collector
        );
        merged.set("sizes", mergedSizes);

        Map<String, String> colorLabels = collectLabels(mergedColors, b.get("colors"), c.get("colors"), i.get("colors"), SampleOrderMerger::formatColorLabel);
        Map<String, String> sizeLabels = collectLabels(mergedSizes, b.get("sizes"), c.get("sizes"), i.get("sizes"), SampleOrderMerger::formatSizeLabel);
        Set<String> activeColorIds = collectIds(mergedColors);
        Set<String> activeSizeIds = collectIds(mergedSizes);

        ObjectNode mergedQuantities = mergeQuantities(
                b.get("quantities"),
                c.get("quantities"),
                i.get("quantities"),
                activeColorIds,
                activeSizeIds,
                colorLabels,
                sizeLabels,
                collector
        );
        merged.set("quantities", mergedQuantities);

        return merged;
    }

    private ArrayNode mergeStyleEntityArray(
            JsonNode baseArr,
            JsonNode currentArr,
            JsonNode incomingArr,
            String pathPrefix,
            String itemKindLabel,
            java.util.function.Function<JsonNode, String> labelFormatter,
            ConflictCollector collector
    ) {
        Map<String, JsonNode> bMap = indexById(baseArr, "id");
        Map<String, JsonNode> cMap = indexById(currentArr, "id");
        Map<String, JsonNode> iMap = indexById(incomingArr, "id");

        Set<String> orderedKeys = new LinkedHashSet<>();
        orderedKeys.addAll(cMap.keySet());
        orderedKeys.addAll(iMap.keySet());
        orderedKeys.addAll(bMap.keySet());

        ArrayNode result = objectMapper.createArrayNode();
        for (String key : orderedKeys) {
            JsonNode bv = bMap.get(key);
            JsonNode cv = cMap.get(key);
            JsonNode iv = iMap.get(key);

            if (bv == null) {
                if (cv != null && iv == null) {
                    result.add(cv.deepCopy());
                } else if (cv == null && iv != null) {
                    result.add(iv.deepCopy());
                } else if (cv != null) {
                    if (nodesEqual(cv, iv, Set.of())) {
                        result.add(cv.deepCopy());
                    } else {
                        String label = labelFormatter.apply(cv);
                        collector.add(
                                pathPrefix + ":" + key,
                                SECTION_STYLE,
                                itemKindLabel + " [" + (label.isEmpty() ? key : label) + "]",
                                "",
                                formatJsonSummary(cv, labelFormatter),
                                formatJsonSummary(iv, labelFormatter)
                        );
                        result.add(cv.deepCopy());
                    }
                }
            } else {
                boolean currentDeleted = (cv == null);
                boolean incomingDeleted = (iv == null);
                if (currentDeleted && incomingDeleted) {
                    continue;
                }
                if (currentDeleted) {
                    if (nodesEqual(bv, iv, Set.of())) {
                        continue;
                    }
                    String label = labelFormatter.apply(iv);
                    collector.add(
                            pathPrefix + ":" + key,
                            SECTION_STYLE,
                            itemKindLabel + " [" + (label.isEmpty() ? key : label) + "]",
                            formatJsonSummary(bv, labelFormatter),
                            "（对方已删除）",
                            formatJsonSummary(iv, labelFormatter)
                    );
                    continue;
                }
                if (incomingDeleted) {
                    if (nodesEqual(bv, cv, Set.of())) {
                        continue;
                    }
                    String label = labelFormatter.apply(cv);
                    collector.add(
                            pathPrefix + ":" + key,
                            SECTION_STYLE,
                            itemKindLabel + " [" + (label.isEmpty() ? key : label) + "]",
                            formatJsonSummary(bv, labelFormatter),
                            formatJsonSummary(cv, labelFormatter),
                            "（我已删除）"
                    );
                    result.add(cv.deepCopy());
                    continue;
                }
                if (nodesEqual(bv, iv, Set.of())) {
                    result.add(cv.deepCopy());
                } else if (nodesEqual(bv, cv, Set.of()) || nodesEqual(cv, iv, Set.of())) {
                    result.add(iv.deepCopy());
                } else {
                    String label = labelFormatter.apply(cv);
                    collector.add(
                            pathPrefix + ":" + key,
                            SECTION_STYLE,
                            itemKindLabel + " [" + (label.isEmpty() ? key : label) + "]",
                            formatJsonSummary(bv, labelFormatter),
                            formatJsonSummary(cv, labelFormatter),
                            formatJsonSummary(iv, labelFormatter)
                    );
                    result.add(cv.deepCopy());
                }
            }
        }
        return result;
    }

    private ObjectNode mergeQuantities(
            JsonNode baseQty,
            JsonNode currentQty,
            JsonNode incomingQty,
            Set<String> activeColorIds,
            Set<String> activeSizeIds,
            Map<String, String> colorLabels,
            Map<String, String> sizeLabels,
            ConflictCollector collector
    ) {
        ObjectNode b = asObject(baseQty);
        ObjectNode c = asObject(currentQty);
        ObjectNode i = asObject(incomingQty);
        ObjectNode result = objectMapper.createObjectNode();

        Set<String> colorIds = new LinkedHashSet<>(activeColorIds);
        for (String colorId : colorIds) {
            ObjectNode bRow = asObject(b.get(colorId));
            ObjectNode cRow = asObject(c.get(colorId));
            ObjectNode iRow = asObject(i.get(colorId));
            ObjectNode mergedRow = objectMapper.createObjectNode();

            for (String sizeId : activeSizeIds) {
                String bv = textVal(bRow.get(sizeId));
                String cv = textVal(cRow.get(sizeId));
                String iv = textVal(iRow.get(sizeId));
                if (bv.isEmpty() && cv.isEmpty() && iv.isEmpty()) {
                    continue;
                }
                String colorLabel = colorLabels.getOrDefault(colorId, colorId);
                String sizeLabel = sizeLabels.getOrDefault(sizeId, sizeId);
                String mergedVal = mergeText(
                        "style.quantities:" + colorId + ":" + sizeId,
                        SECTION_STYLE,
                        "数量 [" + colorLabel + " / " + sizeLabel + "]",
                        bv,
                        cv,
                        iv,
                        collector
                );
                if (!mergedVal.isEmpty()) {
                    mergedRow.put(sizeId, mergedVal);
                }
            }
            if (!mergedRow.isEmpty()) {
                result.set(colorId, mergedRow);
            }
        }
        return result;
    }

    private JsonNode mergeBomItems(JsonNode baseArr, JsonNode currentArr, JsonNode incomingArr, ConflictCollector collector) {
        if (isNullOrMissing(baseArr) && isNullOrMissing(currentArr) && isNullOrMissing(incomingArr)) {
            return null;
        }
        Map<String, JsonNode> bMap = indexById(baseArr, "id");
        Map<String, JsonNode> cMap = indexById(currentArr, "id");
        Map<String, JsonNode> iMap = indexById(incomingArr, "id");

        Set<String> orderedKeys = new LinkedHashSet<>();
        orderedKeys.addAll(cMap.keySet());
        orderedKeys.addAll(iMap.keySet());
        orderedKeys.addAll(bMap.keySet());

        ArrayNode result = objectMapper.createArrayNode();
        for (String key : orderedKeys) {
            JsonNode bv = bMap.get(key);
            JsonNode cv = cMap.get(key);
            JsonNode iv = iMap.get(key);

            if (bv == null) {
                if (cv != null && iv == null) {
                    result.add(cv.deepCopy());
                } else if (cv == null && iv != null) {
                    result.add(iv.deepCopy());
                } else if (cv != null) {
                    if (nodesEqual(cv, iv, BOM_IGNORED_KEYS)) {
                        result.add(cv.deepCopy());
                    } else {
                        collector.add(
                                "bomItems:" + key,
                                SECTION_BOM,
                                formatBomLabel(cv),
                                "",
                                summarizeBomItem(cv),
                                summarizeBomItem(iv)
                        );
                        result.add(cv.deepCopy());
                    }
                }
            } else {
                boolean currentDeleted = (cv == null);
                boolean incomingDeleted = (iv == null);
                if (currentDeleted && incomingDeleted) {
                    continue;
                }
                if (currentDeleted) {
                    if (nodesEqual(bv, iv, BOM_IGNORED_KEYS)) {
                        continue;
                    }
                    collector.add(
                            "bomItems:" + key,
                            SECTION_BOM,
                            formatBomLabel(iv),
                            summarizeBomItem(bv),
                            "（对方已删除）",
                            summarizeBomItem(iv)
                    );
                    continue;
                }
                if (incomingDeleted) {
                    if (nodesEqual(bv, cv, BOM_IGNORED_KEYS)) {
                        continue;
                    }
                    collector.add(
                            "bomItems:" + key,
                            SECTION_BOM,
                            formatBomLabel(cv),
                            summarizeBomItem(bv),
                            summarizeBomItem(cv),
                            "（我已删除）"
                    );
                    result.add(cv.deepCopy());
                    continue;
                }
                if (nodesEqual(bv, iv, BOM_IGNORED_KEYS)) {
                    result.add(cv.deepCopy());
                } else if (nodesEqual(bv, cv, BOM_IGNORED_KEYS) || nodesEqual(cv, iv, BOM_IGNORED_KEYS)) {
                    result.add(iv.deepCopy());
                } else {
                    ObjectNode mergedItem = mergeBomItemFields(key, asObject(bv), asObject(cv), asObject(iv), collector);
                    result.add(mergedItem);
                }
            }
        }

        for (int idx = 0; idx < result.size(); idx++) {
            JsonNode item = result.get(idx);
            if (item instanceof ObjectNode obj) {
                obj.put("seq", idx + 1);
            }
        }
        return result;
    }

    private ObjectNode mergeBomItemFields(
            String itemId,
            ObjectNode b,
            ObjectNode c,
            ObjectNode i,
            ConflictCollector collector
    ) {
        ObjectNode merged = c.deepCopy();
        String itemLabel = formatBomLabel(c);

        Set<String> allFields = new LinkedHashSet<>();
        b.fieldNames().forEachRemaining(allFields::add);
        c.fieldNames().forEachRemaining(allFields::add);
        i.fieldNames().forEachRemaining(allFields::add);

        for (String field : allFields) {
            if (BOM_IGNORED_KEYS.contains(field)) {
                continue;
            }
            JsonNode bv = b.get(field);
            JsonNode cv = c.get(field);
            JsonNode iv = i.get(field);
            String fieldLabel = BOM_FIELD_LABELS.getOrDefault(field, field);
            JsonNode resolved = mergeJsonValue(
                    "bomItems:" + itemId + ":" + field,
                    SECTION_BOM,
                    itemLabel + " · " + fieldLabel,
                    bv,
                    cv,
                    iv,
                    collector
            );
            if (resolved != null) {
                merged.set(field, resolved);
            } else {
                merged.remove(field);
            }
        }
        return merged;
    }

    private JsonNode mergeImages(JsonNode baseArr, JsonNode currentArr, JsonNode incomingArr, ConflictCollector collector) {
        if (isNullOrMissing(baseArr) && isNullOrMissing(currentArr) && isNullOrMissing(incomingArr)) {
            return null;
        }
        Map<String, JsonNode> bMap = indexById(baseArr, "id", "objectKey");
        Map<String, JsonNode> cMap = indexById(currentArr, "id", "objectKey");
        Map<String, JsonNode> iMap = indexById(incomingArr, "id", "objectKey");

        Set<String> orderedKeys = new LinkedHashSet<>();
        orderedKeys.addAll(cMap.keySet());
        orderedKeys.addAll(iMap.keySet());
        orderedKeys.addAll(bMap.keySet());

        ArrayNode result = objectMapper.createArrayNode();
        for (String key : orderedKeys) {
            JsonNode bv = bMap.get(key);
            JsonNode cv = cMap.get(key);
            JsonNode iv = iMap.get(key);

            if (bv == null) {
                if (cv != null && iv == null) {
                    result.add(cv.deepCopy());
                } else if (cv == null && iv != null) {
                    result.add(iv.deepCopy());
                } else if (cv != null) {
                    if (nodesEqual(cv, iv, IMAGE_IGNORED_KEYS)) {
                        result.add(cv.deepCopy());
                    } else {
                        collector.add(
                                "images:" + key,
                                SECTION_IMAGE,
                                formatImageLabel(cv),
                                "",
                                formatImageLabel(cv),
                                formatImageLabel(iv)
                        );
                        result.add(cv.deepCopy());
                    }
                }
            } else {
                boolean currentDeleted = (cv == null);
                boolean incomingDeleted = (iv == null);
                if (currentDeleted && incomingDeleted) {
                    continue;
                }
                if (currentDeleted) {
                    if (nodesEqual(bv, iv, IMAGE_IGNORED_KEYS)) {
                        continue;
                    }
                    collector.add(
                            "images:" + key,
                            SECTION_IMAGE,
                            formatImageLabel(iv),
                            formatImageLabel(bv),
                            "（对方已删除）",
                            formatImageLabel(iv)
                    );
                    continue;
                }
                if (incomingDeleted) {
                    if (nodesEqual(bv, cv, IMAGE_IGNORED_KEYS)) {
                        continue;
                    }
                    collector.add(
                            "images:" + key,
                            SECTION_IMAGE,
                            formatImageLabel(cv),
                            formatImageLabel(bv),
                            formatImageLabel(cv),
                            "（我已删除）"
                    );
                    result.add(cv.deepCopy());
                    continue;
                }
                if (nodesEqual(bv, iv, IMAGE_IGNORED_KEYS)) {
                    result.add(cv.deepCopy());
                } else if (nodesEqual(bv, cv, IMAGE_IGNORED_KEYS) || nodesEqual(cv, iv, IMAGE_IGNORED_KEYS)) {
                    result.add(iv.deepCopy());
                } else {
                    ObjectNode mergedImg = mergeImageFields(key, asObject(bv), asObject(cv), asObject(iv), collector);
                    result.add(mergedImg);
                }
            }
        }
        return result;
    }

    private ObjectNode mergeImageFields(
            String key,
            ObjectNode b,
            ObjectNode c,
            ObjectNode i,
            ConflictCollector collector
    ) {
        ObjectNode merged = c.deepCopy();
        String imgLabel = formatImageLabel(c);

        Set<String> allFields = new LinkedHashSet<>();
        b.fieldNames().forEachRemaining(allFields::add);
        c.fieldNames().forEachRemaining(allFields::add);
        i.fieldNames().forEachRemaining(allFields::add);

        for (String field : allFields) {
            if (IMAGE_IGNORED_KEYS.contains(field)) {
                continue;
            }
            JsonNode bv = b.get(field);
            JsonNode cv = c.get(field);
            JsonNode iv = i.get(field);
            String fieldLabel = IMAGE_FIELD_LABELS.getOrDefault(field, field);
            JsonNode resolved = mergeJsonValue(
                    "images:" + key + ":" + field,
                    SECTION_IMAGE,
                    imgLabel + " · " + fieldLabel,
                    bv,
                    cv,
                    iv,
                    collector
            );
            if (resolved != null) {
                merged.set(field, resolved);
            } else {
                merged.remove(field);
            }
        }
        return merged;
    }

    private JsonNode mergeInstructions(JsonNode base, JsonNode current, JsonNode incoming, ConflictCollector collector) {
        if (isNullOrMissing(base) && isNullOrMissing(current) && isNullOrMissing(incoming)) {
            return null;
        }
        ObjectNode b = asObject(base);
        ObjectNode c = asObject(current);
        ObjectNode i = asObject(incoming);
        ObjectNode merged = objectMapper.createObjectNode();

        Set<String> allKeys = new LinkedHashSet<>();
        b.fieldNames().forEachRemaining(allKeys::add);
        c.fieldNames().forEachRemaining(allKeys::add);
        i.fieldNames().forEachRemaining(allKeys::add);

        for (String key : allKeys) {
            String bRaw = textVal(b.get(key));
            String cRaw = textVal(c.get(key));
            String iRaw = textVal(i.get(key));

            String bCmp = normalizeHtmlForCompare(bRaw);
            String cCmp = normalizeHtmlForCompare(cRaw);
            String iCmp = normalizeHtmlForCompare(iRaw);

            String resolved;
            if (Objects.equals(iCmp, bCmp)) {
                resolved = cRaw;
            } else if (Objects.equals(cCmp, bCmp) || Objects.equals(iCmp, cCmp)) {
                resolved = iRaw;
            } else {
                String label = INSTRUCTION_LABELS.getOrDefault(key, key);
                collector.add(
                        "instructions:" + key,
                        SECTION_INSTRUCTION,
                        label,
                        truncate(extractPlainText(bRaw), MAX_PREVIEW),
                        truncate(extractPlainText(cRaw), MAX_PREVIEW),
                        truncate(extractPlainText(iRaw), MAX_PREVIEW)
                );
                resolved = cRaw;
            }
            if (!resolved.isEmpty()) {
                merged.put(key, resolved);
            }
        }
        return merged;
    }

    private String mergeText(
            String path,
            String section,
            String field,
            String baseVal,
            String currentVal,
            String incomingVal,
            ConflictCollector collector
    ) {
        String b = norm(baseVal);
        String c = norm(currentVal);
        String i = norm(incomingVal);
        if (Objects.equals(i, b)) {
            return c;
        }
        if (Objects.equals(c, b) || Objects.equals(i, c)) {
            return i;
        }
        collector.add(path, section, field, truncate(b, MAX_PREVIEW), truncate(c, MAX_PREVIEW), truncate(i, MAX_PREVIEW));
        return c;
    }

    private JsonNode mergeJsonValue(
            String path,
            String section,
            String field,
            JsonNode bv,
            JsonNode cv,
            JsonNode iv,
            ConflictCollector collector
    ) {
        if (valuesEqual(iv, bv)) {
            return cv != null ? cv.deepCopy() : null;
        }
        if (valuesEqual(cv, bv) || valuesEqual(iv, cv)) {
            return iv != null ? iv.deepCopy() : null;
        }
        collector.add(
                path,
                section,
                field,
                previewNode(bv),
                previewNode(cv),
                previewNode(iv)
        );
        return cv != null ? cv.deepCopy() : null;
    }

    private boolean valuesEqual(JsonNode a, JsonNode b) {
        boolean aEmpty = isEmptyValue(a);
        boolean bEmpty = isEmptyValue(b);
        if (aEmpty && bEmpty) {
            return true;
        }
        if (aEmpty || bEmpty) {
            return false;
        }
        if (a.isTextual() && b.isTextual()) {
            return Objects.equals(norm(a.asText()), norm(b.asText()));
        }
        if (a.isBoolean() && b.isBoolean()) {
            return a.asBoolean() == b.asBoolean();
        }
        if (a.isNumber() && b.isNumber()) {
            return a.decimalValue().compareTo(b.decimalValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    private boolean nodesEqual(JsonNode a, JsonNode b, Set<String> ignoredKeys) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a.isObject() && b.isObject()) {
            Set<String> keys = new LinkedHashSet<>();
            a.fieldNames().forEachRemaining(keys::add);
            b.fieldNames().forEachRemaining(keys::add);
            for (String key : keys) {
                if (ignoredKeys.contains(key)) {
                    continue;
                }
                if (!valuesEqual(a.get(key), b.get(key))) {
                    return false;
                }
            }
            return true;
        }
        return valuesEqual(a, b);
    }

    private static boolean isEmptyValue(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return true;
        }
        if (node.isTextual()) {
            return norm(node.asText()).isEmpty();
        }
        if (node.isArray() || node.isObject()) {
            return node.isEmpty();
        }
        return false;
    }

    private static boolean isNullOrMissing(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode();
    }

    private ObjectNode asObject(JsonNode node) {
        if (node instanceof ObjectNode obj) {
            return obj;
        }
        return objectMapper.createObjectNode();
    }

    private static Map<String, JsonNode> indexById(JsonNode arrayNode, String... keyFields) {
        Map<String, JsonNode> map = new LinkedHashMap<>();
        if (arrayNode == null || !arrayNode.isArray()) {
            return map;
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
            map.put(key, item);
            idx++;
        }
        return map;
    }

    private static Set<String> collectIds(ArrayNode arr) {
        Set<String> ids = new LinkedHashSet<>();
        for (JsonNode item : arr) {
            String id = textField(item, "id");
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static Map<String, String> collectLabels(
            JsonNode mergedArr,
            JsonNode baseArr,
            JsonNode currentArr,
            JsonNode incomingArr,
            java.util.function.Function<JsonNode, String> formatter
    ) {
        Map<String, String> labels = new LinkedHashMap<>();
        for (JsonNode arr : List.of(baseArr, currentArr, incomingArr, mergedArr)) {
            if (arr == null || !arr.isArray()) continue;
            for (JsonNode item : arr) {
                String id = textField(item, "id");
                String label = formatter.apply(item);
                if (!id.isEmpty() && !label.isEmpty()) {
                    labels.put(id, label);
                }
            }
        }
        return labels;
    }

    private static String formatColorLabel(JsonNode color) {
        String base = textField(color, "color");
        String c2 = textField(color, "color2");
        String ext = textField(color, "colorExt");
        String label = base;
        if (!c2.isEmpty()) label = label.isEmpty() ? c2 : label + " (" + c2 + ")";
        if (!ext.isEmpty()) label = label.isEmpty() ? ext : label + " " + ext;
        return label;
    }

    private static String formatSizeLabel(JsonNode size) {
        return textField(size, "size");
    }

    private static String formatJsonSummary(JsonNode node, java.util.function.Function<JsonNode, String> formatter) {
        String formatted = formatter.apply(node);
        return formatted.isEmpty() ? previewNode(node) : truncate(formatted, MAX_PREVIEW);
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
        if (!desc.isEmpty()) parts.add(truncate(desc, 30));
        if (!usage.isEmpty()) parts.add("用途:" + usage);
        if (!consumption.isEmpty()) parts.add("单耗:" + consumption + (unit.isEmpty() ? "" : " " + unit));
        return parts.isEmpty() ? "物料明细" : truncate(String.join("，", parts), MAX_PREVIEW);
    }

    private static String formatImageLabel(JsonNode img) {
        String name = textField(img, "name");
        String type = textField(img, "imageType");
        String original = textField(img, "originalFilename");
        String base = !name.isEmpty() ? name : (!original.isEmpty() ? original : "未命名图片");
        return type.isEmpty() || "<Undefined>".equals(type) ? base : base + " (" + type + ")";
    }

    private static String previewNode(JsonNode node) {
        if (isEmptyValue(node)) {
            return "";
        }
        if (node.isBoolean()) {
            return node.asBoolean() ? "是" : "否";
        }
        if (node.isTextual() || node.isNumber()) {
            return truncate(norm(node.asText()), MAX_PREVIEW);
        }
        return truncate(node.toString(), MAX_PREVIEW);
    }

    private static String normalizeHtmlForCompare(String html) {
        String trimmed = norm(html);
        if (trimmed.isEmpty()) {
            return "";
        }
        if (extractPlainText(trimmed).isEmpty() && !trimmed.contains("<img")) {
            return "";
        }
        return trimmed;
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

    private static String textField(JsonNode node, String field) {
        if (node == null || !node.isObject()) {
            return "";
        }
        return textVal(node.get(field));
    }

    private static String textVal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return "";
        }
        return norm(node.asText(""));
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

    private static SampleOrderSaveRequest.FormData emptyForm() {
        return new SampleOrderSaveRequest.FormData(
                "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""
        );
    }

    private static final class ConflictCollector {
        private final List<SampleOrderConflictItemVO> conflicts;
        private final String serverUpdatedBy;
        private final String serverUpdatedAt;
        private int seq = 0;

        ConflictCollector(List<SampleOrderConflictItemVO> conflicts, String serverUpdatedBy, String serverUpdatedAt) {
            this.conflicts = conflicts;
            this.serverUpdatedBy = serverUpdatedBy == null ? "" : serverUpdatedBy;
            this.serverUpdatedAt = serverUpdatedAt == null ? "" : serverUpdatedAt;
        }

        void add(String path, String section, String field, String baseValue, String serverValue, String localValue) {
            conflicts.add(new SampleOrderConflictItemVO(
                    "conflict-" + (++seq),
                    section,
                    field,
                    path,
                    baseValue == null ? "" : baseValue,
                    serverValue == null ? "" : serverValue,
                    localValue == null ? "" : localValue,
                    serverUpdatedBy,
                    serverUpdatedAt
            ));
        }
    }
}
