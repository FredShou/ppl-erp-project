package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SizeConfigFilter;
import com.ppl.erp.dto.SizeConfigForm;
import com.ppl.erp.entity.SizeConfig;
import com.ppl.erp.mapper.SizeConfigMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SizeConfigServiceTest {

    @Test
    void createRejectsDuplicateGroupAndCode() {
        SizeConfigMapper mapper = mock(SizeConfigMapper.class);
        when(mapper.insert(any(SizeConfig.class))).thenThrow(new DuplicateKeyException("dup"));

        SizeConfigService service = new SizeConfigService(mapper);

        assertThatThrownBy(() -> service.create(new SizeConfigForm("A", "XS", 4)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("尺码已存在");
    }

    @Test
    void listGroupsReturnsDistinctOrderedCodes() {
        SizeConfigMapper mapper = mock(SizeConfigMapper.class);

        SizeConfig a1 = new SizeConfig();
        a1.setGroupCode("A");
        SizeConfig a2 = new SizeConfig();
        a2.setGroupCode("A");
        SizeConfig b1 = new SizeConfig();
        b1.setGroupCode("B");

        when(mapper.selectList(any())).thenReturn(List.of(a1, a2, b1));

        List<String> groups = new SizeConfigService(mapper).listGroups();
        assertThat(groups).containsExactly("A", "B");
    }

    @Test
    void exportFormatsCsvColumns() {
        SizeConfigMapper mapper = mock(SizeConfigMapper.class);

        SizeConfig row = new SizeConfig();
        row.setId(1L);
        row.setGroupCode("A");
        row.setCode("XS/S");
        row.setSeqNo(8);
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 4, 9, 23, 16, 56));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = new SizeConfigService(mapper).export(new SizeConfigFilter(null, null, null));
        assertThat(csv).startsWith("\uFEFF组合,尺码,序列号,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"A\",\"XS/S\",8,否,2026-04-09 23:16:56");
    }
}
