package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialTypeFilter;
import com.ppl.erp.dto.MaterialTypeForm;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.mapper.MaterialTypeMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MaterialTypeServiceTest {

    @Test
    void treeBuildsTwoLevelsAndPreservesAncestorsWhenFiltered() {
        MaterialTypeMapper mapper = mock(MaterialTypeMapper.class);
        MaterialType wo = node(1L, null, 1, 1, "WO", "WO", "梭织", "01");
        MaterialType fla = node(2L, null, 1, 2, "FL-A", "", "A类辅料", "02");
        MaterialType th = node(11L, 2L, 2, 1, "TH", "TH", "缝线", "02");
        MaterialType zp = node(12L, 2L, 2, 2, "ZP", "ZP", "拉链", "02");
        when(mapper.selectList(any())).thenReturn(List.of(wo, fla, th, zp));

        MaterialTypeService service = new MaterialTypeService(mapper);
        var full = service.tree(new MaterialTypeFilter(null, null, null, null));
        assertThat(full.total()).isEqualTo(4);
        assertThat(full.level1Count()).isEqualTo(2);
        assertThat(full.level2Count()).isEqualTo(2);
        assertThat(full.level3Count()).isEqualTo(0);
        assertThat(full.records()).hasSize(2);
        assertThat(full.records().get(1).children()).hasSize(2);
        assertThat(full.records().get(1).children().get(0).pathName())
                .isEqualTo("A类辅料 / 缝线");

        var filtered = service.tree(new MaterialTypeFilter("拉链", null, null, null));
        assertThat(filtered.total()).isEqualTo(1);
        assertThat(filtered.records()).hasSize(1);
        assertThat(filtered.records().get(0).matched()).isFalse();
        assertThat(filtered.records().get(0).children()).hasSize(1);
        assertThat(filtered.records().get(0).children().get(0).code()).isEqualTo("ZP");
        assertThat(filtered.records().get(0).children().get(0).matched()).isTrue();
    }

    @Test
    void createAutoGeneratesNextSortOrderAndRejectsThirdLevelChild() {
        MaterialTypeMapper mapper = mock(MaterialTypeMapper.class);
        MaterialType existing1 = node(1L, null, 1, 3, "WO", "WO", "梭织", "01");
        MaterialType existing2 = node(2L, null, 1, 5, "KN", "KN", "针织", "01");
        when(mapper.selectList(any())).thenReturn(List.of(existing1, existing2));

        MaterialTypeService service = new MaterialTypeService(mapper);
        MaterialTypeForm createForm = new MaterialTypeForm(
                null, null, "LN", "LN", "粘衬", "Lining", "01", false
        );
        service.create(createForm);

        ArgumentCaptor<MaterialType> captor = ArgumentCaptor.forClass(MaterialType.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getLevel()).isEqualTo(1);
        assertThat(captor.getValue().getSortOrder()).isEqualTo(6);
        assertThat(captor.getValue().getCodePrefix()).isEqualTo("LN");

        MaterialType level2 = node(11L, 2L, 2, 1, "TH", "TH", "缝线", "02");
        when(mapper.selectById(11L)).thenReturn(level2);
        MaterialTypeForm thirdLevelForm = new MaterialTypeForm(
                11L, null, "TH-SUB", "TH", "三级测试", "", "02", false
        );
        assertThatThrownBy(() -> service.create(thirdLevelForm))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("两级分类");
    }

    @Test
    void reorderUpdatesSiblingsAndRejectsCrossParentIds() {
        MaterialTypeMapper mapper = mock(MaterialTypeMapper.class);
        MaterialType a = node(1L, null, 1, 1, "WO", "WO", "梭织", "01");
        MaterialType b = node(2L, null, 1, 2, "KN", "KN", "针织", "01");
        when(mapper.selectList(any())).thenReturn(List.of(a, b));

        MaterialTypeService service = new MaterialTypeService(mapper);
        service.reorder(null, List.of(2L, 1L));
        verify(mapper, times(2)).update(any());

        assertThatThrownBy(() -> service.reorder(null, List.of(2L, 999L)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("同一层级");
    }

    @Test
    void deleteRejectsNodeWithChildren() {
        MaterialTypeMapper mapper = mock(MaterialTypeMapper.class);
        when(mapper.selectCount(any())).thenReturn(2L);

        MaterialTypeService service = new MaterialTypeService(mapper);
        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("子分类");
    }

    @Test
    void exportWorkbookWritesSimplifiedColumns() throws Exception {
        MaterialTypeMapper mapper = mock(MaterialTypeMapper.class);
        MaterialType l1 = node(1L, null, 1, 1, "FL-A", "", "A类辅料", "02");
        MaterialType l2 = node(11L, 1L, 2, 1, "TH", "TH", "缝线", "02");
        when(mapper.selectList(any())).thenReturn(List.of(l1, l2));

        byte[] data = new MaterialTypeService(mapper)
                .exportWorkbook(new MaterialTypeFilter(null, null, null, null));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(data))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(0).getPhysicalNumberOfCells()).isEqualTo(10);
            assertThat(sheet.getLastRowNum()).isEqualTo(2);
            var level2Row = sheet.getRow(2);
            assertThat(level2Row.getCell(0).getStringCellValue()).isEqualTo("二级细分");
            assertThat(level2Row.getCell(1).getStringCellValue()).isEqualTo("FL-A");
            assertThat(level2Row.getCell(2).getStringCellValue()).isEqualTo("A类辅料 / 缝线");
            assertThat(level2Row.getCell(3).getStringCellValue()).isEqualTo("辅料");
            assertThat(level2Row.getCell(4).getStringCellValue()).isEqualTo("TH");
            assertThat(level2Row.getCell(5).getStringCellValue()).isEqualTo("TH");
        }
    }

    private static MaterialType node(Long id, Long parentId, int level, int sortOrder,
                                     String code, String codePrefix, String name, String majorCategory) {
        MaterialType row = new MaterialType();
        row.setId(id);
        row.setParentId(parentId);
        row.setLevel(level);
        row.setSortOrder(sortOrder);
        row.setCode(code);
        row.setCodePrefix(codePrefix);
        row.setName(name);
        row.setName2("");
        row.setMajorCategory(majorCategory);
        row.setAttr1("");
        row.setAttr2("");
        row.setAttr3("");
        row.setAttr4("");
        row.setAttr5("");
        row.setAttr6("");
        row.setAttr7("");
        row.setAttr8("");
        row.setAttr9("");
        row.setAttr10("");
        row.setWarehouseManaged(false);
        row.setUniqueCode(true);
        row.setItemAttr1("");
        row.setItemAttr2("");
        row.setItemAttr3("");
        row.setItemAttr4("");
        row.setDisabled(false);
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 13, 10, 0));
        return row;
    }
}
