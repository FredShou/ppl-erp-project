package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.dto.SampleOrderSaveRequest;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.security.OrderPersonnelDirectory;
import com.ppl.erp.security.SalesGroupAccess;
import com.ppl.erp.service.MaterialImageService;
import com.ppl.erp.service.MaterialService;
import com.ppl.erp.service.SampleOrderImageService;
import com.ppl.erp.service.SampleOrderService;
import com.ppl.erp.vo.MaterialDetailVO;
import com.ppl.erp.vo.MaterialItemVO;
import com.ppl.erp.vo.MaterialOptionsVO;
import com.ppl.erp.vo.MaterialPage;
import com.ppl.erp.vo.SampleOrderChangeLogPage;
import com.ppl.erp.vo.SampleOrderCurrencyOption;
import com.ppl.erp.vo.SampleOrderDetailVO;
import com.ppl.erp.vo.SampleOrderImageVO;
import com.ppl.erp.vo.SampleOrderNoVO;
import com.ppl.erp.vo.SampleOrderPage;
import com.ppl.erp.vo.SampleOrderPartnerOption;
import com.ppl.erp.vo.SampleOrderPersonnelOptionsVO;
import com.ppl.erp.vo.SampleOrderSalesGroupOption;
import com.ppl.erp.vo.SampleOrderSampleTypeOption;
import com.ppl.erp.vo.SampleOrderSeasonOption;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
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

import java.time.Duration;
import java.util.List;

@Tag(name = "产品开发 · 样板单")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/product-development/sample-orders")
public class SampleOrderController {

    private static final String BASE_MATERIAL_IMAGE_PREFIX = "/api/base-config/materials/images/content";
    private static final String SAMPLE_ORDER_MATERIAL_IMAGE_PREFIX = "/api/product-development/sample-orders/materials/images/content";

    private final SampleOrderService service;
    private final SampleOrderImageService imageService;
    private final OrderPersonnelDirectory orderPersonnelDirectory;
    private final SalesGroupAccess salesGroupAccess;
    private final MaterialService materialService;
    private final MaterialImageService materialImageService;

