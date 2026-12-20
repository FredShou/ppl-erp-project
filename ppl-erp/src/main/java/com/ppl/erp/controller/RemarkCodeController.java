package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.RemarkCodeFilter;
import com.ppl.erp.dto.RemarkCodeForm;
import com.ppl.erp.service.RemarkCodeService;
import com.ppl.erp.vo.RemarkCodePage;
import com.ppl.erp.vo.RemarkTypeTreeOption;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础配置 · 备注代码维护")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/remark-codes")
public class RemarkCodeController {

    private final RemarkCodeService service;

    @Operation(summary = "查询左侧备注类型树")
    @GetMapping("/types")
    public R<List<RemarkTypeTreeOption>> listTypes() {
        return R.ok(service.listTypes());
    }

    @Operation(summary = "分页查询备注代码")
    @GetMapping
    public R<RemarkCodePage> list(@Valid @ModelAttribute RemarkCodeFilter filter,
                                  @RequestParam(defaultValue = "1") @Min(1) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @Operation(summary = "新增备注代码")
    @PostMapping
    public R<Void> create(@Valid @RequestBody RemarkCodeForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑备注代码")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody RemarkCodeForm form) {
        service.update(id, form);
        return R.ok();
    }

    @Operation(summary = "删除备注代码")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) {
        service.delete(id);
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute RemarkCodeFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("remark-codes.csv").build().toString())
                .body(csv);
    }
}
