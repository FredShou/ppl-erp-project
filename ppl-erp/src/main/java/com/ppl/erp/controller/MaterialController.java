package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.dto.MaterialForm;
import com.ppl.erp.service.MaterialImageService;
import com.ppl.erp.service.MaterialSearchService;
import com.ppl.erp.service.MaterialService;
import com.ppl.erp.vo.MaterialDetailVO;
import com.ppl.erp.vo.MaterialEsStatusVO;
import com.ppl.erp.vo.MaterialEsSyncVO;
import com.ppl.erp.vo.MaterialImageVO;
import com.ppl.erp.vo.MaterialOptionsVO;
import com.ppl.erp.vo.MaterialPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Tag(name = "基础配置 · 物料")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/materials")
public class MaterialController {

    private final MaterialService service;
    private final MaterialImageService imageService;
    private final MaterialSearchService searchService;

    @Operation(summary = "分页查询物料列表")
    @GetMapping
    public R<MaterialPage> list(
            @Valid @ModelAttribute MaterialFilter filter,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return R.ok(service.list(filter, page, size));
    }

    @Operation(summary = "获取物料表单下拉选项（物料种类、度量单位、客户、供应商、货币）")
    @GetMapping("/options")
    public R<MaterialOptionsVO> options() {
        return R.ok(service.options());
    }

    @Operation(summary = "按物料种类的编号开头生成建议物料编号")
    @GetMapping("/next-code")
    public R<String> nextCode(@RequestParam("materialTypeId") long materialTypeId) {
        return R.ok(service.nextCode(materialTypeId));
    }

    @Operation(summary = "获取物料详情")
    @GetMapping("/{id}")
    public R<MaterialDetailVO> detail(@PathVariable long id) {
        return R.ok(service.detail(id));
    }

    @Operation(summary = "新增物料")
    @PostMapping
    public R<MaterialDetailVO> create(@Valid @RequestBody MaterialForm form, Authentication authentication) {
        return R.ok(service.create(form, operatorOf(authentication)));
    }

    @Operation(summary = "编辑物料")
    @PutMapping("/{id}")
    public R<MaterialDetailVO> update(
            @PathVariable long id,
            @Valid @RequestBody MaterialForm form,
            Authentication authentication
    ) {
        return R.ok(service.update(id, form, operatorOf(authentication)));
    }

    @Operation(summary = "启用或停用物料")
    @PatchMapping("/{id}/status")
    public R<Void> setStatus(
            @PathVariable long id,
            @Valid @RequestBody StatusForm form,
            Authentication authentication
    ) {
        service.setDisabled(id, form.disabled(), operatorOf(authentication));
        return R.ok();
    }

    @Operation(summary = "删除物料")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) {
        service.delete(id);
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果为 CSV")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute MaterialFilter filter) {
        byte[] csv = service.export(filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("materials.csv").build().toString())
                .body(csv);
    }

    @Operation(summary = "查看物料 Elasticsearch 索引与 IK 分词器状态")
    @GetMapping("/es-status")
    public R<MaterialEsStatusVO> esStatus() {
        return R.ok(searchService.status());
    }

    @Operation(summary = "全量同步物料数据到 Elasticsearch（默认重建索引并应用 IK 分词映射）")
    @PostMapping("/sync-es")
    public R<MaterialEsSyncVO> syncEs(@RequestParam(defaultValue = "true") boolean rebuild) {
        return R.ok(searchService.syncAll(rebuild));
    }

    @Operation(summary = "上传物料图片到 MinIO")
    @PostMapping(value = "/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<MaterialImageVO> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "code", required = false) String code
    ) {
        return R.ok(imageService.upload(file, code));
    }

    @Operation(summary = "读取物料图片内容")
    @GetMapping("/images/content")
    public ResponseEntity<byte[]> imageContent(@RequestParam("objectKey") String objectKey) {
        var binary = imageService.load(objectKey);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(binary.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(binary.bytes());
    }

    private static String operatorOf(Authentication authentication) {
        return authentication != null ? authentication.getName() : "";
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }
}
