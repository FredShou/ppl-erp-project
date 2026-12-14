package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.GarmentTypeFilter;
import com.ppl.erp.dto.GarmentTypeForm;
import com.ppl.erp.service.GarmentTypeService;
import com.ppl.erp.vo.GarmentTypePage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Tag(name = "基础配置 · 成衣类型")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/garment-types")
public class GarmentTypeController {

    private static final String XLSX_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final GarmentTypeService service;

    @Operation(summary = "分页查询")
    @GetMapping
    public R<GarmentTypePage> list(@Valid @ModelAttribute GarmentTypeFilter filter,
                                      @RequestParam(defaultValue = "1") @Min(1) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @Operation(summary = "新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody GarmentTypeForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody GarmentTypeForm form) {
        service.update(id, form);
        return R.ok();
    }

    @Operation(summary = "启用或停用")
    @PatchMapping("/{id}/status")
    public R<Void> setStatus(@PathVariable long id, @Valid @RequestBody StatusForm form) {
        service.setDisabled(id, form.disabled());
        return R.ok();
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) {
        service.delete(id);
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute GarmentTypeFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("garment-types.csv").build().toString())
                .body(csv);
    }

    @Operation(summary = "导出当前筛选结果为 Excel")
    @GetMapping(value = "/export.xlsx", produces = XLSX_MEDIA_TYPE)
    public ResponseEntity<byte[]> exportWorkbook(@Valid @ModelAttribute GarmentTypeFilter filter) throws IOException {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(XLSX_MEDIA_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("garment-types.xlsx").build().toString())
                .body(service.exportWorkbook(filter));
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }
}
