package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.ZipperOptionFilter;
import com.ppl.erp.dto.ZipperOptionForm;
import com.ppl.erp.entity.ZipperOptionType;
import com.ppl.erp.service.ZipperOptionService;
import com.ppl.erp.vo.ZipperOptionPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础配置 · 拉链（品牌 / 材质 / 拉头 / 拉齿颜色）")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/zippers")
public class ZipperOptionController {

    private final ZipperOptionService service;

    @Operation(summary = "分页查询")
    @GetMapping
    public R<ZipperOptionPage> list(@Valid @ModelAttribute ZipperOptionFilter filter,
                                    @RequestParam(defaultValue = "1") @Min(1) int page,
                                    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(service.list(filter, page, size));
    }

    @Operation(summary = "新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody ZipperOptionForm form) {
        service.create(form);
        return R.ok();
    }

    @Operation(summary = "编辑")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody ZipperOptionForm form) {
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

    @Operation(summary = "拖拽重排同类型顺序")
    @PutMapping("/reorder")
    public R<Void> reorder(@Valid @RequestBody ReorderForm form) {
        service.reorder(form.optionType(), form.orderedIds());
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute ZipperOptionFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("zippers.csv").build().toString())
                .body(csv);
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }

    public record ReorderForm(
            @NotNull(message = "请选择类型") ZipperOptionType optionType,
            @NotEmpty(message = "排序列表不能为空") List<@NotNull Long> orderedIds
    ) {
    }
}
