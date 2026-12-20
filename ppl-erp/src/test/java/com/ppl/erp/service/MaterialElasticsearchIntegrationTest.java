package com.ppl.erp.service;

import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.mapper.MaterialMapper;
import com.ppl.erp.vo.MaterialEsStatusVO;
import com.ppl.erp.vo.MaterialEsSyncVO;
import com.ppl.erp.vo.MaterialPage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MaterialElasticsearchIntegrationTest {

    @Autowired
    private MaterialSearchService searchService;

    @Autowired
    private MaterialService materialService;

    @Autowired
    private MaterialMapper materialMapper;

    @Test
    void syncsAllMaterialsToElasticsearchAndSearchesWithIkAnalyzer() {
        MaterialEsStatusVO initialStatus = searchService.status();
        Assumptions.assumeTrue(initialStatus.connected() && initialStatus.ikAvailable(),
                "跳过集成测试：本地 Elasticsearch 或 IK 分词插件未就绪");

        long dbCount = materialMapper.selectCount(null);
        MaterialEsSyncVO syncResult = searchService.syncAll(true);

        assertThat(syncResult.rebuilt()).isTrue();
        assertThat(syncResult.syncedCount()).isEqualTo(dbCount);

        MaterialEsStatusVO afterStatus = searchService.status();
        assertThat(afterStatus.indexExists()).isTrue();
        assertThat(afterStatus.documentCount()).isEqualTo(dbCount);

        if (dbCount > 0) {
            MaterialPage allPage = materialService.list(new MaterialFilter("", null, null, null, null), 1, 20);
            assertThat(allPage.total()).isEqualTo(dbCount);
            assertThat(allPage.records()).isNotEmpty();

            String firstCode = allPage.records().get(0).code();
            MaterialPage byCode = materialService.list(new MaterialFilter(firstCode.toLowerCase(), null, null, null, null), 1, 20);
            assertThat(byCode.records()).isNotEmpty();
            assertThat(byCode.records().get(0).code()).isEqualTo(firstCode);

            MaterialPage byIkChinese = materialService.list(new MaterialFilter("尼龙植绒", "01", null, null, null), 1, 20);
            assertThat(byIkChinese.records()).isNotEmpty();
        }
    }
}
