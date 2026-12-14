package com.ppl.erp.service;

import com.ppl.erp.dto.GarmentTypeFilter;
import com.ppl.erp.entity.GarmentType;
import com.ppl.erp.mapper.GarmentTypeMapper;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GarmentTypeServiceTest {

    @Test
    void workbookPreservesCodesAndWritesTypedValues() throws Exception {
        GarmentTypeMapper mapper = mock(GarmentTypeMapper.class);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 12, 10, 16, 35);
        List<GarmentType> rows = List.of("09", "10", "G0").stream().map(code -> {
            GarmentType row = new GarmentType();
            row.setCode(code);
            row.setDescription("示例成衣");
            row.setDefaultSmv(new BigDecimal("1.250000"));
            row.setDisabled(false);
            row.setUpdatedAt(updatedAt);
            return row;
        }).toList();
        when(mapper.selectList(any())).thenReturn(rows);
        byte[] data = new GarmentTypeService(mapper).exportWorkbook(new GarmentTypeFilter(null, null));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(data))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(0).getPhysicalNumberOfCells()).isEqualTo(5);
            assertThat(sheet.getLastRowNum()).isEqualTo(rows.size());
            for (int index = 0; index < rows.size(); index++) {
                var row = sheet.getRow(index + 1);
                assertThat(row.getCell(0).getCellType()).isEqualTo(CellType.STRING);
                assertThat(row.getCell(0).getStringCellValue()).isEqualTo(rows.get(index).getCode());
                assertThat(row.getCell(2).getNumericCellValue()).isEqualTo(1.25);
                assertThat(row.getCell(3).getStringCellValue()).isEqualTo("否");
                assertThat(row.getCell(4).getLocalDateTimeCellValue()).isEqualTo(updatedAt);
            }
        }
    }
}