    @Operation(summary = "分页查询样板单列表")
    @GetMapping
    public R<SampleOrderPage> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication
    ) {
        return R.ok(service.list(keyword, page, size, salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "获取样板单详情")
    @GetMapping("/{id}")
    public R<SampleOrderDetailVO> detail(@PathVariable long id, Authentication authentication) {
        return R.ok(service.getDetail(id, salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "分页查询样板单修改日志")
    @GetMapping("/{id}/change-logs")
    public R<SampleOrderChangeLogPage> changeLogs(
            @PathVariable long id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication
    ) {
        return R.ok(service.listChangeLogs(id, page, size, salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "保存新建样板单")
    @PostMapping
    public R<SampleOrderDetailVO> create(@Valid @RequestBody SampleOrderSaveRequest request, Authentication authentication) {
        return R.ok(service.create(request, operatorOf(authentication), salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "更新已保存的样板单")
    @PutMapping("/{id}")
    public R<SampleOrderDetailVO> update(
            @PathVariable long id,
            @Valid @RequestBody SampleOrderSaveRequest request,
            Authentication authentication
    ) {
        return R.ok(service.update(id, request, operatorOf(authentication), salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "删除样板单")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id, Authentication authentication) {
        service.delete(id, salesGroupAccess.resolve(authentication));
        return R.ok();
    }

    @Operation(summary = "生成下一个唯一递增的样板单编号（SM + YY + - + 序号）")
    @PostMapping("/next-no")
    public R<SampleOrderNoVO> nextOrderNo() {
        return R.ok(service.nextSampleOrderNo());
    }

    @Operation(summary = "获取样板单季节下拉选项（当前年及向后2年）")
    @GetMapping("/season-options")
    public R<List<SampleOrderSeasonOption>> seasonOptions() {
        return R.ok(service.listSeasonOptions());
    }

    @Operation(summary = "获取样板单组别（销售分组）下拉选项")
    @GetMapping("/sales-group-options")
    public R<List<SampleOrderSalesGroupOption>> salesGroupOptions(Authentication authentication) {
        return R.ok(service.listSalesGroupOptions(salesGroupAccess.resolve(authentication)));
    }

    @Operation(summary = "获取样板单样板类型下拉选项")
    @GetMapping("/sample-type-options")
    public R<List<SampleOrderSampleTypeOption>> sampleTypeOptions() {
        return R.ok(service.listSampleTypeOptions());
    }

    @Operation(summary = "获取样板单往来单位下拉选项（客户、代理商、厂商）")
    @GetMapping("/partner-options")
    public R<List<SampleOrderPartnerOption>> partnerOptions(
            @RequestParam("kind") PartnerKind kind,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(defaultValue = "100") @Min(1) @Max(100) int size
    ) {
        return R.ok(service.listPartnerOptions(kind, keyword, size));
    }

    @Operation(summary = "获取样板单货币下拉选项")
    @GetMapping("/currency-options")
    public R<List<SampleOrderCurrencyOption>> currencyOptions() {
        return R.ok(service.listCurrencyOptions());
    }

    @Operation(summary = "获取样板单制作人员下拉选项（按角色：外销员、版师、工艺员、采购者）")
    @GetMapping("/personnel-options")
    public R<SampleOrderPersonnelOptionsVO> personnelOptions() {
        return R.ok(orderPersonnelDirectory.listOptions());
    }

    @Operation(summary = "获取样板单物料单所需基础选项（物料种类、计量单位、供应商、货币）")
    @GetMapping("/material-options")
    public R<MaterialOptionsVO> materialOptions() {
        return R.ok(materialService.options());
    }

    @Operation(summary = "分页查询可供物料单关联的物料列表")
    @GetMapping("/materials")
    public R<MaterialPage> listMaterials(
            @Valid @ModelAttribute MaterialFilter filter,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        MaterialFilter effective = new MaterialFilter(
                filter.keyword(),
                filter.majorCategory(),
                filter.materialTypeId(),
                filter.planningLevel(),
                filter.disabled() != null ? filter.disabled() : Boolean.FALSE
        );
        MaterialPage result = materialService.list(effective, page, size);
        List<MaterialItemVO> rewritten = result.records().stream()
                .map(SampleOrderController::rewriteMaterialItemImageUrl)
                .toList();
        return R.ok(new MaterialPage(rewritten, result.total()));
    }

    @Operation(summary = "按物料编号精确查询物料详情（用于物料单关联回填）")
    @GetMapping("/materials/by-code")
    public R<MaterialDetailVO> materialByCode(@RequestParam("code") String code) {
        return R.ok(rewriteMaterialDetailImageUrl(materialService.detailByCode(code)));
    }

    @Operation(summary = "按物料 ID 查询物料详情（用于物料单关联回填）")
    @GetMapping("/materials/{id}")
    public R<MaterialDetailVO> materialDetail(@PathVariable long id) {
        return R.ok(rewriteMaterialDetailImageUrl(materialService.detail(id)));
    }

    @Operation(summary = "读取物料单关联的物料图片内容")
    @GetMapping("/materials/images/content")
    public ResponseEntity<byte[]> materialImageContent(@RequestParam("objectKey") String objectKey) {
        var binary = materialImageService.load(objectKey);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(binary.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(binary.bytes());
    }

    @Operation(summary = "上传样板单图片到 MinIO")
    @PostMapping(value = "/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<SampleOrderImageVO> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "orderNo", required = false) String orderNo,
            @RequestParam(value = "styleNo", required = false) String styleNo
    ) {
        return R.ok(imageService.upload(file, orderNo, styleNo));
    }

    @Operation(summary = "从 MinIO 读取样板单图片内容")
    @GetMapping("/images/content")
    public ResponseEntity<byte[]> imageContent(@RequestParam("objectKey") String objectKey) {
        var binary = imageService.load(objectKey);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(binary.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(binary.bytes());
    }

    @Operation(summary = "获取 MinIO 样板单图片库列表")
    @GetMapping("/images/library")
    public R<List<SampleOrderImageVO>> imageLibrary() {
        return R.ok(imageService.listLibrary());
    }

    @Operation(summary = "从 MinIO 删除样板单图片")
    @DeleteMapping("/images")
    public R<Void> deleteImage(@RequestParam("objectKey") String objectKey) {
        imageService.delete(objectKey);
        return R.ok();
    }

    private static String operatorOf(Authentication authentication) {
        return authentication != null ? authentication.getName() : null;
    }

    private static String rewriteImageUrl(String url) {
        if (url != null && url.startsWith(BASE_MATERIAL_IMAGE_PREFIX)) {
            return SAMPLE_ORDER_MATERIAL_IMAGE_PREFIX + url.substring(BASE_MATERIAL_IMAGE_PREFIX.length());
        }
        return url;
    }

    private static MaterialItemVO rewriteMaterialItemImageUrl(MaterialItemVO item) {
        String rewritten = rewriteImageUrl(item.imageUrl());
        if (rewritten == item.imageUrl()) {
            return item;
        }
        return new MaterialItemVO(
                item.id(),
                item.materialTypeId(),
                item.materialTypeCode(),
                item.materialTypeName(),
                item.majorCategory(),
                item.code(),
                item.description(),
                item.edgeToEdgeWidth(),
                item.cuttableWidth(),
                item.composition(),
                item.gramWeight(),
                item.specification(),
                item.zipperBrand(),
                item.zipperMaterial(),
                item.bomUnitId(),
                item.bomUnitCode(),
                item.bomUnitName(),
                item.purchaseUnitId(),
                item.purchaseUnitCode(),
                item.purchaseUnitName(),
                item.inventoryUnitId(),
                item.inventoryUnitCode(),
                item.inventoryUnitName(),
                item.planningLevel(),
                item.deliveryDays(),
                item.oneTimeReceipt(),
                item.underReceiptPercent(),
                item.overReceiptPercent(),
                rewritten,
                item.disabled(),
                item.updatedBy(),
                item.updatedAt()
        );
    }

    private static MaterialDetailVO rewriteMaterialDetailImageUrl(MaterialDetailVO detail) {
        String rewritten = rewriteImageUrl(detail.imageUrl());
        if (rewritten == detail.imageUrl()) {
            return detail;
        }
        return new MaterialDetailVO(
                detail.id(),
                detail.materialTypeId(),
                detail.materialTypeCode(),
                detail.materialTypeName(),
                detail.majorCategory(),
                detail.code(),
                detail.description(),
                detail.edgeToEdgeWidth(),
                detail.cuttableWidth(),
                detail.composition(),
                detail.gramWeight(),
                detail.specification(),
                detail.zipperBrand(),
                detail.zipperMaterial(),
                detail.bomUnitId(),
                detail.bomUnitCode(),
                detail.bomUnitName(),
                detail.purchaseUnitId(),
                detail.purchaseUnitCode(),
                detail.purchaseUnitName(),
                detail.inventoryUnitId(),
                detail.inventoryUnitCode(),
                detail.inventoryUnitName(),
                detail.planningLevel(),
                detail.deliveryDays(),
                detail.oneTimeReceipt(),
                detail.underReceiptPercent(),
                detail.overReceiptPercent(),
                detail.detailDescription(),
                detail.imageObjectKey(),
                rewritten,
                detail.attributes(),
                detail.disabled(),
                detail.updatedBy(),
                detail.updatedAt()
        );
    }
}
