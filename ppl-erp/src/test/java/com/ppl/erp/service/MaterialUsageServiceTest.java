package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialUsageFilter;
import com.ppl.erp.dto.MaterialUsageForm;
import com.ppl.erp.entity.MaterialUsage;
import com.ppl.erp.mapper.MaterialUsageMapper;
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

class MaterialUsageServiceTest {

    @Test
    void createRejectsDuplicateName() {
        MaterialUsageMapper mapper = mock(MaterialUsageMapper.class);
        when(mapper.insert(any(MaterialUsage.class))).thenThrow(new DuplicateKeyException("dup"));

        MaterialUsageService service = new MaterialUsageService(mapper);

        assertThatThrownBy(() -> service.create(new MaterialUsageForm("面料")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("物料用途已存在");
    }

    @Test
    void deleteRejectsReferencedUsage() {
        MaterialUsageMapper mapper = mock(MaterialUsageMapper.class);
        when(mapper.deleteById(1L)).thenThrow(new DataIntegrityViolationException("fk"));

        MaterialUsageService service = new MaterialUsageService(mapper);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已被引用");
    }

    @Test
    void exportFormatsCsvColumns() {
        MaterialUsageMapper mapper = mock(MaterialUsageMapper.class);

        MaterialUsage row = new MaterialUsage();
        row.setId(1L);
        row.setName("前中拉链-开口");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 7, 9, 0, 0));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = new MaterialUsageService(mapper).export(new MaterialUsageFilter(null, null));
        assertThat(csv).startsWith("\uFEFF用途,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"前中拉链-开口\",否,2026-12-07 09:00:00");
    }
}
