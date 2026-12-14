package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.ProcessVocabularyFilter;
import com.ppl.erp.dto.ProcessVocabularyForm;
import com.ppl.erp.entity.ProcessVocabularyOption;
import com.ppl.erp.service.ProcessVocabularyOptionService;
import com.ppl.erp.service.ProcessVocabularyService;
import com.ppl.erp.vo.ProcessVocabularyPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

@Tag(name = "基础配置 · 工序词库")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/process-vocabularies")
public class ProcessVocabularyController {

    private final ProcessVocabularyService service;
    private final ProcessVocabularyOptionService options;

    @Operation(summary = "分页查询")
    @GetMapping
    public R<ProcessVocabularyPage> list(@Valid @ModelAttribute ProcessVocabularyFilter filter,
                                         @RequestParam(defaultValue = "1") @Min(1) int page,
                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @GetMapping("/sections")
    public R<List<ProcessVocabularyService.Section>> sections() {
        return R.ok(service.sections());
    }

    @GetMapping("/sources")
    public R<List<ProcessVocabularyService.Source>> sources(
            @RequestParam(defaultValue = "") @Size(max = 120) String keyword) {
        return R.ok(service.sources(keyword));
    }

    @GetMapping("/options")
    public R<List<ProcessVocabularyOption>> listOptions() {
        return R.ok(options.list());
    }

    @PostMapping("/options")
    public R<Void> createOption(@Valid @RequestBody ProcessVocabularyOptionService.Form form) {
        options.create(form);
        return R.ok();
    }

    @PutMapping("/options/{id}")
    public R<Void> updateOption(@PathVariable long id, @Valid @RequestBody ProcessVocabularyOptionService.Form form) {
        options.update(id, form);
        return R.ok();
    }

    @PatchMapping("/options/{id}/status")
    public R<Void> setOptionStatus(@PathVariable long id, @Valid @RequestBody StatusForm form) {
        options.setDisabled(id, form.disabled());
        return R.ok();
    }

    @DeleteMapping("/options/{id}")
    public R<Void> deleteOption(@PathVariable long id) {
        options.delete(id);
        return R.ok();
    }

    @Operation(summary = "新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody ProcessVocabularyForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody ProcessVocabularyForm form) {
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
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute ProcessVocabularyFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("process-vocabularies.csv").build().toString())
                .body(csv);
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }
}
