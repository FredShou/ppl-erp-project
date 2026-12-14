package com.ppl.erp.controller;

import com.ppl.erp.common.BizException;
import com.ppl.erp.common.R;
import com.ppl.erp.dto.PartnerCompanyForm;
import com.ppl.erp.dto.PartnerRoleForm;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.security.PartnerAccess;
import com.ppl.erp.service.BusinessPartnerService;
import com.ppl.erp.service.BusinessPartnerService.Details;
import com.ppl.erp.service.BusinessPartnerService.Filter;
import com.ppl.erp.service.BusinessPartnerService.ImportResult;
import com.ppl.erp.service.BusinessPartnerService.PartnerPage;
import com.ppl.erp.service.PartnerWorkbookReader;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@Tag(name = "基础配置 · 往来单位")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/base-config/business-partners")
public class BusinessPartnerController {

    private final BusinessPartnerService service;
    private final PartnerWorkbookReader workbookReader;

    @GetMapping
    public R<PartnerPage> list(@Valid @ModelAttribute Filter filter,
                               @RequestParam(defaultValue = "1") @Min(1) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                               Authentication authentication) {
        return R.ok(service.list(filter, page, size, PartnerAccess.of(authentication)));
    }

    @GetMapping("/{id}")
    public R<Details> detail(@PathVariable long id, Authentication authentication) {
        return R.ok(service.detail(id, PartnerAccess.of(authentication)));
    }

    @PostMapping
    public R<Void> create(@Valid @RequestBody CreateForm form, Authentication authentication) {
        service.create(form.company(), form.role(), authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @PutMapping("/{id}")
    public R<Void> updateCompany(@PathVariable long id, @Valid @RequestBody PartnerCompanyForm form,
                                 Authentication authentication) {
        service.updateCompany(id, form, authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @PostMapping("/{id}/roles")
    public R<Void> addRole(@PathVariable long id, @Valid @RequestBody PartnerRoleForm form,
                           Authentication authentication) {
        service.addRole(id, form, authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @PutMapping("/{id}/roles/{kind}")
    public R<Void> updateRole(@PathVariable long id, @PathVariable PartnerKind kind,
                              @Valid @RequestBody PartnerRoleForm form, Authentication authentication) {
        if (kind != form.kind()) throw new BizException("身份不匹配");
        service.updateRole(id, form, authentication.getName(), PartnerAccess.of(authentication));
        return R.ok();
    }

    @DeleteMapping("/{id}/roles/{kind}")
    public R<Void> deleteRole(@PathVariable long id, @PathVariable PartnerKind kind, Authentication authentication) {
        service.deleteRole(id, kind, PartnerAccess.of(authentication));
        return R.ok();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<ImportResult> importWorkbooks(@RequestParam("files") MultipartFile[] files, Authentication authentication) {
        PartnerAccess access = PartnerAccess.of(authentication);
        return R.ok(service.importRows(workbookReader.read(files, access), access));
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute Filter filter, Authentication authentication) {
        byte[] csv = service.export(filter, PartnerAccess.of(authentication)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("business-partners.csv").build().toString())
                .body(csv);
    }

    public record CreateForm(@NotNull @Valid PartnerCompanyForm company, @NotNull @Valid PartnerRoleForm role) {
    }
}
