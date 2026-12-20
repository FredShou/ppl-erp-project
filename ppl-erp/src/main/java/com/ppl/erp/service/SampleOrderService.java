package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.common.BizException;
import com.ppl.erp.common.SampleOrderConflictException;
import com.ppl.erp.dto.SampleOrderSaveRequest;
import com.ppl.erp.entity.Currency;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.entity.SalesGroup;
import com.ppl.erp.entity.SampleOrder;
import com.ppl.erp.entity.SampleOrderChangeLog;
import com.ppl.erp.entity.SampleOrderNoSeq;
import com.ppl.erp.entity.SampleType;
import com.ppl.erp.entity.Season;
import com.ppl.erp.mapper.CurrencyMapper;
import com.ppl.erp.mapper.PartnerRepository;
import com.ppl.erp.mapper.SalesGroupMapper;
import com.ppl.erp.mapper.SampleOrderChangeLogMapper;
import com.ppl.erp.mapper.SampleOrderMapper;
import com.ppl.erp.mapper.SampleOrderNoSeqMapper;
import com.ppl.erp.mapper.SampleTypeMapper;
import com.ppl.erp.mapper.SeasonMapper;
import com.ppl.erp.security.SalesGroupScope;
import com.ppl.erp.vo.SampleOrderChangeItemVO;
import com.ppl.erp.vo.SampleOrderChangeLogPage;
import com.ppl.erp.vo.SampleOrderChangeLogVO;
import com.ppl.erp.vo.SampleOrderConflictVO;
import com.ppl.erp.vo.SampleOrderCurrencyOption;
import com.ppl.erp.vo.SampleOrderDetailVO;
import com.ppl.erp.vo.SampleOrderNoVO;
import com.ppl.erp.vo.SampleOrderPage;
import com.ppl.erp.vo.SampleOrderPartnerOption;
import com.ppl.erp.vo.SampleOrderSalesGroupOption;
import com.ppl.erp.vo.SampleOrderSampleTypeOption;
import com.ppl.erp.vo.SampleOrderSeasonOption;
import com.ppl.erp.vo.SampleOrderSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class SampleOrderService {

    private static final int SEASON_YEAR_EXTENSION = 2;
    private static final String ORDER_NO_PREFIX = "SM";
    private static final String DEFAULT_ORDER_STATUS = "已保存";
    private static final String DRAFT_ORDER_STATUS = "暂存";
    private static final String STYLE_IMAGE_TYPE = "款式图";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
    private static final Set<PartnerKind> ALLOWED_PARTNER_KINDS = Set.of(
            PartnerKind.CUSTOMER,
            PartnerKind.AGENT,
            PartnerKind.MANUFACTURER
    );

    private final SeasonMapper seasonMapper;
    private final SalesGroupMapper salesGroupMapper;
    private final SampleTypeMapper sampleTypeMapper;
    private final CurrencyMapper currencyMapper;
    private final PartnerRepository partnerRepository;
    private final SampleOrderNoSeqMapper sampleOrderNoSeqMapper;
    private final SampleOrderMapper sampleOrderMapper;
    private final SampleOrderChangeLogMapper sampleOrderChangeLogMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public SampleOrderNoVO nextSampleOrderNo() {
        return nextSampleOrderNo(LocalDate.now().getYear());
    }

    @Transactional
    SampleOrderNoVO nextSampleOrderNo(int year) {
        SampleOrderNoSeq record = new SampleOrderNoSeq();
        sampleOrderNoSeqMapper.insert(record);
        Long seq = record.getId();
        if (seq == null || seq <= 0) {
            throw new IllegalStateException("未能生成有效的样板单序号");
        }
        String orderNo = formatSampleOrderNo(year, seq);
        record.setOrderNo(orderNo);
        sampleOrderNoSeqMapper.updateById(record);
        return new SampleOrderNoVO(orderNo, seq);
    }

    static String formatSampleOrderNo(int year, long seq) {
        return ORDER_NO_PREFIX + String.format("%02d", Math.floorMod(year, 100)) + "-" + String.format("%04d", seq);
    }

    public List<SampleOrderSeasonOption> listSeasonOptions() {
        return listSeasonOptions(LocalDate.now().getYear());
    }

    List<SampleOrderSeasonOption> listSeasonOptions(int baseYear) {
        List<Season> seasons = seasonMapper.selectList(
                Wrappers.<Season>lambdaQuery()
                        .eq(Season::getDisabled, false)
                        .orderByAsc(Season::getCode)
        );
        return seasons.stream()
                .map(Season::getCode)
                .filter(code -> code != null && !code.isBlank())
                .map(code -> new SampleOrderSeasonOption(
                        code,
                        IntStream.rangeClosed(0, SEASON_YEAR_EXTENSION)
                                .mapToObj(offset -> code + String.format("%02d", (baseYear + offset) % 100))
                                .toList()
                ))
                .toList();
    }

    public List<SampleOrderSalesGroupOption> listSalesGroupOptions() {
        return listSalesGroupOptions(SalesGroupScope.unrestrictedScope());
    }

    public List<SampleOrderSalesGroupOption> listSalesGroupOptions(SalesGroupScope scope) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (effectiveScope.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<SalesGroup> query = Wrappers.<SalesGroup>lambdaQuery()
                .eq(SalesGroup::getDisabled, false);
        if (!effectiveScope.unrestricted()) {
            query.in(SalesGroup::getCode, effectiveScope.allowedCodes());
        }
        query.orderByAsc(SalesGroup::getCode, SalesGroup::getId);
        List<SalesGroup> groups = salesGroupMapper.selectList(query);
        return groups.stream()
                .filter(item -> item.getCode() != null && !item.getCode().isBlank())
                .filter(item -> effectiveScope.canAccess(item.getCode()))
                .map(item -> new SampleOrderSalesGroupOption(
                        item.getCode().strip(),
                        item.getDescription() == null ? "" : item.getDescription().strip()
                ))
                .toList();
    }

    public List<SampleOrderSampleTypeOption> listSampleTypeOptions() {
        List<SampleType> types = sampleTypeMapper.selectList(
                Wrappers.<SampleType>lambdaQuery()
                        .eq(SampleType::getDisabled, false)
                        .orderByAsc(SampleType::getCode, SampleType::getId)
        );
        return types.stream()
                .filter(item -> item.getCode() != null && !item.getCode().isBlank())
                .map(item -> new SampleOrderSampleTypeOption(
                        item.getCode().strip(),
                        item.getDescription() == null ? "" : item.getDescription().strip()
                ))
                .toList();
    }

    public List<SampleOrderPartnerOption> listPartnerOptions(PartnerKind kind, String keyword, int size) {
        if (kind == null || !ALLOWED_PARTNER_KINDS.contains(kind)) {
            throw new BizException("不支持的往来单位身份");
        }
        String kw = trimToEmpty(keyword);
        String pattern = kw.isEmpty() ? "" : BaseConfigText.contains(kw);
        int effectiveSize = Math.max(1, Math.min(size, 100));
        return partnerRepository.search(
                        new PartnerRepository.Search(pattern, List.of(kind.name()), Boolean.FALSE),
                        effectiveSize,
                        0L
                ).stream()
                .map(company -> new SampleOrderPartnerOption(
                        company.id(),
                        trimToEmpty(company.code()),
                        trimToEmpty(company.name())
                ))
                .toList();
    }

    public List<SampleOrderCurrencyOption> listCurrencyOptions() {
        List<Currency> currencies = currencyMapper.selectList(
                Wrappers.<Currency>lambdaQuery()
                        .eq(Currency::getDisabled, false)
                        .orderByAsc(Currency::getCode, Currency::getId)
        );
        return currencies.stream()
                .filter(item -> item.getCode() != null && !item.getCode().isBlank())
                .map(item -> new SampleOrderCurrencyOption(
                        item.getId(),
                        item.getCode().strip(),
                        item.getName() == null ? "" : item.getName().strip(),
                        item.getExchangeRate()
                ))
                .toList();
    }

    public SampleOrderPage list(String keyword, int page, int size) {
        return list(keyword, page, size, SalesGroupScope.unrestrictedScope());
    }

    public SampleOrderPage list(String keyword, int page, int size, SalesGroupScope scope) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (effectiveScope.isEmpty()) {
            return new SampleOrderPage(List.of(), 0L);
        }
        LambdaQueryWrapper<SampleOrder> query = Wrappers.<SampleOrder>lambdaQuery();
        if (!effectiveScope.unrestricted()) {
            query.in(SampleOrder::getGroupName, effectiveScope.allowedCodes());
        }
        String kw = trimToEmpty(keyword);
        if (!kw.isEmpty()) {
            query.and(w -> w
                    .like(SampleOrder::getSampleOrderNo, kw)
                    .or().like(SampleOrder::getStyleNo, kw)
                    .or().like(SampleOrder::getStyleName, kw)
                    .or().like(SampleOrder::getCustomer, kw)
                    .or().like(SampleOrder::getSeason, kw)
                    .or().like(SampleOrder::getGroupName, kw)
                    .or().like(SampleOrder::getCode, kw)
                    .or().like(SampleOrder::getMerchandiser, kw));
        }
        query.orderByDesc(SampleOrder::getUpdatedAt).orderByDesc(SampleOrder::getId);
        Page<SampleOrder> result = sampleOrderMapper.selectPage(new Page<>(page, size), query);
        List<SampleOrderSummaryVO> records = result.getRecords().stream()
                .map(this::toSummaryVO)
                .toList();
        return new SampleOrderPage(records, result.getTotal());
    }

    public SampleOrderDetailVO getDetail(long id) {
        return getDetail(id, SalesGroupScope.unrestrictedScope());
    }

    public SampleOrderDetailVO getDetail(long id, SalesGroupScope scope) {
        SampleOrder entity = sampleOrderMapper.selectById(id);
        if (entity == null) {
            throw new BizException("样板单不存在");
        }
        requireReadAccess(scope, entity.getGroupName());
        return toDetailVO(entity);
    }

    @Transactional
    public SampleOrderDetailVO create(SampleOrderSaveRequest request, String operator) {
        return create(request, operator, LocalDate.now().getYear(), SalesGroupScope.unrestrictedScope());
    }

    @Transactional
    public SampleOrderDetailVO create(SampleOrderSaveRequest request, String operator, SalesGroupScope scope) {
        return create(request, operator, LocalDate.now().getYear(), scope);
    }

    @Transactional
    SampleOrderDetailVO create(SampleOrderSaveRequest request, String operator, int year) {
        return create(request, operator, year, SalesGroupScope.unrestrictedScope());
    }

    @Transactional
    SampleOrderDetailVO create(SampleOrderSaveRequest request, String operator, int year, SalesGroupScope scope) {
        validateWriteSalesGroup(scope, request.form() == null ? null : request.form().groupName(), false);
        boolean isDraft = request.isDraft();
        if (!isDraft) {
            validateRequiredFields(request);
        }

        String orderNo = isDraft ? null : allocateUniqueSampleOrderNo(year);

        LocalDateTime now = LocalDateTime.now();
        String actor = normalizeOperator(operator);

        SampleOrder entity = new SampleOrder();
        applyRequest(entity, request, orderNo, now);
        if (isDraft) {
            entity.setOrderStatus(DRAFT_ORDER_STATUS);
            entity.setStatusDate(DATE_FORMATTER.format(now));
        } else {
            if (trimToEmpty(entity.getOrderStatus()).isEmpty() || DRAFT_ORDER_STATUS.equals(trimToEmpty(entity.getOrderStatus()))) {
                entity.setOrderStatus(DEFAULT_ORDER_STATUS);
            }
            if (trimToEmpty(entity.getStatusDate()).isEmpty()) {
                entity.setStatusDate(DATE_FORMATTER.format(now));
            }
        }
        entity.setVersion(1);
        entity.setCreatedBy(actor);
        entity.setCreatedAt(now);
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(now);

        sampleOrderMapper.insert(entity);

        SampleOrderChangeTracker tracker = new SampleOrderChangeTracker(objectMapper);
        String action = isDraft ? SampleOrderChangeTracker.ACTION_SAVE_DRAFT : SampleOrderChangeTracker.ACTION_CREATE;
        List<SampleOrderChangeItemVO> changes = tracker.buildCreateChanges(entity);
        recordChangeLog(entity, action, tracker.buildSummary(action, entity, changes), changes, actor, now);

        return toDetailVO(entity);
    }

    @Transactional
    public SampleOrderDetailVO update(long id, SampleOrderSaveRequest request, String operator) {
        return update(id, request, operator, LocalDate.now().getYear(), SalesGroupScope.unrestrictedScope());
    }

    @Transactional
    public SampleOrderDetailVO update(long id, SampleOrderSaveRequest request, String operator, SalesGroupScope scope) {
        return update(id, request, operator, LocalDate.now().getYear(), scope);
    }

    @Transactional
    SampleOrderDetailVO update(long id, SampleOrderSaveRequest request, String operator, int year) {
        return update(id, request, operator, year, SalesGroupScope.unrestrictedScope());
    }

    @Transactional
    SampleOrderDetailVO update(long id, SampleOrderSaveRequest request, String operator, int year, SalesGroupScope scope) {
        SampleOrder entity = sampleOrderMapper.selectByIdForUpdate(id);
        if (entity == null) {
            throw new BizException("样板单不存在");
        }
        requireWriteExistingAccess(scope, entity.getGroupName());

        boolean isDraft = request.isDraft();
        String existingOrderNo = trimToEmpty(entity.getSampleOrderNo());
        if (isDraft && !existingOrderNo.isEmpty()) {
            throw new BizException("已生成样板单号的单据不能暂存");
        }

        int currentVersion = entity.getVersion() != null && entity.getVersion() > 0 ? entity.getVersion() : 1;
        SampleOrder beforeSnapshot = SampleOrderChangeTracker.copySnapshot(entity);

        SampleOrderSaveRequest effectiveRequest = request;
        boolean autoMerged = false;
        String mergedWithOperator = "";

        if (request.baseVersion() != null && !request.baseVersion().equals(currentVersion)) {
            if (request.base() == null) {
                SampleOrderDetailVO latestVO = toDetailVO(entity, false, "");
                throw new SampleOrderConflictException(
                        "样板单已被 " + nullToEmpty(entity.getUpdatedBy()) + " 更新，请刷新后重试",
                        new SampleOrderConflictVO(latestVO, latestVO, List.of())
                );
            }
            SampleOrderMerger merger = new SampleOrderMerger(objectMapper);
            SampleOrderMerger.Snapshot baseSnap = new SampleOrderMerger.Snapshot(
                    request.base().form(),
                    request.base().style(),
                    request.base().bomItems(),
                    request.base().images(),
                    request.base().instructions()
            );
            SampleOrderMerger.Snapshot currentSnap = toMergerSnapshot(entity);
            SampleOrderMerger.Snapshot incomingSnap = new SampleOrderMerger.Snapshot(
                    request.form(),
                    request.style(),
                    request.bomItems(),
                    request.images(),
                    request.instructions()
            );
            SampleOrderMerger.MergeResult mergeResult = merger.merge(
                    baseSnap,
                    currentSnap,
                    incomingSnap,
                    nullToEmpty(entity.getUpdatedBy()),
                    formatDateTime(entity.getUpdatedAt())
            );
            if (mergeResult.hasConflicts()) {
                SampleOrderDetailVO latestVO = toDetailVO(entity, false, "");
                SampleOrder draftEntity = SampleOrderChangeTracker.copySnapshot(entity);
                applySnapshot(draftEntity, mergeResult.merged(), existingOrderNo.isEmpty() ? null : existingOrderNo, LocalDateTime.now());
                SampleOrderDetailVO mergedDraftVO = toDetailVO(draftEntity, false, "");
                String other = nullToEmpty(entity.getUpdatedBy());
                String message = other.isEmpty()
                        ? "检测到并发修改冲突，请确认需要保留的内容"
                        : "检测到与 " + other + " 的并发修改冲突，请确认需要保留的内容";
                throw new SampleOrderConflictException(
                        message,
                        new SampleOrderConflictVO(latestVO, mergedDraftVO, mergeResult.conflicts())
                );
            }
            effectiveRequest = new SampleOrderSaveRequest(
                    mergeResult.merged().form(),
                    mergeResult.merged().style(),
                    mergeResult.merged().bomItems(),
                    mergeResult.merged().images(),
                    mergeResult.merged().instructions(),
                    request.draft(),
                    currentVersion,
                    null
            );
            autoMerged = true;
            mergedWithOperator = nullToEmpty(beforeSnapshot.getUpdatedBy());
        }

        validateWriteSalesGroup(scope, effectiveRequest.form() == null ? null : effectiveRequest.form().groupName(), true);

        if (!isDraft) {
            validateRequiredFields(effectiveRequest);
        }

        String orderNo;
        boolean promoted = false;
        if (isDraft) {
            orderNo = null;
        } else if (existingOrderNo.isEmpty()) {
            orderNo = allocateUniqueSampleOrderNo(year);
            promoted = true;
        } else {
            orderNo = existingOrderNo;
        }

        LocalDateTime now = LocalDateTime.now();
        String actor = normalizeOperator(operator);
        applyRequest(entity, effectiveRequest, orderNo, now);
        if (isDraft) {
            entity.setOrderStatus(DRAFT_ORDER_STATUS);
            entity.setStatusDate(DATE_FORMATTER.format(now));
        } else {
            if (trimToEmpty(entity.getOrderStatus()).isEmpty() || DRAFT_ORDER_STATUS.equals(trimToEmpty(entity.getOrderStatus()))) {
                entity.setOrderStatus(DEFAULT_ORDER_STATUS);
                entity.setStatusDate(DATE_FORMATTER.format(now));
            } else if (trimToEmpty(entity.getStatusDate()).isEmpty()) {
                entity.setStatusDate(DATE_FORMATTER.format(now));
            }
        }
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(now);
        entity.setVersion(currentVersion + 1);

        int updatedRows = sampleOrderMapper.updateWithVersion(entity, currentVersion);
        if (updatedRows == 0) {
            throw new BizException("样板单正在被其他用户修改，请稍后重试保存");
        }

        SampleOrderChangeTracker tracker = new SampleOrderChangeTracker(objectMapper);
        List<SampleOrderChangeItemVO> changes = tracker.diff(beforeSnapshot, entity);
        if (promoted || !changes.isEmpty()) {
            String action = promoted
                    ? SampleOrderChangeTracker.ACTION_PROMOTE
                    : (isDraft ? SampleOrderChangeTracker.ACTION_UPDATE_DRAFT : SampleOrderChangeTracker.ACTION_UPDATE);
            recordChangeLog(entity, action, tracker.buildSummary(action, entity, changes), changes, actor, now);
        }

        return toDetailVO(entity, autoMerged, mergedWithOperator);
    }

    private void validateRequiredFields(SampleOrderSaveRequest request) {
        if (request.form() == null || trimToEmpty(request.form().season()).isEmpty()) {
            throw new BizException("请选择季节");
        }
    }

    private String allocateUniqueSampleOrderNo(int year) {
        String orderNo = nextSampleOrderNo(year).sampleOrderNo();
        Long existingCount = sampleOrderMapper.selectCount(
                Wrappers.<SampleOrder>lambdaQuery().eq(SampleOrder::getSampleOrderNo, orderNo)
        );
        if (existingCount != null && existingCount > 0) {
            throw new BizException("样板单编号已存在: " + orderNo);
        }
        return orderNo;
    }

    @Transactional
    public void delete(long id) {
        delete(id, SalesGroupScope.unrestrictedScope());
    }

    @Transactional
    public void delete(long id, SalesGroupScope scope) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (!effectiveScope.unrestricted()) {
            SampleOrder entity = sampleOrderMapper.selectById(id);
            if (entity == null) {
                throw new BizException("样板单不存在");
            }
            if (!effectiveScope.canAccess(entity.getGroupName())) {
                throw new BizException("无权删除该销售分组的样板单");
            }
        }
        int deleted = sampleOrderMapper.deleteById(id);
        if (deleted == 0) {
            throw new BizException("样板单不存在");
        }
    }

    public SampleOrderChangeLogPage listChangeLogs(long sampleOrderId, int page, int size) {
        return listChangeLogs(sampleOrderId, page, size, SalesGroupScope.unrestrictedScope());
    }

    public SampleOrderChangeLogPage listChangeLogs(long sampleOrderId, int page, int size, SalesGroupScope scope) {
        SampleOrder entity = sampleOrderMapper.selectById(sampleOrderId);
        if (entity == null) {
            throw new BizException("样板单不存在");
        }
        requireReadAccess(scope, entity.getGroupName());
        LambdaQueryWrapper<SampleOrderChangeLog> query = Wrappers.<SampleOrderChangeLog>lambdaQuery()
                .eq(SampleOrderChangeLog::getSampleOrderId, sampleOrderId)
                .orderByDesc(SampleOrderChangeLog::getCreatedAt)
                .orderByDesc(SampleOrderChangeLog::getId);
        Page<SampleOrderChangeLog> result = sampleOrderChangeLogMapper.selectPage(new Page<>(page, size), query);
        List<SampleOrderChangeLogVO> records = result.getRecords().stream()
                .map(this::toChangeLogVO)
                .toList();
        return new SampleOrderChangeLogPage(records, result.getTotal());
    }

    private static void requireReadAccess(SalesGroupScope scope, String groupName) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (!effectiveScope.canAccess(groupName)) {
            throw new BizException("无权访问该销售分组的样板单");
        }
    }

    private static void requireWriteExistingAccess(SalesGroupScope scope, String groupName) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (!effectiveScope.canAccess(groupName)) {
            throw new BizException("无权操作该销售分组的样板单");
        }
    }

    private static void validateWriteSalesGroup(SalesGroupScope scope, String groupName, boolean updating) {
        SalesGroupScope effectiveScope = scope == null ? SalesGroupScope.emptyScope() : scope;
        if (effectiveScope.unrestricted()) {
            return;
        }
        if (effectiveScope.isEmpty()) {
            throw new BizException(updating ? "当前账号未关联销售分组，无法修改样板单" : "当前账号未关联销售分组，无法新建样板单");
        }
        String normalized = trimToEmpty(groupName);
        if (normalized.isEmpty()) {
            throw new BizException("请选择有权限的销售分组");
        }
        if (!effectiveScope.canAccess(normalized)) {
            throw new BizException(updating
                    ? "无权将样板单修改为销售分组「" + normalized + "」"
                    : "无权操作销售分组「" + normalized + "」的样板单");
        }
    }

    private void recordChangeLog(
            SampleOrder entity,
            String action,
            String summary,
            List<SampleOrderChangeItemVO> changes,
            String operator,
            LocalDateTime now
    ) {
        if (entity.getId() == null) {
            return;
        }
        SampleOrderChangeLog log = new SampleOrderChangeLog();
        log.setSampleOrderId(entity.getId());
        log.setSampleOrderNo(entity.getSampleOrderNo());
        log.setAction(action);
        log.setActionLabel(SampleOrderChangeTracker.actionLabelOf(action));
        log.setSummary(summary);
        log.setChangesJson(writeChangesJson(changes));
        log.setOperator(operator);
        log.setCreatedAt(now);
        sampleOrderChangeLogMapper.insert(log);
    }

    private SampleOrderChangeLogVO toChangeLogVO(SampleOrderChangeLog log) {
        return new SampleOrderChangeLogVO(
                log.getId(),
                log.getSampleOrderId(),
                nullToEmpty(log.getSampleOrderNo()),
                nullToEmpty(log.getAction()),
                nullToEmpty(log.getActionLabel()),
                nullToEmpty(log.getSummary()),
                readChangesJson(log.getChangesJson()),
                nullToEmpty(log.getOperator()),
                formatDateTime(log.getCreatedAt())
        );
    }

    private String writeChangesJson(List<SampleOrderChangeItemVO> changes) {
        try {
            return objectMapper.writeValueAsString(changes == null ? List.of() : changes);
        } catch (JsonProcessingException e) {
            throw new BizException("序列化样板单修改日志失败");
        }
    }

    private List<SampleOrderChangeItemVO> readChangesJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private void applyRequest(SampleOrder entity, SampleOrderSaveRequest request, String orderNo, LocalDateTime now) {
        SampleOrderSaveRequest.FormData form = request.form();
        entity.setSampleOrderNo(orderNo);
        entity.setGroupName(trimToEmpty(form.groupName()));
        entity.setOrderDate(trimToEmpty(form.orderDate()).isEmpty() ? DATE_FORMATTER.format(now) : trimToEmpty(form.orderDate()));
        entity.setSeason(trimToEmpty(form.season()));
        entity.setCode(trimToEmpty(form.code()));
        entity.setStyleName(trimToEmpty(form.styleName()));
        entity.setCustomer(trimToEmpty(form.customer()));
        entity.setAgent(trimToEmpty(form.agent()));
        entity.setFactory(trimToEmpty(form.factory()));
        entity.setSampleType(trimToEmpty(form.sampleType()));
        entity.setDeliveryDate(trimToEmpty(form.deliveryDate()));
        entity.setMerchandiser(trimToEmpty(form.merchandiser()));
        entity.setPatternMaker(trimToEmpty(form.patternMaker()));
        entity.setCurrency(trimToEmpty(form.currency()));
        entity.setExchangeRate(trimToEmpty(form.exchangeRate()));
        entity.setPatternFinishDate(trimToEmpty(form.patternFinishDate()));
        entity.setSampleFinishDate(trimToEmpty(form.sampleFinishDate()));
        entity.setRoundNo(trimToEmpty(form.roundNo()));
        entity.setWorkSeconds(trimToEmpty(form.workSeconds()));
        entity.setGst(trimToEmpty(form.gst()));
        entity.setLaborPrice(trimToEmpty(form.laborPrice()));
        entity.setOrderStatus(trimToEmpty(form.orderStatus()));
        entity.setStatusDate(trimToEmpty(form.statusDate()));
        entity.setStatusRemark(trimToEmpty(form.statusRemark()));

        JsonNode styleNode = request.style();
        entity.setStyleNo(styleNode != null && styleNode.has("styleNo") ? trimToEmpty(styleNode.path("styleNo").asText("")) : "");
        entity.setStyleJson(writeJson(styleNode));
        entity.setBomItemsJson(writeJson(request.bomItems()));
        entity.setImagesJson(writeJson(request.images()));
        entity.setInstructionsJson(writeJson(request.instructions()));
    }

    private SampleOrderSummaryVO toSummaryVO(SampleOrder entity) {
        return new SampleOrderSummaryVO(
                entity.getId(),
                nullToEmpty(entity.getSampleOrderNo()),
                nullToEmpty(entity.getGroupName()),
                nullToEmpty(entity.getOrderDate()),
                nullToEmpty(entity.getSeason()),
                nullToEmpty(entity.getStyleNo()),
                nullToEmpty(entity.getStyleName()),
                nullToEmpty(entity.getCustomer()),
                nullToEmpty(entity.getFactory()),
                nullToEmpty(entity.getSampleType()),
                nullToEmpty(entity.getDeliveryDate()),
                nullToEmpty(entity.getMerchandiser()),
                nullToEmpty(entity.getOrderStatus()),
                resolveSummaryImageUrl(entity.getImagesJson()),
                nullToEmpty(entity.getCreatedBy()),
                formatDateTime(entity.getCreatedAt()),
                nullToEmpty(entity.getUpdatedBy()),
                formatDateTime(entity.getUpdatedAt())
        );
    }

    private void applySnapshot(SampleOrder entity, SampleOrderMerger.Snapshot snapshot, String orderNo, LocalDateTime now) {
        SampleOrderSaveRequest synthetic = new SampleOrderSaveRequest(
                snapshot.form(),
                snapshot.style(),
                snapshot.bomItems(),
                snapshot.images(),
                snapshot.instructions()
        );
        applyRequest(entity, synthetic, orderNo, now);
    }

    private SampleOrderMerger.Snapshot toMergerSnapshot(SampleOrder entity) {
        SampleOrderSaveRequest.FormData form = new SampleOrderSaveRequest.FormData(
                nullToEmpty(entity.getSampleOrderNo()),
                nullToEmpty(entity.getGroupName()),
                nullToEmpty(entity.getOrderDate()),
                nullToEmpty(entity.getSeason()),
                nullToEmpty(entity.getCode()),
                nullToEmpty(entity.getStyleName()),
                nullToEmpty(entity.getCustomer()),
                nullToEmpty(entity.getAgent()),
                nullToEmpty(entity.getFactory()),
                nullToEmpty(entity.getSampleType()),
                nullToEmpty(entity.getDeliveryDate()),
                nullToEmpty(entity.getMerchandiser()),
                nullToEmpty(entity.getPatternMaker()),
                nullToEmpty(entity.getCurrency()),
                nullToEmpty(entity.getExchangeRate()),
                nullToEmpty(entity.getPatternFinishDate()),
                nullToEmpty(entity.getSampleFinishDate()),
                nullToEmpty(entity.getRoundNo()),
                nullToEmpty(entity.getWorkSeconds()),
                nullToEmpty(entity.getGst()),
                nullToEmpty(entity.getLaborPrice()),
                nullToEmpty(entity.getOrderStatus()),
                nullToEmpty(entity.getStatusDate()),
                nullToEmpty(entity.getStatusRemark())
        );
        return new SampleOrderMerger.Snapshot(
                form,
                readJson(entity.getStyleJson()),
                readJson(entity.getBomItemsJson()),
                readJson(entity.getImagesJson()),
                readJson(entity.getInstructionsJson())
        );
    }

    private SampleOrderDetailVO toDetailVO(SampleOrder entity) {
        return toDetailVO(entity, false, "");
    }

    private SampleOrderDetailVO toDetailVO(SampleOrder entity, boolean merged, String mergedWithOperator) {
        SampleOrderDetailVO.FormData form = new SampleOrderDetailVO.FormData(
                nullToEmpty(entity.getSampleOrderNo()),
                nullToEmpty(entity.getGroupName()),
                nullToEmpty(entity.getOrderDate()),
                nullToEmpty(entity.getSeason()),
                nullToEmpty(entity.getCode()),
                nullToEmpty(entity.getStyleName()),
                nullToEmpty(entity.getCustomer()),
                nullToEmpty(entity.getAgent()),
                nullToEmpty(entity.getFactory()),
                nullToEmpty(entity.getSampleType()),
                nullToEmpty(entity.getDeliveryDate()),
                nullToEmpty(entity.getMerchandiser()),
                nullToEmpty(entity.getPatternMaker()),
                nullToEmpty(entity.getCurrency()),
                nullToEmpty(entity.getExchangeRate()),
                nullToEmpty(entity.getPatternFinishDate()),
                nullToEmpty(entity.getSampleFinishDate()),
                nullToEmpty(entity.getRoundNo()),
                nullToEmpty(entity.getWorkSeconds()),
                nullToEmpty(entity.getGst()),
                nullToEmpty(entity.getLaborPrice()),
                nullToEmpty(entity.getCreatedBy()),
                formatDateTime(entity.getCreatedAt()),
                nullToEmpty(entity.getUpdatedBy()),
                formatDateTime(entity.getUpdatedAt()),
                nullToEmpty(entity.getOrderStatus()),
                nullToEmpty(entity.getStatusDate()),
                nullToEmpty(entity.getStatusRemark())
        );
        return new SampleOrderDetailVO(
                entity.getId(),
                entity.getVersion() != null && entity.getVersion() > 0 ? entity.getVersion() : 1,
                merged,
                nullToEmpty(mergedWithOperator),
                form,
                readJson(entity.getStyleJson()),
                readJson(entity.getBomItemsJson()),
                readJson(entity.getImagesJson()),
                readJson(entity.getInstructionsJson())
        );
    }

    private String resolveSummaryImageUrl(String imagesJson) {
        if (imagesJson == null || imagesJson.isBlank()) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(imagesJson);
            if (root == null || !root.isArray()) {
                return "";
            }
            String firstUrl = "";
            for (JsonNode item : root) {
                if (item == null || !item.isObject()) {
                    continue;
                }
                String url = trimToEmpty(item.path("url").asText(""));
                if (url.isEmpty()) {
                    continue;
                }
                if (firstUrl.isEmpty()) {
                    firstUrl = url;
                }
                String imageType = trimToEmpty(item.path("imageType").asText(""));
                if (STYLE_IMAGE_TYPE.equals(imageType)) {
                    return url;
                }
            }
            return firstUrl;
        } catch (JsonProcessingException e) {
            return "";
        }
    }

    private String writeJson(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new BizException("序列化样板单明细数据失败");
        }
    }

    private JsonNode readJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException e) {
            throw new BizException("解析样板单明细数据失败");
        }
    }

    private static String normalizeOperator(String operator) {
        String trimmed = trimToEmpty(operator);
        return trimmed.isEmpty() ? "SYSTEM" : trimmed;
    }

    private static String formatDateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME_FORMATTER.format(value);
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
