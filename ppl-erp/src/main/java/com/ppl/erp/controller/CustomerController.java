package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.CustomerFilter;
import com.ppl.erp.dto.CustomerForm;
import com.ppl.erp.security.PartnerAccess;
import com.ppl.erp.service.CustomerService;
import com.ppl.erp.vo.CustomerPage;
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

import java.nio.charset.StandardCharsets;

@Tag(name = "基础配置 · 客户")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/customers")
public class CustomerController {

    private final CustomerService service;

    @Operation(summary = "分页查询")
    @GetMapping
    public R<CustomerPage> list(@Valid @ModelAttribute CustomerFilter filter,
                                      @RequestParam(defaultValue = "1") @Min(1) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                                      Authentication authentication) {
        return R.ok(service.list(filter, page, size, PartnerAccess.of(authentication)));
    }

    @Operation(summary = "新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody CustomerForm form, Authentication authentication) {
        service.create(form, authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @Operation(summary = "编辑")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody CustomerForm form, Authentication authentication) {
        service.update(id, form, authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @Operation(summary = "启用或停用")
    @PatchMapping("/{id}/status")
    public R<Void> setStatus(@PathVariable long id, @Valid @RequestBody StatusForm form,
                             Authentication authentication) {
        service.setDisabled(id, form.disabled(), authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id, Authentication authentication) {
        service.delete(id, PartnerAccess.of(authentication));
        return R.ok();
    }

    @Operation(summary = "导出当前筛选结果")
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute CustomerFilter filter, Authentication authentication) {
        byte[] csv = service.export(filter, PartnerAccess.of(authentication)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("customers.csv").build().toString())
                .body(csv);
    }

    public record StatusForm(@NotNull(message = "请选择启停状态") Boolean disabled) {
    }
}
