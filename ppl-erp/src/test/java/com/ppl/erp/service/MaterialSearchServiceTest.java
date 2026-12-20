package com.ppl.erp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.config.ElasticsearchProperties;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.entity.Material;
import com.ppl.erp.entity.MaterialPlanningLevel;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.mapper.MaterialMapper;
import com.ppl.erp.mapper.MaterialTypeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class MaterialSearchServiceTest {

    private MaterialSearchService searchService;

    @BeforeEach
    void setUp() {
        ElasticsearchProperties props = new ElasticsearchProperties();
        props.setEnabled(true);
        props.setIndexName("ppl_erp_materials");
        searchService = new MaterialSearchService(
                mock(RestClient.class),
                props,
                mock(MaterialMapper.class),
                mock(MaterialTypeMapper.class),
                new ObjectMapper()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void indexDefinitionConfiguresIkAnalyzersAndNormalizer() {
        Map<String, Object> def = searchService.buildIndexDefinition();
        Map<String, Object> mappings = (Map<String, Object>) def.get("mappings");
        Map<String, Object> properties = (Map<String, Object>) mappings.get("properties");

        Map<String, Object> desc = (Map<String, Object>) properties.get("description");
        assertThat(desc)
                .containsEntry("type", "text")
                .containsEntry("analyzer", "ik_max_word")
                .containsEntry("search_analyzer", "ik_smart");

        Map<String, Object> spec = (Map<String, Object>) properties.get("specification");
        assertThat(spec)
                .containsEntry("analyzer", "ik_max_word")
                .containsEntry("search_analyzer", "ik_smart");

        assertThat(properties).containsKeys("zipperBrand", "zipperMaterial");

        Map<String, Object> code = (Map<String, Object>) properties.get("code");
        Map<String, Object> codeFields = (Map<String, Object>) code.get("fields");
        assertThat(codeFields).containsKeys("keyword", "raw");
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchBodyBuildsIkMultiMatchAndFilters() {
        MaterialFilter filter = new MaterialFilter("TC鱼骨纹", "01", 10L, MaterialPlanningLevel.WORK_ORDER, false);
        Map<String, Object> body = searchService.buildSearchBody(filter, 2, 20);

        assertThat(body.get("from")).isEqualTo(20);
        assertThat(body.get("size")).isEqualTo(20);
        assertThat(body.get("track_total_hits")).isEqualTo(true);

        List<Map<String, Object>> sort = (List<Map<String, Object>>) body.get("sort");
        assertThat(sort).hasSize(2);
        assertThat(sort.get(0)).containsKey("_score");

        Map<String, Object> query = (Map<String, Object>) body.get("query");
        Map<String, Object> bool = (Map<String, Object>) query.get("bool");
        List<Map<String, Object>> filters = (List<Map<String, Object>>) bool.get("filter");
        assertThat(filters).hasSize(4);
        assertThat(bool).containsKey("must");
    }

    @Test
    void toDocumentMapsAttributesTextAndMaterialTypeFields() {
        Material row = new Material();
        row.setId(5L);
        row.setMaterialTypeId(10L);
        row.setCode("WO-0005");
        row.setDescription("TC鱼骨纹袋布");
        row.setComposition("65T 35C");
        row.setGramWeight("115g");
        row.setZipperBrand("YKK");
        row.setZipperMaterial("尼龙");
        row.setAttributesJson("{\"attr1\":\"高密\",\"attr2\":\"环保染色\"}");
        row.setPlanningLevel(MaterialPlanningLevel.WORK_ORDER);
        row.setDisabled(false);
        row.setUpdatedBy("admin");
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 9, 45, 0));

        MaterialType type = new MaterialType();
        type.setId(10L);
        type.setCode("WO");
        type.setName("梭织");
        type.setMajorCategory("01");

        Map<String, Object> doc = searchService.toDocument(row, type);
        assertThat(doc.get("code")).isEqualTo("WO-0005");
        assertThat(doc.get("majorCategory")).isEqualTo("01");
        assertThat(doc.get("materialTypeName")).isEqualTo("梭织");
        assertThat(doc.get("zipperBrand")).isEqualTo("YKK");
        assertThat(doc.get("zipperMaterial")).isEqualTo("尼龙");
        assertThat(doc.get("attributesText").toString()).contains("高密", "环保染色");
    }
}
