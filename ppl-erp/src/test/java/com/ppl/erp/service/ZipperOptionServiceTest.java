package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ZipperOptionFilter;
import com.ppl.erp.dto.ZipperOptionForm;
import com.ppl.erp.entity.ZipperOption;
import com.ppl.erp.entity.ZipperOptionType;
import com.ppl.erp.mapper.ZipperOptionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ZipperOptionServiceTest {

    private ZipperOptionMapper mapper;
    private ZipperOptionService service;

    @BeforeEach
    void setUp() {
        mapper = mock(ZipperOptionMapper.class);
        service = new ZipperOptionService(mapper);
    }

    @Test
    void createTrimsFieldsAndPersistsZipperOption() {
        service.create(new ZipperOptionForm(ZipperOptionType.SLIDER, "  DAL  ", 7, "  常用拉头  "));

        ArgumentCaptor<ZipperOption> captor = ArgumentCaptor.forClass(ZipperOption.class);
        verify(mapper).insert(captor.capture());
        ZipperOption saved = captor.getValue();
        assertThat(saved.getOptionType()).isEqualTo(ZipperOptionType.SLIDER);
        assertThat(saved.getValue()).isEqualTo("DAL");
        assertThat(saved.getSortOrder()).isEqualTo(7);
        assertThat(saved.getRemark()).isEqualTo("常用拉头");
        assertThat(saved.getDisabled()).isFalse();
    }

    @Test
    void createThrowsFriendlyErrorOnDuplicate() {
        when(mapper.insert(any(ZipperOption.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> service.create(new ZipperOptionForm(ZipperOptionType.TEETH_COLOR, "青古铜", 1, "")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("拉齿颜色已存在");
    }

    @Test
    void listEnabledValuesReturnsNonBlankValues() {
        ZipperOption a = new ZipperOption();
        a.setOptionType(ZipperOptionType.TEETH_COLOR);
        a.setValue("青古铜");
        ZipperOption b = new ZipperOption();
        b.setOptionType(ZipperOptionType.TEETH_COLOR);
        b.setValue("红古铜");
        when(mapper.selectList(any())).thenReturn(List.of(a, b));

        assertThat(service.listEnabledValues(ZipperOptionType.TEETH_COLOR))
                .containsExactly("青古铜", "红古铜");
    }

    @Test
    void exportFormatsCsvWithHeaders() {
        ZipperOption row = new ZipperOption();
        row.setOptionType(ZipperOptionType.SLIDER);
        row.setValue("DA8");
        row.setSortOrder(2);
        row.setRemark("金属拉头");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 13, 45, 0));
        when(mapper.selectList(any())).thenReturn(List.of(row));

        String csv = service.export(new ZipperOptionFilter("", ZipperOptionType.SLIDER, false));
        assertThat(csv).contains("类型,名称,排序号,备注,状态,最后修改日期");
        assertThat(csv).contains("\"拉头\",\"DA8\",2,\"金属拉头\",已启用");
    }

    @Test
    void reorderUpdatesSortOrderForMovedItems() {
        ZipperOption a = new ZipperOption();
        a.setId(1L);
        a.setOptionType(ZipperOptionType.BRAND);
        a.setValue("YKK");
        a.setSortOrder(1);
        ZipperOption b = new ZipperOption();
        b.setId(2L);
        b.setOptionType(ZipperOptionType.BRAND);
        b.setValue("RIRI");
        b.setSortOrder(2);
        ZipperOption c = new ZipperOption();
        c.setId(3L);
        c.setOptionType(ZipperOptionType.BRAND);
        c.setValue("Lampo");
        c.setSortOrder(3);
        when(mapper.selectList(any())).thenReturn(List.of(a, b, c));

        service.reorder(ZipperOptionType.BRAND, List.of(3L, 1L, 2L));

        ArgumentCaptor<ZipperOption> captor = ArgumentCaptor.forClass(ZipperOption.class);
        verify(mapper, org.mockito.Mockito.times(3)).updateById(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(ZipperOption::getId, ZipperOption::getSortOrder)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(3L, 1),
                        org.assertj.core.groups.Tuple.tuple(1L, 2),
                        org.assertj.core.groups.Tuple.tuple(2L, 3)
                );
    }
}
