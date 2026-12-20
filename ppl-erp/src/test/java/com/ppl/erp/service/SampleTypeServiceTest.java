package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SampleTypeFilter;
import com.ppl.erp.dto.SampleTypeForm;
import com.ppl.erp.entity.SampleType;
import com.ppl.erp.mapper.SampleTypeMapper;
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

class SampleTypeServiceTest {

    @Test
    void createRejectsDuplicateCode() {
        SampleTypeMapper mapper = mock(SampleTypeMapper.class);
        when(mapper.insert(any(SampleType.class))).thenThrow(new DuplicateKeyException("dup"));

        SampleTypeService service = new SampleTypeService(mapper);

        assertThatThrownBy(() -> service.create(new SampleTypeForm("01", "头样|款式样")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("样板类型代码已存在");
    }

    @Test
    void deleteRejectsReferencedSampleType() {
        SampleTypeMapper mapper = mock(SampleTypeMapper.class);
        when(mapper.deleteById(1L)).thenThrow(new DataIntegrityViolationException("fk"));

        SampleTypeService service = new SampleTypeService(mapper);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已被引用");
    }

    @Test
    void exportFormatsCsvColumns() {
        SampleTypeMapper mapper = mock(SampleTypeMapper.class);

        SampleType row = new SampleType();
        row.setId(1L);
        row.setCode("12");
        row.setDescription("船样");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 15, 15, 30, 0));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = new SampleTypeService(mapper).export(new SampleTypeFilter(null, null));
        assertThat(csv).startsWith("\uFEFF代码,描述,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"12\",\"船样\",否,2026-12-15 15:30:00");
    }
}
