package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.GarmentTypeFilter;
import com.ppl.erp.dto.GarmentTypeForm;
import com.ppl.erp.entity.GarmentType;
import com.ppl.erp.mapper.GarmentTypeMapper;
import com.ppl.erp.vo.GarmentTypePage;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class GarmentTypeService {

    private final GarmentTypeMapper mapper;

    public GarmentTypePage list(GarmentTypeFilter filter, int page, int size) {
        Page<GarmentType> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new GarmentTypePage(result.getRecords(), result.getTotal());
    }

    public void create(GarmentTypeForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("成衣类型代码已存在");
        }
    }

    public void update(long id, GarmentTypeForm form) {
        GarmentType row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("成衣类型代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<GarmentType>lambdaUpdate()
                .eq(GarmentType::getId, id)
                .set(GarmentType::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(GarmentTypeFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,描述,默认SMV,禁止,最后修改日期\r\n");
        for (GarmentType row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(row.getDefaultSmv().stripTrailingZeros().toPlainString()).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    public byte[] exportWorkbook(GarmentTypeFilter filter) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("成衣类型");
            String[] headers = {"代码", "描述", "默认SMV", "禁止", "最后修改日期"};
            Row header = sheet.createRow(0);
            for (int column = 0; column < headers.length; column++) {
                header.createCell(column).setCellValue(headers[column]);
            }
            sheet.setColumnWidth(0, 18 * 256);
            sheet.setColumnWidth(1, 36 * 256);
            sheet.setColumnWidth(2, 20 * 256);
            sheet.setColumnWidth(4, 24 * 256);

            CellStyle smvStyle = workbook.createCellStyle();
            smvStyle.setDataFormat(workbook.createDataFormat().getFormat("0.######"));
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));

            int rowIndex = 1;
            for (GarmentType garmentType : mapper.selectList(query(filter))) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(garmentType.getCode());
                row.createCell(1).setCellValue(garmentType.getDescription());
                var smv = row.createCell(2);
                var exactSmv = garmentType.getDefaultSmv().stripTrailingZeros();
                if (exactSmv.precision() <= 15) {
                    smv.setCellValue(exactSmv.doubleValue());
                    if (exactSmv.scale() > 0) {
                        smv.setCellStyle(smvStyle);
                    }
                } else {
                    // Excel numbers preserve at most 15 significant digits.
                    smv.setCellValue(exactSmv.toPlainString());
                }
                row.createCell(3).setCellValue(garmentType.getDisabled() ? "是" : "否");
                var date = row.createCell(4);
                date.setCellValue(garmentType.getUpdatedAt());
                date.setCellStyle(dateStyle);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private static LambdaQueryWrapper<GarmentType> query(GarmentTypeFilter filter) {
        LambdaQueryWrapper<GarmentType> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(match -> match.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, GarmentType::getDisabled, filter.disabled())
                .orderByAsc(GarmentType::getCode);
    }

    private static GarmentType toEntity(GarmentTypeForm form) {
        GarmentType row = new GarmentType();
        row.setCode(form.code());
        row.setDescription(form.description());
        row.setDefaultSmv(form.defaultSmv());
        row.setDisabled(form.disabled());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
