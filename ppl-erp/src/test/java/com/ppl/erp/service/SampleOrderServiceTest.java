package com.ppl.erp.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.ppl.erp.vo.SampleOrderChangeLogPage;
import com.ppl.erp.vo.SampleOrderCurrencyOption;
import com.ppl.erp.vo.SampleOrderDetailVO;
import com.ppl.erp.vo.SampleOrderNoVO;
import com.ppl.erp.vo.SampleOrderPage;
import com.ppl.erp.vo.SampleOrderPartnerOption;
import com.ppl.erp.vo.SampleOrderSalesGroupOption;
import com.ppl.erp.vo.SampleOrderSampleTypeOption;
import com.ppl.erp.vo.SampleOrderSeasonOption;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SampleOrderServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void buildsSeasonOptionsWithCurrentYearAndNextTwoYears() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        Season ss = new Season();
        ss.setCode("SS");
        ss.setDisabled(false);
        Season aw = new Season();
        aw.setCode("AW");
        aw.setDisabled(false);
        when(mapper.selectList(any())).thenReturn(List.of(ss, aw));

        List<SampleOrderSeasonOption> result = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper)
                .listSeasonOptions(2026);

        assertThat(result).containsExactly(
                new SampleOrderSeasonOption("SS", List.of("SS26", "SS27", "SS28")),
                new SampleOrderSeasonOption("AW", List.of("AW26", "AW27", "AW28"))
        );
    }

    @Test
    void padsTwoDigitYearAcrossCenturyBoundary() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        Season ss = new Season();
        ss.setCode("SS");
        ss.setDisabled(false);
        when(mapper.selectList(any())).thenReturn(List.of(ss));

        List<SampleOrderSeasonOption> result = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper)
                .listSeasonOptions(2099);

        assertThat(result).containsExactly(
                new SampleOrderSeasonOption("SS", List.of("SS99", "SS00", "SS01"))
        );
    }

    @Test
    void listsEnabledSalesGroupOptions() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SalesGroupMapper salesGroupMapper = mock(SalesGroupMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SalesGroup t1 = new SalesGroup();
        t1.setCode("T1");
        t1.setDescription("日本科");
        t1.setDisabled(false);
        SalesGroup t2 = new SalesGroup();
        t2.setCode("T2");
        t2.setDescription("欧美1科");
        t2.setDisabled(false);
        when(salesGroupMapper.selectList(any())).thenReturn(List.of(t1, t2));

        List<SampleOrderSalesGroupOption> result = new SampleOrderService(mapper, salesGroupMapper, mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper)
                .listSalesGroupOptions();

        assertThat(result).containsExactly(
                new SampleOrderSalesGroupOption("T1", "日本科"),
                new SampleOrderSalesGroupOption("T2", "欧美1科")
        );
    }

    @Test
    void listsEnabledSampleTypeOptions() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleTypeMapper sampleTypeMapper = mock(SampleTypeMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleType t1 = new SampleType();
        t1.setCode("01");
        t1.setDescription("头样|款式样");
        t1.setDisabled(false);
        SampleType t12 = new SampleType();
        t12.setCode("12");
        t12.setDescription("船样");
        t12.setDisabled(false);
        when(sampleTypeMapper.selectList(any())).thenReturn(List.of(t1, t12));

        List<SampleOrderSampleTypeOption> result = new SampleOrderService(mapper, mock(SalesGroupMapper.class), sampleTypeMapper, mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper)
                .listSampleTypeOptions();

        assertThat(result).containsExactly(
                new SampleOrderSampleTypeOption("01", "头样|款式样"),
                new SampleOrderSampleTypeOption("12", "船样")
        );
    }

    @Test
    void generatesUniqueIncreasingSampleOrderNumbers() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        AtomicLong counter = new AtomicLong(0);
        when(seqMapper.insert(any(SampleOrderNoSeq.class))).thenAnswer(invocation -> {
            SampleOrderNoSeq entity = invocation.getArgument(0);
            entity.setId(counter.incrementAndGet());
            return 1;
        });

        SampleOrderService service = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper);

        SampleOrderNoVO first = service.nextSampleOrderNo(2026);
        SampleOrderNoVO second = service.nextSampleOrderNo(2026);
        SampleOrderNoVO nextYear = service.nextSampleOrderNo(2027);

        assertThat(first).isEqualTo(new SampleOrderNoVO("SM26-0001", 1L));
        assertThat(second).isEqualTo(new SampleOrderNoVO("SM26-0002", 2L));
        assertThat(nextYear).isEqualTo(new SampleOrderNoVO("SM27-0003", 3L));
        verify(seqMapper, times(3)).updateById(any(SampleOrderNoSeq.class));
    }

    @Test
    void formatsSampleOrderNumberWithCenturyRolloverAndFiveDigitSeq() {
        assertThat(SampleOrderService.formatSampleOrderNo(2000, 1)).isEqualTo("SM00-0001");
        assertThat(SampleOrderService.formatSampleOrderNo(2026, 10000)).isEqualTo("SM26-10000");
    }

    @Test
    void createsSampleOrderAndGeneratesServerOrderNo() throws Exception {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        when(seqMapper.insert(any(SampleOrderNoSeq.class))).thenAnswer(invocation -> {
            SampleOrderNoSeq entity = invocation.getArgument(0);
            entity.setId(1L);
            return 1;
        });
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(orderMapper.insert(any(SampleOrder.class))).thenAnswer(invocation -> {
            SampleOrder entity = invocation.getArgument(0);
            entity.setId(101L);
            return 1;
        });

        SampleOrderService service = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper);
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "一组", "2026/12/14", "SS26", "C01", "羽绒外套",
                        "CUST01", "", "FAC01", "开发样", "2026/12/30", "FRED",
                        "张师傅", "USD", "7.2000", "", "", "1", "", "", "", "", "", ""
                ),
                objectMapper.readTree("{\"styleNo\":\"ST-001\",\"colors\":[]}"),
                objectMapper.readTree("[{\"id\":\"b1\",\"materialType\":\"BK\"}]"),
                objectMapper.readTree("[]"),
                objectMapper.readTree("{\"inst-customer\":\"<p>客人特别要求</p>\"}")
        );

        SampleOrderDetailVO created = service.create(request, "fred", 2026);

        assertThat(created.id()).isEqualTo(101L);
        assertThat(created.form().sampleOrderNo()).isEqualTo("SM26-0001");
        assertThat(created.form().orderStatus()).isEqualTo("已保存");
        assertThat(created.form().createdBy()).isEqualTo("fred");
        assertThat(created.form().updatedBy()).isEqualTo("fred");
        assertThat(created.style().path("styleNo").asText()).isEqualTo("ST-001");
        assertThat(created.bomItems()).hasSize(1);
        assertThat(created.instructions().path("inst-customer").asText()).isEqualTo("<p>客人特别要求</p>");
    }

    @Test
    void updatePreservesServerGeneratedSampleOrderNo() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrder existing = new SampleOrder();
        existing.setId(101L);
        existing.setSampleOrderNo("SM26-0001");
        existing.setCreatedBy("fred");
        existing.setVersion(1);
        when(orderMapper.selectByIdForUpdate(101L)).thenReturn(existing);
        when(orderMapper.updateWithVersion(any(SampleOrder.class), anyInt())).thenReturn(1);

        SampleOrderService service = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper);
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "TAMPERED-9999", "二组", "2026/12/14", "AW26", "", "风衣",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""
                ),
                null, null, null, null
        );

        SampleOrderDetailVO updated = service.update(101L, request, "alice");

        assertThat(updated.form().sampleOrderNo()).isEqualTo("SM26-0001");
        assertThat(updated.form().season()).isEqualTo("AW26");
        assertThat(updated.form().updatedBy()).isEqualTo("alice");
    }

    @Test
    void rejectsDuplicateSampleOrderNoOnCreate() {
        SeasonMapper mapper = mock(SeasonMapper.class);
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        when(seqMapper.insert(any(SampleOrderNoSeq.class))).thenAnswer(invocation -> {
            SampleOrderNoSeq entity = invocation.getArgument(0);
            entity.setId(1L);
            return 1;
        });
        when(orderMapper.selectCount(any())).thenReturn(1L);

        SampleOrderService service = new SampleOrderService(mapper, mock(SalesGroupMapper.class), mock(SampleTypeMapper.class), mock(CurrencyMapper.class), mock(PartnerRepository.class), seqMapper, orderMapper, mock(SampleOrderChangeLogMapper.class), objectMapper);
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "", "", "SS26", "", "",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""
                ),
                null, null, null, null
        );

        assertThatThrownBy(() -> service.create(request, "fred", 2026))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("SM26-0001");
    }

    @Test
    void listsEnabledPartnerOptionsForAllowedKindsOnly() {
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        when(partnerRepository.search(
                new PartnerRepository.Search("", List.of("CUSTOMER"), Boolean.FALSE),
                100,
                0L
        )).thenReturn(List.of(
                new PartnerRepository.Company(1L, "C01", "客户甲", "", "", "", "", "", LocalDateTime.now(), "admin")
        ));

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                partnerRepository,
                mock(SampleOrderNoSeqMapper.class),
                mock(SampleOrderMapper.class),
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );

        assertThat(service.listPartnerOptions(PartnerKind.CUSTOMER, "", 100))
                .containsExactly(new SampleOrderPartnerOption(1L, "C01", "客户甲"));
        assertThatThrownBy(() -> service.listPartnerOptions(PartnerKind.BANK, "", 100))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不支持的往来单位身份");
    }

    @Test
    void listsEnabledCurrencyOptions() {
        CurrencyMapper currencyMapper = mock(CurrencyMapper.class);
        Currency usd = new Currency();
        usd.setId(2L);
        usd.setCode("USD");
        usd.setName("美元");
        usd.setExchangeRate(new BigDecimal("7.2000"));
        usd.setDisabled(false);
        when(currencyMapper.selectList(any())).thenReturn(List.of(usd));

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                currencyMapper,
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                mock(SampleOrderMapper.class),
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );

        assertThat(service.listCurrencyOptions())
                .containsExactly(new SampleOrderCurrencyOption(2L, "USD", "美元", new BigDecimal("7.2000")));
    }

    @Test
    void listPrefersStyleImageOtherwiseFallsBackToFirstImage() {
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);

        SampleOrder withStyleImage = new SampleOrder();
        withStyleImage.setId(1L);
        withStyleImage.setSampleOrderNo("SM26-0001");
        withStyleImage.setImagesJson("""
                [
                  {"id":"1","imageType":"正面图","url":"/img/front.png"},
                  {"id":"2","imageType":"款式图","url":"/img/style.png"},
                  {"id":"3","imageType":"款式图","url":"/img/style-2.png"}
                ]
                """);

        SampleOrder withoutStyleImage = new SampleOrder();
        withoutStyleImage.setId(2L);
        withoutStyleImage.setSampleOrderNo("SM26-0002");
        withoutStyleImage.setImagesJson("""
                [
                  {"id":"1","imageType":"背面图","url":"/img/back.png"},
                  {"id":"2","imageType":"细节图","url":"/img/detail.png"}
                ]
                """);

        SampleOrder withoutImages = new SampleOrder();
        withoutImages.setId(3L);
        withoutImages.setSampleOrderNo("SM26-0003");
        withoutImages.setImagesJson("[]");

        Page<SampleOrder> page = new Page<>(1, 20);
        page.setRecords(List.of(withStyleImage, withoutStyleImage, withoutImages));
        page.setTotal(3L);
        when(orderMapper.selectPage(any(), any())).thenReturn(page);

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                orderMapper,
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );

        SampleOrderPage result = service.list("", 1, 20);

        assertThat(result.records()).hasSize(3);
        assertThat(result.records().get(0).imageUrl()).isEqualTo("/img/style.png");
        assertThat(result.records().get(1).imageUrl()).isEqualTo("/img/back.png");
        assertThat(result.records().get(2).imageUrl()).isEqualTo("");
    }

    @Test
    void createsDraftWithoutRequiredValidationOrOrderNo() {
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        when(orderMapper.insert(any(SampleOrder.class))).thenAnswer(invocation -> {
            SampleOrder entity = invocation.getArgument(0);
            entity.setId(201L);
            return 1;
        });

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                seqMapper,
                orderMapper,
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "", "", "", "", "草稿款",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""
                ),
                null, null, null, null, Boolean.TRUE
        );

        SampleOrderDetailVO created = service.create(request, "fred", 2026);

        assertThat(created.id()).isEqualTo(201L);
        assertThat(created.form().sampleOrderNo()).isEmpty();
        assertThat(created.form().orderStatus()).isEqualTo("暂存");
        verify(seqMapper, never()).insert(any(SampleOrderNoSeq.class));
    }

    @Test
    void rejectsNonDraftCreateWhenSeasonIsBlank() {
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                seqMapper,
                mock(SampleOrderMapper.class),
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "", "", "", "", "",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""
                ),
                null, null, null, null, Boolean.FALSE
        );

        assertThatThrownBy(() -> service.create(request, "fred", 2026))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("请选择季节");
        verify(seqMapper, never()).insert(any(SampleOrderNoSeq.class));
    }

    @Test
    void promotesDraftToSavedAndGeneratesOrderNo() {
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        when(seqMapper.insert(any(SampleOrderNoSeq.class))).thenAnswer(invocation -> {
            SampleOrderNoSeq entity = invocation.getArgument(0);
            entity.setId(5L);
            return 1;
        });
        when(orderMapper.selectCount(any())).thenReturn(0L);

        SampleOrder draft = new SampleOrder();
        draft.setId(201L);
        draft.setSampleOrderNo(null);
        draft.setOrderStatus("暂存");
        draft.setCreatedBy("fred");
        draft.setVersion(1);
        when(orderMapper.selectByIdForUpdate(201L)).thenReturn(draft);
        when(orderMapper.updateWithVersion(any(SampleOrder.class), anyInt())).thenReturn(1);

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                seqMapper,
                orderMapper,
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );

        SampleOrderSaveRequest stillDraft = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "", "", "", "", "继续暂存",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "暂存", "", ""
                ),
                null, null, null, null, Boolean.TRUE
        );
        SampleOrderDetailVO updatedDraft = service.update(201L, stillDraft, "fred", 2026);
        assertThat(updatedDraft.form().sampleOrderNo()).isEmpty();
        assertThat(updatedDraft.form().orderStatus()).isEqualTo("暂存");
        verify(seqMapper, never()).insert(any(SampleOrderNoSeq.class));

        SampleOrderSaveRequest promote = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "", "", "SS26", "", "正式保存",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "暂存", "", ""
                ),
                null, null, null, null, Boolean.FALSE
        );
        SampleOrderDetailVO saved = service.update(201L, promote, "alice", 2026);
        assertThat(saved.form().sampleOrderNo()).isEqualTo("SM26-0005");
        assertThat(saved.form().orderStatus()).isEqualTo("已保存");
    }

    @Test
    void rejectsDraftUpdateForOrderWithExistingOrderNo() {
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrder existing = new SampleOrder();
        existing.setId(101L);
        existing.setSampleOrderNo("SM26-0001");
        existing.setOrderStatus("已保存");
        existing.setVersion(1);
        when(orderMapper.selectByIdForUpdate(101L)).thenReturn(existing);

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                orderMapper,
                mock(SampleOrderChangeLogMapper.class),
                objectMapper
        );
        SampleOrderSaveRequest request = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "SM26-0001", "", "", "", "", "",
                        "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "已保存", "", ""
                ),
                null, null, null, null, Boolean.TRUE
        );

        assertThatThrownBy(() -> service.update(101L, request, "fred", 2026))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已生成样板单号的单据不能暂存");
    }

    @Test
    void recordsChangeLogsOnCreateUpdateAndSkipsNoOpUpdate() throws Exception {
        SampleOrderNoSeqMapper seqMapper = mock(SampleOrderNoSeqMapper.class);
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrderChangeLogMapper changeLogMapper = mock(SampleOrderChangeLogMapper.class);

        when(seqMapper.insert(any(SampleOrderNoSeq.class))).thenAnswer(invocation -> {
            SampleOrderNoSeq seq = invocation.getArgument(0);
            seq.setId(9L);
            return 1;
        });
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(orderMapper.insert(any(SampleOrder.class))).thenAnswer(invocation -> {
            SampleOrder entity = invocation.getArgument(0);
            entity.setId(301L);
            return 1;
        });

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                seqMapper,
                orderMapper,
                changeLogMapper,
                objectMapper
        );

        SampleOrderSaveRequest createReq = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                        "CUST01", "", "FAC01", "01", "2026/12/30", "FRED",
                        "张师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
                ),
                objectMapper.readTree("{\"styleNo\":\"ST-001\",\"colors\":[{\"id\":\"c1\",\"color\":\"RED\",\"color2\":\"红\"}],\"sizes\":[{\"id\":\"s1\",\"size\":\"M\"}],\"quantities\":{\"c1\":{\"s1\":\"2\"}}}"),
                objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"description\":\"大身面料\",\"consumption\":\"1.5\",\"consumptionUnit\":\"M\"}]"),
                objectMapper.readTree("[{\"id\":\"img1\",\"name\":\"款式正面\",\"imageType\":\"款式图\",\"isDefault\":true,\"selected\":false}]"),
                objectMapper.readTree("{\"inst-customer\":\"<p>初始客人要求</p>\"}")
        );

        service.create(createReq, "fred", 2026);

        ArgumentCaptor<SampleOrderChangeLog> captor = ArgumentCaptor.forClass(SampleOrderChangeLog.class);
        verify(changeLogMapper, times(1)).insert(captor.capture());
        SampleOrderChangeLog createLog = captor.getValue();
        assertThat(createLog.getSampleOrderId()).isEqualTo(301L);
        assertThat(createLog.getSampleOrderNo()).isEqualTo("SM26-0009");
        assertThat(createLog.getAction()).isEqualTo("CREATE");
        assertThat(createLog.getActionLabel()).isEqualTo("新建保存");
        assertThat(createLog.getOperator()).isEqualTo("fred");
        assertThat(createLog.getSummary()).contains("SM26-0009");

        // 模拟数据库中已保存的实体
        SampleOrder stored = new SampleOrder();
        stored.setId(301L);
        stored.setSampleOrderNo("SM26-0009");
        stored.setGroupName("T1");
        stored.setOrderDate("2026/12/18");
        stored.setSeason("SS26");
        stored.setCode("C01");
        stored.setStyleName("羽绒外套");
        stored.setCustomer("CUST01");
        stored.setFactory("FAC01");
        stored.setSampleType("01");
        stored.setDeliveryDate("2026/12/30");
        stored.setMerchandiser("FRED");
        stored.setPatternMaker("张师傅");
        stored.setCurrency("USD");
        stored.setExchangeRate("7.2000");
        stored.setRoundNo("1");
        stored.setOrderStatus("已保存");
        stored.setStatusDate("2026/12/18");
        stored.setStyleNo("ST-001");
        stored.setStyleJson(createReq.style().toString());
        stored.setBomItemsJson(createReq.bomItems().toString());
        stored.setImagesJson(createReq.images().toString());
        stored.setInstructionsJson(createReq.instructions().toString());
        stored.setVersion(1);
        when(orderMapper.selectByIdForUpdate(301L)).thenReturn(stored);
        when(orderMapper.updateWithVersion(any(SampleOrder.class), anyInt())).thenReturn(1);

        // 无实质变化（仅图片 selected UI 标志不同）不新增修改日志
        SampleOrderSaveRequest noOpReq = new SampleOrderSaveRequest(
                createReq.form(),
                createReq.style(),
                createReq.bomItems(),
                objectMapper.readTree("[{\"id\":\"img1\",\"name\":\"款式正面\",\"imageType\":\"款式图\",\"isDefault\":true,\"selected\":true}]"),
                createReq.instructions()
        );
        service.update(301L, noOpReq, "fred", 2026);
        verify(changeLogMapper, times(1)).insert(any(SampleOrderChangeLog.class));

        // 实质变更：修改客户、数量、BOM单耗、生产指令
        SampleOrderSaveRequest modifiedReq = new SampleOrderSaveRequest(
                new SampleOrderSaveRequest.FormData(
                        "SM26-0009", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                        "CUST02", "", "FAC01", "01", "2026/12/30", "FRED",
                        "张师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
                ),
                objectMapper.readTree("{\"styleNo\":\"ST-001\",\"colors\":[{\"id\":\"c1\",\"color\":\"RED\",\"color2\":\"红\"}],\"sizes\":[{\"id\":\"s1\",\"size\":\"M\"}],\"quantities\":{\"c1\":{\"s1\":\"5\"}}}"),
                objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"description\":\"大身面料\",\"consumption\":\"1.8\",\"consumptionUnit\":\"M\"}]"),
                createReq.images(),
                objectMapper.readTree("{\"inst-customer\":\"<p>更新后的客人要求</p>\"}")
        );
        service.update(301L, modifiedReq, "alice", 2026);

        ArgumentCaptor<SampleOrderChangeLog> updateCaptor = ArgumentCaptor.forClass(SampleOrderChangeLog.class);
        verify(changeLogMapper, times(2)).insert(updateCaptor.capture());
        SampleOrderChangeLog updateLog = updateCaptor.getAllValues().get(1);
        assertThat(updateLog.getAction()).isEqualTo("UPDATE");
        assertThat(updateLog.getActionLabel()).isEqualTo("修改保存");
        assertThat(updateLog.getOperator()).isEqualTo("alice");
        assertThat(updateLog.getSummary()).contains("修改了 4 项");
        assertThat(updateLog.getChangesJson())
                .contains("CUST01", "CUST02")
                .contains("数量 [RED (红) / M]")
                .contains("单耗")
                .contains("客人要求");
    }

    @Test
    void listsChangeLogsForSampleOrder() {
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrderChangeLogMapper changeLogMapper = mock(SampleOrderChangeLogMapper.class);
        SampleOrder order = new SampleOrder();
        order.setId(101L);
        order.setSampleOrderNo("SM26-0001");
        when(orderMapper.selectById(101L)).thenReturn(order);

        SampleOrderChangeLog log = new SampleOrderChangeLog();
        log.setId(11L);
        log.setSampleOrderId(101L);
        log.setSampleOrderNo("SM26-0001");
        log.setAction("UPDATE");
        log.setActionLabel("修改保存");
        log.setSummary("修改了 1 项：主表·客户");
        log.setChangesJson("[{\"section\":\"主表\",\"field\":\"客户\",\"changeType\":\"UPDATE\",\"oldValue\":\"C1\",\"newValue\":\"C2\"}]");
        log.setOperator("alice");
        log.setCreatedAt(LocalDateTime.of(2026, 12, 18, 12, 30, 0));

        Page<SampleOrderChangeLog> page = new Page<>(1, 20);
        page.setRecords(List.of(log));
        page.setTotal(1L);
        when(changeLogMapper.selectPage(any(), any())).thenReturn(page);

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                orderMapper,
                changeLogMapper,
                objectMapper
        );

        SampleOrderChangeLogPage result = service.listChangeLogs(101L, 1, 20);
        assertThat(result.total()).isEqualTo(1L);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).operator()).isEqualTo("alice");
        assertThat(result.records().get(0).createdAt()).isEqualTo("2026/12/18 12:30:00");
        assertThat(result.records().get(0).changes()).hasSize(1);
        assertThat(result.records().get(0).changes().get(0).field()).isEqualTo("客户");
    }

    @Test
    void autoMergesConcurrentNonOverlappingEditsWithoutOverwriting() throws Exception {
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrderChangeLogMapper changeLogMapper = mock(SampleOrderChangeLogMapper.class);

        SampleOrderSaveRequest.FormData baseForm = new SampleOrderSaveRequest.FormData(
                "SM26-0010", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                "CUST01", "", "FAC01", "01", "2026/12/30", "FRED",
                "张师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
        );
        var baseStyle = objectMapper.readTree("{\"styleNo\":\"ST-001\",\"sewingGst\":\"10\",\"colors\":[{\"id\":\"c1\",\"color\":\"RED\"}],\"sizes\":[{\"id\":\"s1\",\"size\":\"M\"}],\"quantities\":{\"c1\":{\"s1\":\"2\"}}}");
        var baseBom = objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"1.5\",\"supplier\":\"SUP01\"}]");
        var baseImages = objectMapper.readTree("[{\"id\":\"img1\",\"name\":\"图1\",\"imageType\":\"款式图\",\"isDefault\":true,\"selected\":false}]");
        var baseInstructions = objectMapper.readTree("{\"inst-customer\":\"<p>原客人要求</p>\",\"inst-wash\":\"<p>原水洗要求</p>\"}");

        // User A 已先提交，将数据库推进到 version = 2：修改客户、新增颜色 c2、修改 b1 单耗、新增物料 b2、修改水洗要求
        SampleOrder currentInDb = new SampleOrder();
        currentInDb.setId(401L);
        currentInDb.setSampleOrderNo("SM26-0010");
        currentInDb.setGroupName("T1");
        currentInDb.setOrderDate("2026/12/18");
        currentInDb.setSeason("SS26");
        currentInDb.setCode("C01");
        currentInDb.setStyleName("羽绒外套");
        currentInDb.setCustomer("CUST-A");
        currentInDb.setFactory("FAC01");
        currentInDb.setSampleType("01");
        currentInDb.setDeliveryDate("2026/12/30");
        currentInDb.setMerchandiser("FRED");
        currentInDb.setPatternMaker("张师傅");
        currentInDb.setCurrency("USD");
        currentInDb.setExchangeRate("7.2000");
        currentInDb.setRoundNo("1");
        currentInDb.setOrderStatus("已保存");
        currentInDb.setStatusDate("2026/12/18");
        currentInDb.setStyleNo("ST-001");
        currentInDb.setStyleJson("{\"styleNo\":\"ST-001\",\"sewingGst\":\"10\",\"colors\":[{\"id\":\"c1\",\"color\":\"RED\"},{\"id\":\"c2\",\"color\":\"BLUE\"}],\"sizes\":[{\"id\":\"s1\",\"size\":\"M\"}],\"quantities\":{\"c1\":{\"s1\":\"2\"},\"c2\":{\"s1\":\"3\"}}}");
        currentInDb.setBomItemsJson("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"2.0\",\"supplier\":\"SUP01\"},{\"id\":\"b2\",\"seq\":2,\"materialType\":\"TR\",\"materialNo\":\"MAT-02\",\"consumption\":\"1.0\",\"supplier\":\"SUP02\"}]");
        currentInDb.setImagesJson("[{\"id\":\"img1\",\"name\":\"图1\",\"imageType\":\"款式图\",\"isDefault\":true,\"selected\":false}]");
        currentInDb.setInstructionsJson("{\"inst-customer\":\"<p>原客人要求</p>\",\"inst-wash\":\"<p>A修改的水洗要求</p>\"}");
        currentInDb.setUpdatedBy("alice");
        currentInDb.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 13, 0, 0));
        currentInDb.setVersion(2);

        when(orderMapper.selectByIdForUpdate(401L)).thenReturn(currentInDb);
        when(orderMapper.updateWithVersion(any(SampleOrder.class), anyInt())).thenReturn(1);

        // User B 基于 version = 1 修改了不同字段：修改版师、修改 sewingGst、修改 b1 供应商、新增物料 b3、新增图片 img2、修改客人要求
        SampleOrderSaveRequest.FormData userBForm = new SampleOrderSaveRequest.FormData(
                "SM26-0010", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                "CUST01", "", "FAC01", "01", "2026/12/30", "FRED",
                "李师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
        );
        var userBStyle = objectMapper.readTree("{\"styleNo\":\"ST-001\",\"sewingGst\":\"15\",\"colors\":[{\"id\":\"c1\",\"color\":\"RED\"}],\"sizes\":[{\"id\":\"s1\",\"size\":\"M\"}],\"quantities\":{\"c1\":{\"s1\":\"2\"}}}");
        var userBBom = objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"1.5\",\"supplier\":\"SUP-B\"},{\"id\":\"b3\",\"seq\":2,\"materialType\":\"ZP\",\"materialNo\":\"MAT-03\",\"consumption\":\"1\",\"supplier\":\"SUP03\"}]");
        var userBImages = objectMapper.readTree("[{\"id\":\"img1\",\"name\":\"图1\",\"imageType\":\"款式图\",\"isDefault\":true,\"selected\":false},{\"id\":\"img2\",\"name\":\"图2\",\"imageType\":\"细节图\",\"isDefault\":false,\"selected\":false}]");
        var userBInstructions = objectMapper.readTree("{\"inst-customer\":\"<p>B修改的客人要求</p>\",\"inst-wash\":\"<p>原水洗要求</p>\"}");

        SampleOrderSaveRequest userBReq = new SampleOrderSaveRequest(
                userBForm,
                userBStyle,
                userBBom,
                userBImages,
                userBInstructions,
                Boolean.FALSE,
                1,
                new SampleOrderSaveRequest.BaseSnapshot(baseForm, baseStyle, baseBom, baseImages, baseInstructions)
        );

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                orderMapper,
                changeLogMapper,
                objectMapper
        );

        SampleOrderDetailVO merged = service.update(401L, userBReq, "bob", 2026);

        // 双方修改都完整保留！
        assertThat(merged.version()).isEqualTo(3);
        assertThat(merged.merged()).isTrue();
        assertThat(merged.mergedWithOperator()).isEqualTo("alice");
        assertThat(merged.form().customer()).isEqualTo("CUST-A");      // A 的修改保留
        assertThat(merged.form().patternMaker()).isEqualTo("李师傅");    // B 的修改生效
        assertThat(merged.style().path("sewingGst").asText()).isEqualTo("15");
        assertThat(merged.style().path("colors")).hasSize(2);           // A 新增的 c2 保留
        assertThat(merged.bomItems()).hasSize(3);                       // b1(合并), b2(A新增), b3(B新增)
        assertThat(merged.bomItems().get(0).path("consumption").asText()).isEqualTo("2.0");   // A 对 b1 的修改保留
        assertThat(merged.bomItems().get(0).path("supplier").asText()).isEqualTo("SUP-B");    // B 对 b1 的修改生效
        assertThat(merged.bomItems().get(2).path("seq").asInt()).isEqualTo(3);
        assertThat(merged.images()).hasSize(2);                         // B 新增的图片保留
        assertThat(merged.instructions().path("inst-wash").asText()).isEqualTo("<p>A修改的水洗要求</p>");
        assertThat(merged.instructions().path("inst-customer").asText()).isEqualTo("<p>B修改的客人要求</p>");

        // 修改日志仅记录 bob 的实际改动，不会错误记录 alice 的改动
        ArgumentCaptor<SampleOrderChangeLog> logCaptor = ArgumentCaptor.forClass(SampleOrderChangeLog.class);
        verify(changeLogMapper, times(1)).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getOperator()).isEqualTo("bob");
        assertThat(logCaptor.getValue().getChangesJson())
                .contains("李师傅")
                .contains("SUP-B")
                .doesNotContain("CUST-A");
    }

    @Test
    void reportsStructuredConflictWhenSameFieldEditedDifferently() throws Exception {
        SampleOrderMapper orderMapper = mock(SampleOrderMapper.class);
        SampleOrderChangeLogMapper changeLogMapper = mock(SampleOrderChangeLogMapper.class);

        SampleOrderSaveRequest.FormData baseForm = new SampleOrderSaveRequest.FormData(
                "SM26-0011", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                "CUST01", "", "FAC01", "01", "2026/12/30", "FRED",
                "张师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
        );
        var baseBom = objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"1.5\"}]");

        // User A 修改了交付日期和 b1 单耗
        SampleOrder currentInDb = new SampleOrder();
        currentInDb.setId(402L);
        currentInDb.setSampleOrderNo("SM26-0011");
        currentInDb.setSeason("SS26");
        currentInDb.setCustomer("CUST-A");
        currentInDb.setDeliveryDate("2026/12/25");
        currentInDb.setPatternMaker("张师傅");
        currentInDb.setOrderStatus("已保存");
        currentInDb.setBomItemsJson("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"2.0\"}]");
        currentInDb.setUpdatedBy("alice");
        currentInDb.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 13, 5, 0));
        currentInDb.setVersion(2);
        when(orderMapper.selectByIdForUpdate(402L)).thenReturn(currentInDb);

        // User B 也修改了交付日期（冲突），同时修改了版师（不冲突），且也修改了 b1 单耗（冲突）
        SampleOrderSaveRequest.FormData userBForm = new SampleOrderSaveRequest.FormData(
                "SM26-0011", "T1", "2026/12/18", "SS26", "C01", "羽绒外套",
                "CUST01", "", "FAC01", "01", "2026/12/28", "FRED",
                "李师傅", "USD", "7.2000", "", "", "1", "", "", "", "已保存", "2026/12/18", ""
        );
        var userBBom = objectMapper.readTree("[{\"id\":\"b1\",\"seq\":1,\"materialType\":\"BK\",\"materialNo\":\"MAT-01\",\"consumption\":\"1.8\"}]");

        SampleOrderSaveRequest userBReq = new SampleOrderSaveRequest(
                userBForm,
                null,
                userBBom,
                null,
                null,
                Boolean.FALSE,
                1,
                new SampleOrderSaveRequest.BaseSnapshot(baseForm, null, baseBom, null, null)
        );

        SampleOrderService service = new SampleOrderService(
                mock(SeasonMapper.class),
                mock(SalesGroupMapper.class),
                mock(SampleTypeMapper.class),
                mock(CurrencyMapper.class),
                mock(PartnerRepository.class),
                mock(SampleOrderNoSeqMapper.class),
                orderMapper,
                changeLogMapper,
                objectMapper
        );

        assertThatThrownBy(() -> service.update(402L, userBReq, "bob", 2026))
                .isInstanceOf(SampleOrderConflictException.class)
                .satisfies(ex -> {
                    SampleOrderConflictException conflictEx = (SampleOrderConflictException) ex;
                    var conflictVO = conflictEx.getConflict();
                    assertThat(conflictVO.latest().version()).isEqualTo(2);
                    // 不冲突的字段在 mergedDraft 中已经自动合并好！
                    assertThat(conflictVO.mergedDraft().form().customer()).isEqualTo("CUST-A");
                    assertThat(conflictVO.mergedDraft().form().patternMaker()).isEqualTo("李师傅");
                    assertThat(conflictVO.conflicts()).hasSize(2);
                    assertThat(conflictVO.conflicts().get(0).path()).isEqualTo("form.deliveryDate");
                    assertThat(conflictVO.conflicts().get(0).serverValue()).isEqualTo("2026/12/25");
                    assertThat(conflictVO.conflicts().get(0).localValue()).isEqualTo("2026/12/28");
                    assertThat(conflictVO.conflicts().get(1).path()).isEqualTo("bomItems:b1:consumption");
                    assertThat(conflictVO.conflicts().get(1).serverValue()).isEqualTo("2.0");
                    assertThat(conflictVO.conflicts().get(1).localValue()).isEqualTo("1.8");
                });

        verify(orderMapper, never()).updateWithVersion(any(), anyInt());
    }
}
