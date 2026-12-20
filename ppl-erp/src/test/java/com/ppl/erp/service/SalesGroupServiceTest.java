package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SalesGroupFilter;
import com.ppl.erp.dto.SalesGroupForm;
import com.ppl.erp.entity.SalesGroup;
import com.ppl.erp.mapper.SalesGroupMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SalesGroupServiceTest {

    @Test
    void createRejectsDuplicateCode() {
        SalesGroupMapper mapper = mock(SalesGroupMapper.class);
        when(mapper.insert(any(SalesGroup.class))).thenThrow(new DuplicateKeyException("dup"));

        SalesGroupService service = new SalesGroupService(mapper);

        assertThatThrownBy(() -> service.create(new SalesGroupForm("T1", "日本科")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("销售分组代码已存在");
    }

    @Test
    void deleteRejectsReferencedSalesGroup() {
        SalesGroupMapper mapper = mock(SalesGroupMapper.class);
        when(mapper.deleteById(1L)).thenThrow(new DataIntegrityViolationException("fk"));

        SalesGroupService service = new SalesGroupService(mapper);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已被引用");
    }

    @Test
    void exportFormatsCsvColumns() {
        SalesGroupMapper mapper = mock(SalesGroupMapper.class);

        SalesGroup row = new SalesGroup();
        row.setId(1L);
        row.setCode("T1");
        row.setDescription("日本科");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 4, 9, 23, 16, 56));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = new SalesGroupService(mapper).export(new SalesGroupFilter(null, null));
        assertThat(csv).startsWith("\uFEFF代码,描述,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"T1\",\"日本科\",否,2026-04-09 23:16:56");
    }
}
