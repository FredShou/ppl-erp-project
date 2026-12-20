package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.RemarkCodeFilter;
import com.ppl.erp.dto.RemarkCodeForm;
import com.ppl.erp.dto.RemarkTypeFilter;
import com.ppl.erp.entity.RemarkCode;
import com.ppl.erp.entity.RemarkType;
import com.ppl.erp.mapper.RemarkCodeMapper;
import com.ppl.erp.mapper.RemarkTypeMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RemarkServiceTest {

    @Test
    void remarkTypeDeleteBlockedWhenRemarkCodesExist() {
        RemarkTypeMapper typeMapper = mock(RemarkTypeMapper.class);
        RemarkCodeMapper codeMapper = mock(RemarkCodeMapper.class);
        when(codeMapper.selectCount(any())).thenReturn(2L);

        RemarkTypeService service = new RemarkTypeService(typeMapper, codeMapper);

        assertThatThrownBy(() -> service.delete(10L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已维护备注代码");
    }

    @Test
    void remarkTypeExportFormatsCsvColumns() {
        RemarkTypeMapper typeMapper = mock(RemarkTypeMapper.class);
        RemarkCodeMapper codeMapper = mock(RemarkCodeMapper.class);

        RemarkType row = new RemarkType();
        row.setId(1L);
        row.setCategory(RemarkType.CATEGORY_SYSTEM);
        row.setCode("FMRMK");
        row.setDescription("船期备注");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 4, 9, 23, 0, 0));
        when(typeMapper.selectList(any())).thenReturn(List.of(row));

        String csv = new RemarkTypeService(typeMapper, codeMapper).export(new RemarkTypeFilter(null, null, null));
        assertThat(csv).startsWith("\uFEFF类型,代码,描述,禁止,最后修改日期\r\n");
        assertThat(csv).contains("\"SYSTEM\",\"FMRMK\",\"船期备注\",否,2026-04-09 23:00:00");
    }

    @Test
    void remarkCodeListTypesCountsCodesPerType() {
        RemarkTypeMapper typeMapper = mock(RemarkTypeMapper.class);
        RemarkCodeMapper codeMapper = mock(RemarkCodeMapper.class);

        RemarkType sysType = new RemarkType();
        sysType.setId(18L);
        sysType.setCategory(RemarkType.CATEGORY_SYSTEM);
        sysType.setCode("FMRMK");
        sysType.setDescription("船期备注");
        sysType.setDisabled(false);

        RemarkType instType = new RemarkType();
        instType.setId(1L);
        instType.setCategory(RemarkType.CATEGORY_PRDT_INST);
        instType.setCode("01");
        instType.setDescription("客人要求");
        instType.setDisabled(false);

        RemarkCode c1 = new RemarkCode();
        c1.setRemarkTypeId(18L);
        RemarkCode c2 = new RemarkCode();
        c2.setRemarkTypeId(18L);

        when(typeMapper.selectList(any())).thenReturn(List.of(instType, sysType));
        when(codeMapper.selectList(any())).thenReturn(List.of(c1, c2));

        var options = new RemarkCodeService(codeMapper, typeMapper).listTypes();
        assertThat(options).hasSize(2);
        assertThat(options.get(0).code()).isEqualTo("01");
        assertThat(options.get(0).codeCount()).isEqualTo(0L);
        assertThat(options.get(1).code()).isEqualTo("FMRMK");
        assertThat(options.get(1).codeCount()).isEqualTo(2L);
    }

    @Test
    void remarkCodeCreateRejectsDisabledTypeAndDuplicateCode() {
        RemarkTypeMapper typeMapper = mock(RemarkTypeMapper.class);
        RemarkCodeMapper codeMapper = mock(RemarkCodeMapper.class);

        RemarkType disabledType = new RemarkType();
        disabledType.setId(1L);
        disabledType.setDisabled(true);
        when(typeMapper.selectById(1L)).thenReturn(disabledType);

        RemarkCodeService service = new RemarkCodeService(codeMapper, typeMapper);
        assertThatThrownBy(() -> service.create(new RemarkCodeForm(1L, "A01", "示例备注")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已禁止");

        RemarkType activeType = new RemarkType();
        activeType.setId(2L);
        activeType.setDisabled(false);
        when(typeMapper.selectById(2L)).thenReturn(activeType);
        when(codeMapper.insert(any(RemarkCode.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> service.create(new RemarkCodeForm(2L, "A01", "示例备注")))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("代码已存在");
    }

    @Test
    void remarkCodeExportFormatsCsvColumns() {
        RemarkTypeMapper typeMapper = mock(RemarkTypeMapper.class);
        RemarkCodeMapper codeMapper = mock(RemarkCodeMapper.class);

        RemarkType type = new RemarkType();
        type.setId(18L);
        type.setCode("FMRMK");
        type.setDescription("船期备注");

        RemarkCode code = new RemarkCode();
        code.setId(100L);
        code.setRemarkTypeId(18L);
        code.setCode("SH01");
        code.setContent("走海运拼箱");
        code.setUpdatedAt(LocalDateTime.of(2026, 4, 10, 9, 30, 0));

        when(typeMapper.selectList(any())).thenReturn(List.of(type));
        when(codeMapper.selectList(any())).thenReturn(List.of(code));

        String csv = new RemarkCodeService(codeMapper, typeMapper).export(new RemarkCodeFilter(18L, null));
        assertThat(csv).startsWith("\uFEFF备注类型,代码,备注,最后修改日期\r\n");
        assertThat(csv).contains("\"船期备注 (FMRMK)\",\"SH01\",\"走海运拼箱\",2026-04-10 09:30:00");
    }
}
