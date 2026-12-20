package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.MaterialTypeFilter;
import com.ppl.erp.dto.MaterialTypeForm;
import com.ppl.erp.service.MaterialTypeService;
import com.ppl.erp.vo.MaterialTypeNode;
import com.ppl.erp.vo.MaterialTypeTreeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础配置 · 物料种类")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/material-types")
public class MaterialTypeController {

    private static final String XLSX_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final MaterialTypeService service;

    @Operation(summary = "树形查询物料种类")
    @GetMapping
    public R<MaterialTypeTreeResponse> tree(@Valid @ModelAttribute MaterialTypeFilter filter) {
        return R.ok(service.tree(filter));
    }

    @Operation(summary = "查询可选上级分类（一级）")
    @GetMapping("/parents")
    public R<List<MaterialTypeNode>> parents() {
        return R.ok(service.parents());
    }

    @Operation(summary = "拖拽调整同级物料种类顺序")
    @PatchMapping("/reorder")
    public R<Void> reorder(@Valid @RequestBody ReorderForm form) {
        service.reorder(form.parentId(), form.orderedIds());
        return R.ok();
    }

    @Operation(summary = "新增物料种类")
    @PostMapping
    public R<Void> create(@Valid @RequestBody MaterialTypeForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑物料种类")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody MaterialTypeForm form) {
        service.update(id, form);
        return R.ok();
    }

    @Operation(summary = "启用或停用物料种类")
    @PatchMapping("/{id}/status")
    public R<Void> setStatus(@PathVariable long id, @Valid @RequestBody StatusForm form) {
        service.setDisabled(id, form.disabled());
        return R.ok();
    }

    @Operation(summary = "删除物料种类")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) {
        service.delete(id);
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果为 CSV")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute MaterialTypeFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("material-types.csv").build().toString())
                .body(csv);
    }

    @Operation(summary = "导出当前筛选结果为 Excel")
    @GetMapping(value = "/export.xlsx", produces = XLSX_MEDIA_TYPE)
    public ResponseEntity<byte[]> exportWorkbook(@Valid @ModelAttribute MaterialTypeFilter filter) throws IOException {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(XLSX_MEDIA_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("material-types.xlsx").build().toString())
                .body(service.exportWorkbook(filter));
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }

    public record ReorderForm(Long parentId, @NotEmpty(message = "排序列表不能为空") List<Long> orderedIds) {
    }
}
