package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PortFilter;
import com.ppl.erp.dto.PortForm;
import com.ppl.erp.entity.Port;
import com.ppl.erp.mapper.PortMapper;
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

class PortServiceTest {

    @Test
    void createRejectsDuplicateCode() {
        PortMapper mapper = mock(PortMapper.class);
        when(mapper.insert(any(Port.class))).thenThrow(new DuplicateKeyException("dup"));

        PortService service = new PortService(mapper);

        assertThatThrownBy(() -> service.create(new PortForm("SHA", "上海")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("港口代码已存在");
    }

    @Test
    void deleteRejectsReferencedPort() {
        PortMapper mapper = mock(PortMapper.class);
        when(mapper.deleteById(1L)).thenThrow(new DataIntegrityViolationException("fk"));

        PortService service = new PortService(mapper);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已被引用");
    }

    @Test
    void exportFormatsCsvColumns() {
        PortMapper mapper = mock(PortMapper.class);

        Port row = new Port();
        row.setId(1L);
        row.setCode("AH");
        row.setName("安徽省");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 4, 16, 55, 17));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = new PortService(mapper).export(new PortFilter(null, null));
        assertThat(csv).startsWith("\uFEFF代码,名称,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"AH\",\"安徽省\",否,2026-12-04 16:55:17");
    }
}
