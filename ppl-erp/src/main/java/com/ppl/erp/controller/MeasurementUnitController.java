package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.MeasurementUnitFilter;
import com.ppl.erp.dto.MeasurementUnitForm;
import com.ppl.erp.entity.MeasurementUnitType;
import com.ppl.erp.service.MeasurementUnitService;
import com.ppl.erp.vo.MeasurementUnitOption;
import com.ppl.erp.vo.MeasurementUnitPage;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础配置 · 度量单位")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/measurement-units")
public class MeasurementUnitController {

    private final MeasurementUnitService service;

    @Operation(summary = "分页查询")
    @GetMapping
    public R<MeasurementUnitPage> list(@Valid @ModelAttribute MeasurementUnitFilter filter,
                                       @RequestParam(defaultValue = "1") @Min(1) int page,
                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @Operation(summary = "查询度量单位选项（可按单位类型筛选）")
    @GetMapping("/options")
    public R<List<MeasurementUnitOption>> options(@RequestParam(required = false) MeasurementUnitType unitType) {
        return R.ok(service.options(unitType));
    }

    @Operation(summary = "新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody MeasurementUnitForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody MeasurementUnitForm form) {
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
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute MeasurementUnitFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("measurement-units.csv").build().toString())
                .body(csv);
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }
}
