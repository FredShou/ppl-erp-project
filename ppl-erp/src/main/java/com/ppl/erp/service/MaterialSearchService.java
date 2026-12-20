package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.common.BizException;
import com.ppl.erp.config.ElasticsearchProperties;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.entity.Material;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.mapper.MaterialMapper;
import com.ppl.erp.mapper.MaterialTypeMapper;
import com.ppl.erp.vo.MaterialEsStatusVO;
import com.ppl.erp.vo.MaterialEsSyncVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MaterialSearchService {

    private static final int BULK_BATCH_SIZE = 500;
    private static final MediaType JSON_UTF8 = new MediaType("application", "json", StandardCharsets.UTF_8);
    private static final MediaType NDJSON_UTF8 = new MediaType("application", "x-ndjson", StandardCharsets.UTF_8);
    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {};
    private static final DateTimeFormatter ISO_DATE_TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private static final List<String> SEARCH_FIELDS = List.of(
            "description^3",
            "specification^3",
            "zipperBrand^2",
            "zipperMaterial^2",
            "composition^2",
            "materialTypeName^2",
            "materialTypeCode^2",
            "detailDescription",
            "gramWeight",
            "edgeToEdgeWidth",
            "cuttableWidth",
            "attributesText",
            "code"
    );

    private final RestClient esClient;
    private final ElasticsearchProperties properties;
    private final MaterialMapper materialMapper;
    private final MaterialTypeMapper materialTypeMapper;
    private final ObjectMapper objectMapper;
    private final Object syncLock = new Object();

    public MaterialSearchService(
            @Qualifier("elasticsearchRestClient") RestClient esClient,
            ElasticsearchProperties properties,
            MaterialMapper materialMapper,
            MaterialTypeMapper materialTypeMapper,
            ObjectMapper objectMapper
    ) {
        this.esClient = esClient;
        this.properties = properties;
        this.materialMapper = materialMapper;
        this.materialTypeMapper = materialTypeMapper;
        this.objectMapper = objectMapper;
    }

    public record SearchHitPage(List<Long> ids, long total) {
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initIndexOnStartup() {
        if (!properties.isEnabled() || !properties.isSyncOnStartup()) {
            return;
        }
        Thread worker = new Thread(() -> {
            try {
                if (!indexExists()) {
                    MaterialEsSyncVO result = syncAll(false);
                    log.info("Elasticsearch 物料索引 [{}] 初始化完成，共加载 {} 条物料，耗时 {} ms",
                            result.indexName(), result.syncedCount(), result.durationMs());
                } else {
                    long count = documentCount();
                    if (count == 0) {
                        MaterialEsSyncVO result = syncAll(false);
                        log.info("Elasticsearch 物料索引 [{}] 文档为空，已自动全量加载 {} 条物料，耗时 {} ms",
                                result.indexName(), result.syncedCount(), result.durationMs());
                    } else {
                        log.info("Elasticsearch 物料索引 [{}] 已就绪，当前文档数：{}", indexName(), count);
                    }
                }
            } catch (Exception ex) {
                log.warn("启动时初始化 Elasticsearch 物料索引失败（将自动降级为数据库检索）：{}", ex.getMessage());
            }
        }, "es-material-init");
        worker.setDaemon(true);
        worker.start();
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public Optional<SearchHitPage> search(MaterialFilter filter, int page, int size) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = buildSearchBody(filter, page, size);
            String responseJson = esClient.post()
                    .uri("/{index}/_search", indexName())
                    .contentType(JSON_UTF8)
                    .body(toUtf8Bytes(toJson(body)))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(responseJson);
            JsonNode hitsNode = root.path("hits");
            long total = hitsNode.path("total").path("value").asLong(0);
            List<Long> ids = new ArrayList<>();
            for (JsonNode hit : hitsNode.path("hits")) {
                String idStr = hit.path("_id").asText("");
                if (StringUtils.hasText(idStr)) {
                    try {
                        ids.add(Long.parseLong(idStr));
                    } catch (NumberFormatException ignored) {
                        // ignore non-numeric ids
                    }
                }
            }
            return Optional.of(new SearchHitPage(ids, total));
        } catch (Exception ex) {
            log.warn("Elasticsearch 物料检索失败，降级为 MySQL 检索：{}", ex.getMessage());
            return Optional.empty();
        }
    }

    public MaterialEsSyncVO syncAll(boolean rebuild) {
        if (!properties.isEnabled()) {
            throw new BizException("Elasticsearch 检索未启用");
        }
        synchronized (syncLock) {
            long start = System.currentTimeMillis();
            try {
                if (rebuild && indexExists()) {
                    deleteIndex();
                }
                if (!indexExists()) {
                    createIndexWithIkMapping();
                }

                List<Material> materials = materialMapper.selectList(
                        Wrappers.<Material>lambdaQuery().orderByAsc(Material::getId)
                );
                if (materials.isEmpty()) {
                    refreshIndex();
                    return new MaterialEsSyncVO(indexName(), 0, System.currentTimeMillis() - start, rebuild);
                }

                Map<Long, MaterialType> typeMap = loadTypeMap(materials);
                long synced = 0;
                for (int i = 0; i < materials.size(); i += BULK_BATCH_SIZE) {
                    List<Material> batch = materials.subList(i, Math.min(i + BULK_BATCH_SIZE, materials.size()));
                    bulkIndexBatch(batch, typeMap);
                    synced += batch.size();
                }
                refreshIndex();
                return new MaterialEsSyncVO(indexName(), synced, System.currentTimeMillis() - start, rebuild);
            } catch (BizException ex) {
                throw ex;
            } catch (Exception ex) {
                log.error("同步物料数据到 Elasticsearch 失败", ex);
                throw new BizException("同步物料到 Elasticsearch 失败：" + ex.getMessage());
            }
        }
    }

    public MaterialEsStatusVO status() {
        String idx = indexName();
        if (!properties.isEnabled()) {
            return new MaterialEsStatusVO(false, false, idx, false, 0, false, "Elasticsearch 检索已关闭");
        }
        try {
            esClient.get().uri("/").retrieve().toBodilessEntity();
            boolean exists = indexExists();
            long count = exists ? documentCount() : 0;
            boolean ikAvailable = checkIkAnalyzer();
            String msg = ikAvailable ? "Elasticsearch 与 IK 分词器运行正常" : "Elasticsearch 已连通，但未检测到 analysis-ik 分词插件";
            return new MaterialEsStatusVO(true, true, idx, exists, count, ikAvailable, msg);
        } catch (Exception ex) {
            return new MaterialEsStatusVO(true, false, idx, false, 0, false, "无法连接 Elasticsearch：" + ex.getMessage());
        }
    }

    public void syncAfterCommit(long materialId) {
        if (!properties.isEnabled()) {
            return;
        }
        afterCommit(() -> syncByIdQuietly(materialId));
    }

    public void deleteAfterCommit(long materialId) {
        if (!properties.isEnabled()) {
            return;
        }
        afterCommit(() -> deleteByIdQuietly(materialId));
    }

    public void syncByMaterialTypeAfterCommit(long materialTypeId) {
        if (!properties.isEnabled()) {
            return;
        }
        afterCommit(() -> syncByMaterialTypeQuietly(materialTypeId));
    }

    public void syncByIdQuietly(long materialId) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            Material row = materialMapper.selectById(materialId);
            if (row == null) {
                deleteByIdQuietly(materialId);
                return;
            }
            if (!indexExists()) {
                createIndexWithIkMapping();
            }
            MaterialType type = row.getMaterialTypeId() == null ? null : materialTypeMapper.selectById(row.getMaterialTypeId());
            Map<String, Object> doc = toDocument(row, type);
            esClient.put()
                    .uri("/{index}/_doc/{id}?refresh=true", indexName(), row.getId())
                    .contentType(JSON_UTF8)
                    .body(toUtf8Bytes(toJson(doc)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("增量同步物料 [id={}] 到 Elasticsearch 失败：{}", materialId, ex.getMessage());
        }
    }

    public void deleteByIdQuietly(long materialId) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            esClient.delete()
                    .uri("/{index}/_doc/{id}?refresh=true", indexName(), materialId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // already absent in ES
        } catch (Exception ex) {
            log.warn("从 Elasticsearch 删除物料 [id={}] 失败：{}", materialId, ex.getMessage());
        }
    }

    public void syncByMaterialTypeQuietly(long materialTypeId) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            List<Material> rows = materialMapper.selectList(
                    Wrappers.<Material>lambdaQuery().eq(Material::getMaterialTypeId, materialTypeId)
            );
            if (rows.isEmpty()) {
                return;
            }
            if (!indexExists()) {
                createIndexWithIkMapping();
            }
            Map<Long, MaterialType> typeMap = loadTypeMap(rows);
            for (int i = 0; i < rows.size(); i += BULK_BATCH_SIZE) {
                List<Material> batch = rows.subList(i, Math.min(i + BULK_BATCH_SIZE, rows.size()));
                bulkIndexBatch(batch, typeMap);
            }
            refreshIndex();
        } catch (Exception ex) {
            log.warn("按物料种类 [typeId={}] 批量同步 Elasticsearch 失败：{}", materialTypeId, ex.getMessage());
        }
    }

    Map<String, Object> buildSearchBody(MaterialFilter filter, int page, int size) {
        Map<String, Object> root = new LinkedHashMap<>();
        int safePage = Math.max(page, 1);
        int safeSize = Math.max(size, 1);
        root.put("from", (safePage - 1) * safeSize);
        root.put("size", safeSize);
        root.put("track_total_hits", true);
        root.put("_source", false);

        List<Map<String, Object>> filters = new ArrayList<>();
        if (StringUtils.hasText(filter.majorCategory())) {
            filters.add(Map.of("term", Map.of("majorCategory", filter.majorCategory().strip())));
        }
        if (filter.materialTypeId() != null) {
            filters.add(Map.of("term", Map.of("materialTypeId", filter.materialTypeId())));
        }
        if (filter.planningLevel() != null) {
            filters.add(Map.of("term", Map.of("planningLevel", filter.planningLevel().name())));
        }
        if (filter.disabled() != null) {
            filters.add(Map.of("term", Map.of("disabled", filter.disabled())));
        }

        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        Map<String, Object> boolQuery = new LinkedHashMap<>();
        if (!filters.isEmpty()) {
            boolQuery.put("filter", filters);
        }

        if (!keyword.isEmpty()) {
            String lower = keyword.toLowerCase(Locale.ROOT);
            List<Map<String, Object>> should = new ArrayList<>();
            should.add(Map.of("term", Map.of("code.keyword", Map.of("value", lower, "boost", 10.0))));
            should.add(Map.of("prefix", Map.of("code.keyword", Map.of("value", lower, "boost", 6.0))));
            should.add(Map.of("wildcard", Map.of("code.keyword", Map.of(
                    "value", "*" + escapeWildcard(lower) + "*",
                    "boost", 4.0
            ))));
            should.add(Map.of("multi_match", Map.of(
                    "query", keyword,
                    "fields", SEARCH_FIELDS,
                    "type", "best_fields",
                    "operator", "and",
                    "boost", 3.0
            )));
            should.add(Map.of("multi_match", Map.of(
                    "query", keyword,
                    "fields", SEARCH_FIELDS,
                    "type", "best_fields",
                    "minimum_should_match", "60%",
                    "boost", 1.0
            )));

            Map<String, Object> keywordBool = new LinkedHashMap<>();
            keywordBool.put("should", should);
            keywordBool.put("minimum_should_match", 1);
            boolQuery.put("must", List.of(Map.of("bool", keywordBool)));

            root.put("sort", List.of(
                    Map.of("_score", Map.of("order", "desc")),
                    Map.of("code.raw", Map.of("order", "asc"))
            ));
        } else {
            root.put("sort", List.of(Map.of("code.raw", Map.of("order", "asc"))));
        }

        root.put("query", Map.of("bool", boolQuery));
        return root;
    }

    Map<String, Object> buildIndexDefinition() {
        Map<String, Object> settings = Map.of(
                "number_of_shards", 1,
                "number_of_replicas", 0,
                "analysis", Map.of(
                        "normalizer", Map.of(
                                "lowercase_normalizer", Map.of(
                                        "type", "custom",
                                        "filter", List.of("lowercase")
                                )
                        )
                )
        );

        Map<String, Object> propertiesMap = new LinkedHashMap<>();
        propertiesMap.put("id", Map.of("type", "long"));
        propertiesMap.put("materialTypeId", Map.of("type", "long"));
        propertiesMap.put("materialTypeCode", Map.of("type", "keyword", "normalizer", "lowercase_normalizer"));
        propertiesMap.put("materialTypeName", ikTextWithKeyword());
        propertiesMap.put("majorCategory", Map.of("type", "keyword"));
        propertiesMap.put("code", Map.of(
                "type", "text",
                "analyzer", "ik_max_word",
                "search_analyzer", "ik_smart",
                "fields", Map.of(
                        "keyword", Map.of("type", "keyword", "normalizer", "lowercase_normalizer"),
                        "raw", Map.of("type", "keyword")
                )
        ));
        propertiesMap.put("description", ikText());
        propertiesMap.put("edgeToEdgeWidth", ikTextWithKeyword());
        propertiesMap.put("cuttableWidth", ikTextWithKeyword());
        propertiesMap.put("composition", ikText());
        propertiesMap.put("gramWeight", ikTextWithKeyword());
        propertiesMap.put("specification", ikText());
        propertiesMap.put("zipperBrand", ikTextWithKeyword());
        propertiesMap.put("zipperMaterial", ikTextWithKeyword());
        propertiesMap.put("detailDescription", ikText());
        propertiesMap.put("attributesText", ikText());
        propertiesMap.put("planningLevel", Map.of("type", "keyword"));
        propertiesMap.put("disabled", Map.of("type", "boolean"));
        propertiesMap.put("updatedBy", Map.of("type", "keyword"));
        propertiesMap.put("updatedAt", Map.of("type", "keyword"));

        Map<String, Object> definition = new LinkedHashMap<>();
        definition.put("settings", settings);
        definition.put("mappings", Map.of("properties", propertiesMap));
        return definition;
    }

    Map<String, Object> toDocument(Material row, MaterialType type) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("id", row.getId());
        doc.put("materialTypeId", row.getMaterialTypeId());
        doc.put("materialTypeCode", type != null ? safeText(type.getCode()) : "");
        doc.put("materialTypeName", type != null ? safeText(type.getName()) : "");
        doc.put("majorCategory", type != null && "01".equals(type.getMajorCategory()) ? "01" : "02");
        doc.put("code", safeText(row.getCode()));
        doc.put("description", safeText(row.getDescription()));
        doc.put("edgeToEdgeWidth", safeText(row.getEdgeToEdgeWidth()));
        doc.put("cuttableWidth", safeText(row.getCuttableWidth()));
        doc.put("composition", safeText(row.getComposition()));
        doc.put("gramWeight", safeText(row.getGramWeight()));
        doc.put("specification", safeText(row.getSpecification()));
        doc.put("zipperBrand", safeText(row.getZipperBrand()));
        doc.put("zipperMaterial", safeText(row.getZipperMaterial()));
        doc.put("detailDescription", safeText(row.getDetailDescription()));
        doc.put("attributesText", extractAttributesText(row.getAttributesJson()));
        doc.put("planningLevel", row.getPlanningLevel() != null ? row.getPlanningLevel().name() : "");
        doc.put("disabled", Boolean.TRUE.equals(row.getDisabled()));
        doc.put("updatedBy", safeText(row.getUpdatedBy()));
        doc.put("updatedAt", row.getUpdatedAt() != null ? row.getUpdatedAt().format(ISO_DATE_TIME) : "");
        return doc;
    }

    private boolean indexExists() {
        try {
            ResponseEntity<Void> response = esClient.head()
                    .uri("/{index}", indexName())
                    .retrieve()
                    .toBodilessEntity();
            return response.getStatusCode().is2xxSuccessful();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                return false;
            }
            throw ex;
        }
    }

    private void createIndexWithIkMapping() {
        esClient.put()
                .uri("/{index}", indexName())
                .contentType(JSON_UTF8)
                .body(toUtf8Bytes(toJson(buildIndexDefinition())))
                .retrieve()
                .toBodilessEntity();
    }

    private void deleteIndex() {
        try {
            esClient.delete()
                    .uri("/{index}", indexName())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // index already deleted
        }
    }

    private void refreshIndex() {
        esClient.post()
                .uri("/{index}/_refresh", indexName())
                .retrieve()
                .toBodilessEntity();
    }

    private long documentCount() {
        String responseJson = esClient.get()
                .uri("/{index}/_count", indexName())
                .retrieve()
                .body(String.class);
        try {
            return objectMapper.readTree(responseJson).path("count").asLong(0);
        } catch (JsonProcessingException ex) {
            return 0;
        }
    }

    private boolean checkIkAnalyzer() {
        try {
            String responseJson = esClient.post()
                    .uri("/_analyze")
                    .contentType(JSON_UTF8)
                    .body(toUtf8Bytes(toJson(Map.of("analyzer", "ik_max_word", "text", "纯棉斜纹"))))
                    .retrieve()
                    .body(String.class);
            JsonNode tokens = objectMapper.readTree(responseJson).path("tokens");
            return tokens.isArray() && !tokens.isEmpty();
        } catch (Exception ex) {
            return false;
        }
    }

    private void bulkIndexBatch(List<Material> batch, Map<Long, MaterialType> typeMap) {
        StringBuilder ndjson = new StringBuilder();
        String idx = indexName();
        for (Material row : batch) {
            MaterialType type = row.getMaterialTypeId() == null ? null : typeMap.get(row.getMaterialTypeId());
            ndjson.append(toJson(Map.of("index", Map.of("_index", idx, "_id", String.valueOf(row.getId()))))).append('\n');
            ndjson.append(toJson(toDocument(row, type))).append('\n');
        }
        String responseJson = esClient.post()
                .uri("/_bulk")
                .contentType(NDJSON_UTF8)
                .body(toUtf8Bytes(ndjson.toString()))
                .retrieve()
                .body(String.class);
        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (root.path("errors").asBoolean(false)) {
                StringBuilder detail = new StringBuilder();
                int shown = 0;
                for (JsonNode item : root.path("items")) {
                    JsonNode err = item.path("index").path("error");
                    if (!err.isMissingNode() && shown < 3) {
                        detail.append("[id=").append(item.path("index").path("_id").asText())
                                .append("] ").append(err.path("type").asText())
                                .append(": ").append(err.path("reason").asText()).append("; ");
                        shown++;
                    }
                }
                log.error("Elasticsearch 批量写入部分失败：{}", detail);
                throw new BizException("Elasticsearch 批量写入部分失败：" + detail);
            }
        } catch (JsonProcessingException ex) {
            throw new BizException("解析 Elasticsearch 批量写入响应失败");
        }
    }

    private Map<Long, MaterialType> loadTypeMap(List<Material> rows) {
        Set<Long> typeIds = rows.stream()
                .map(Material::getMaterialTypeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (typeIds.isEmpty()) {
            return Map.of();
        }
        return materialTypeMapper.selectByIds(typeIds).stream()
                .collect(Collectors.toMap(MaterialType::getId, Function.identity()));
    }

    private String extractAttributesText(String attributesJson) {
        if (!StringUtils.hasText(attributesJson)) {
            return "";
        }
        try {
            Map<String, String> attrs = objectMapper.readValue(attributesJson, MAP_TYPE);
            return attrs.values().stream()
                    .filter(StringUtils::hasText)
                    .map(String::strip)
                    .collect(Collectors.joining(" "));
        } catch (JsonProcessingException ex) {
            return "";
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BizException("序列化 Elasticsearch 请求失败");
        }
    }

    private static byte[] toUtf8Bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

    private String indexName() {
        return StringUtils.hasText(properties.getIndexName()) ? properties.getIndexName().strip() : "ppl_erp_materials";
    }

    private static Map<String, Object> ikText() {
        return Map.of(
                "type", "text",
                "analyzer", "ik_max_word",
                "search_analyzer", "ik_smart"
        );
    }

    private static Map<String, Object> ikTextWithKeyword() {
        return Map.of(
                "type", "text",
                "analyzer", "ik_max_word",
                "search_analyzer", "ik_smart",
                "fields", Map.of("keyword", Map.of("type", "keyword"))
        );
    }

    private static String safeText(String value) {
        return value == null ? "" : value.strip();
    }

    private static String escapeWildcard(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("*", "\\*")
                .replace("?", "\\?");
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
