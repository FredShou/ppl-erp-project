package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PartnerCompanyForm;
import com.ppl.erp.dto.PartnerRoleForm;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.security.PartnerAccess;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.ppl.erp.service.BusinessPartnerService.ImportRow;

@Component
@RequiredArgsConstructor
public class PartnerWorkbookReader {

    private final Validator validator;

    public List<ImportRow> read(MultipartFile[] files, PartnerAccess access) {
        if (files.length == 0 || files.length > PartnerKind.values().length) {
            throw new BizException("请选择 1 至 6 份 Excel 导出文件");
        }
        List<ImportRow> rows = new ArrayList<>();
        var formatter = new DataFormatter(Locale.ROOT);
        for (MultipartFile file : files) {
            String fileName = file.getOriginalFilename();
            if (file.isEmpty() || fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
                throw new BizException("请选择 .xlsx 格式的导出文件");
            }
            try (var stream = new BufferedInputStream(file.getInputStream()); var workbook = WorkbookFactory.create(stream)) {
                if (workbook.getNumberOfSheets() != 1) {
                    throw new BizException("每份导出文件应包含一个身份工作表");
                }
                var sheet = workbook.getSheetAt(0);
                PartnerKind kind = PartnerKind.fromSheet(sheet.getSheetName());
                if (kind == null) throw new BizException("无法识别工作表「" + sheet.getSheetName() + "」的身份");
                access.requireWrite(kind);

                Row header = sheet.getRow(sheet.getFirstRowNum());
                var columns = columns(header, formatter);
                for (Row row : sheet) {
                    if (row.getRowNum() == header.getRowNum()) continue;
                    String source = sheet.getSheetName() + "第 " + (row.getRowNum() + 1) + " 行";
                    var cells = new Cells(row, columns, formatter, source);
                    if (columns.keySet().stream().allMatch(column -> cells.text(column).isEmpty())) continue;

                    var company = new PartnerCompanyForm(cells.text("代码"), cells.text("名称"), cells.text("名称(2)"),
                            cells.text("国家"), cells.text("城市"), cells.text("货币"), cells.text("总公司"));
                    var role = new PartnerRoleForm(kind, cells.flag("禁止"), cells.text("付款期限"),
                            cells.text("价格条款"), cells.text("账号"), cells.text("开户行"), cells.text("国际代码"),
                            cells.text("税号"), kind == PartnerKind.EXPORTER_IMPORTER && cells.flag("图片"));
                    validate(company, source);
                    validate(role, source);
                    String author = cells.text("最后修改人");
                    if (author.length() > 120) throw new BizException(source + "：最后修改人最多 120 个字符");
                    rows.add(new ImportRow(company, role, cells.date("最后修改日期"), author, source));
                }
            } catch (IOException | IllegalArgumentException | POIXMLException ex) {
                throw new BizException("无法读取 Excel 导出文件「" + fileName + "」");
            }
        }
        if (rows.isEmpty()) throw new BizException("导出文件中没有可导入的记录");
        return rows;
    }

    private void validate(Object form, String source) {
        validator.validate(form).stream().findFirst().ifPresent(error -> {
            throw new BizException(source + "：" + error.getMessage());
        });
    }

    private static Map<String, Integer> columns(Row header, DataFormatter formatter) {
        Map<String, Integer> columns = new HashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                columns.put(formatter.formatCellValue(cell).strip(), cell.getColumnIndex());
            }
        }
        if (!columns.keySet().containsAll(List.of("代码", "名称", "禁止"))) {
            throw new BizException("导出文件缺少代码、名称或禁止列");
        }
        return columns;
    }

    private record Cells(Row row, Map<String, Integer> columns, DataFormatter formatter, String source) {
        private Cell cell(String label) {
            Integer index = columns.get(label);
            Cell cell = index == null ? null : row.getCell(index);
            if (cell != null && (cell.getCellType() == CellType.FORMULA || cell.getCellType() == CellType.ERROR)) {
                throw new BizException(source + "：" + label + "须为导出的值");
            }
            return cell;
        }

        String text(String label) {
            return formatter.formatCellValue(cell(label)).strip();
        }

        boolean flag(String label) {
            return switch (text(label)) {
                case "是" -> true;
                case "否" -> false;
                default -> throw new BizException(source + "：" + label + "须为“是”或“否”");
            };
        }

        LocalDateTime date(String label) {
            Cell value = cell(label);
            if (value == null || text(label).isEmpty()) return null;
            if (value.getCellType() == CellType.NUMERIC && DateUtil.isValidExcelDate(value.getNumericCellValue())) {
                return value.getLocalDateTimeCellValue();
            }
            throw new BizException(source + "：" + label + "须为 Excel 日期");
        }
    }
}
