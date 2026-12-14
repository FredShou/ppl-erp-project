package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.StandardTimeConfigFilter;
import com.ppl.erp.dto.StandardTimeConfigForm;
import com.ppl.erp.service.StandardTimeConfigService;
import com.ppl.erp.vo.StandardTimeConfigDetail;
import com.ppl.erp.vo.StandardTimeConfigPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础配置 · 标准工时")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/standard-times")
public class StandardTimeConfigController {
    private final StandardTimeConfigService service;

    @Operation(summary = "分页查询工序标准工时")
    @GetMapping
    public R<StandardTimeConfigPage> list(@Valid @ModelAttribute StandardTimeConfigFilter filter,
                                          @RequestParam(defaultValue = "1") @Min(1) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @GetMapping("/{id}") public R<StandardTimeConfigDetail> detail(@PathVariable long id) { return R.ok(service.detail(id)); }
    @PostMapping public R<Void> create(@Valid @RequestBody StandardTimeConfigForm form) { service.create(form); return R.ok(); }
    @PutMapping("/{id}") public R<Void> update(@PathVariable long id, @Valid @RequestBody StandardTimeConfigForm form) { service.update(id, form); return R.ok(); }
    @PatchMapping("/{id}/status") public R<Void> setStatus(@PathVariable long id, @Valid @RequestBody StatusForm form) { service.setDisabled(id, form.disabled()); return R.ok(); }
    @DeleteMapping("/{id}") public R<Void> delete(@PathVariable long id) { service.delete(id); return R.ok(); }
    @PostMapping("/batch-delete") public R<Void> batchDelete(@Valid @RequestBody BatchDeleteForm form) { service.deleteBatch(form.ids()); return R.ok(); }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute StandardTimeConfigFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("standard-times.csv").build().toString()).body(csv);
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) { }
    public record BatchDeleteForm(@NotEmpty(message = "请选择要删除的标准工时") List<@NotNull @Positive Long> ids) { }
}
