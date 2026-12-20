package com.ppl.erp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialFilter;
import com.ppl.erp.dto.MaterialForm;
import com.ppl.erp.entity.Material;
import com.ppl.erp.entity.MaterialPlanningLevel;
import com.ppl.erp.entity.MaterialType;
import com.ppl.erp.entity.MeasurementUnit;
import com.ppl.erp.entity.MeasurementUnitType;
import com.ppl.erp.mapper.CurrencyMapper;
import com.ppl.erp.mapper.MaterialMapper;
import com.ppl.erp.mapper.MaterialTypeMapper;
import com.ppl.erp.mapper.MeasurementUnitMapper;
import com.ppl.erp.mapper.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MaterialServiceTest {

    private MaterialMapper materialMapper;
    private MaterialTypeMapper materialTypeMapper;
    private MeasurementUnitMapper measurementUnitMapper;
    private PartnerRepository partnerRepository;
    private CurrencyMapper currencyMapper;
    private MaterialService service;

    @BeforeEach
    void setUp() {
        materialMapper = mock(MaterialMapper.class);
        materialTypeMapper = mock(MaterialTypeMapper.class);
        measurementUnitMapper = mock(MeasurementUnitMapper.class);
        partnerRepository = mock(PartnerRepository.class);
        currencyMapper = mock(CurrencyMapper.class);
        service = new MaterialService(
                materialMapper,
                materialTypeMapper,
                measurementUnitMapper,
                partnerRepository,
                currencyMapper,
                new ObjectMapper()
        );
    }

    @Test
    void optionsReturnsMeasurementUnitsAndMaterialTypeAttributes() {
        MaterialType type = new MaterialType();
        type.setId(102L);
        type.setLevel(3);
        type.setCode("FI");
        type.setCodePrefix("FI");
        type.setMajorCategory("02");
        type.setName("填充/Filler");
        type.setName2("填充");
        type.setAttr1("成分");
        type.setAttr2("克重");
        type.setDisabled(false);

        MeasurementUnit pcs = unit(1L, "PCS", "个", MeasurementUnitType.QTY);
        MeasurementUnit kg = unit(2L, "KGS", "千克", MeasurementUnitType.WEIGHT);

        when(materialTypeMapper.selectList(any())).thenReturn(List.of(type));
        when(measurementUnitMapper.selectList(any())).thenReturn(List.of(pcs, kg));
        when(partnerRepository.search(any(), any(), anyLong())).thenReturn(List.of());
        when(currencyMapper.selectList(any())).thenReturn(List.of());

        var options = service.options();

        assertThat(options.measurementUnits()).hasSize(2);
        assertThat(options.measurementUnits().get(0).code()).isEqualTo("PCS");
        assertThat(options.measurementUnits().get(1).code()).isEqualTo("KGS");
        assertThat(options.materialTypes()).hasSize(1);
        assertThat(options.materialTypes().get(0).codePrefix()).isEqualTo("FI");
        assertThat(options.materialTypes().get(0).majorCategory()).isEqualTo("02");
        assertThat(options.materialTypes().get(0).leaf()).isTrue();
        assertThat(options.materialTypes().get(0).attributeDefs())
                .extracting("key", "label")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("attr1", "成分"),
                        org.assertj.core.groups.Tuple.tuple("attr2", "克重")
                );
        assertThat(options.zipperBrands()).containsExactly(
                "YKK", "RIRI", "Lampo", "IDEAL Fastener", "YBS", "Talon",
                "SBS（浔兴）", "SAB（伟星）", "YCC（东龙）", "HSD（华圣达）",
                "CMZ（驰马）", "3F（福兴）", "KEE（开易）", "和合（HEHE）"
        );
        assertThat(options.zipperMaterials()).containsExactly("尼龙", "尼龙隐形", "尼龙防水", "树脂", "金属");
    }

    @Test
    void createRejectsNonexistentMeasurementUnit() {
        MaterialType type = new MaterialType();
        type.setId(102L);
        type.setCode("FI");
        type.setName("填充/Filler");
        when(materialTypeMapper.selectById(102L)).thenReturn(type);
        when(measurementUnitMapper.selectByIds(any())).thenReturn(List.of(unit(1L, "PCS", "个", MeasurementUnitType.QTY)));

        MaterialForm form = new MaterialForm(
                102L, "", "白鸭绒",
                "", "", "", "", "90%白鸭绒", "", "",
                1L, 999L, 1L,
                MaterialPlanningLevel.WORK_ORDER,
                7, true, new BigDecimal("5"), new BigDecimal("5"),
                "详述", "", Map.of()
        );

        assertThatThrownBy(() -> service.create(form, "admin"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("采购单位");
    }

    @Test
    void createGeneratesBackendCodeAndPersistsAccessorySpecification() {
        MaterialType type = new MaterialType();
        type.setId(102L);
        type.setCode("FI");
        type.setCodePrefix("FI");
        type.setMajorCategory("02");
        type.setName("填充/Filler");
        MeasurementUnit g = unit(1L, "G", "克", MeasurementUnitType.WEIGHT);
        MeasurementUnit kg = unit(2L, "KGS", "千克", MeasurementUnitType.WEIGHT);

        Material existing = new Material();
        existing.setCode("FI-0002");

        when(materialTypeMapper.selectById(102L)).thenReturn(type);
        when(materialMapper.selectList(any())).thenReturn(List.of(existing));
        when(measurementUnitMapper.selectByIds(any())).thenReturn(List.of(g, kg));
        when(materialMapper.insert(any(Material.class))).thenAnswer(inv -> {
            Material m = inv.getArgument(0);
            m.setId(50L);
            m.setUpdatedAt(LocalDateTime.of(2026, 12, 14, 5, 42, 50));
            when(materialMapper.selectById(50L)).thenReturn(m);
            return 1;
        });

        MaterialForm form = new MaterialForm(
                102L, "IGNORED-999", "90白鸭绒",
                "150cm", "145cm", "100%棉", "200g", "90%白鸭绒 蓬松度600+", "YKK", "金属",
                1L, 2L, 2L,
                MaterialPlanningLevel.ORDER_GROUP,
                10, true, new BigDecimal("2.5"), new BigDecimal("3"),
                "充绒标准", "",
                Map.of("attr1", "90%白鸭绒")
        );

        var detail = service.create(form, "张三");

        assertThat(detail.id()).isEqualTo(50L);
        assertThat(detail.code()).isEqualTo("FI-0003");
        assertThat(detail.majorCategory()).isEqualTo("02");
        assertThat(detail.specification()).isEqualTo("90%白鸭绒 蓬松度600+");
        assertThat(detail.zipperBrand()).isEmpty();
        assertThat(detail.zipperMaterial()).isEmpty();
        assertThat(detail.description()).isEmpty();
        assertThat(detail.edgeToEdgeWidth()).isEmpty();
        assertThat(detail.cuttableWidth()).isEmpty();
        assertThat(detail.composition()).isEmpty();
        assertThat(detail.gramWeight()).isEmpty();
        assertThat(detail.bomUnitCode()).isEqualTo("G");
        assertThat(detail.purchaseUnitCode()).isEqualTo("KGS");
        assertThat(detail.inventoryUnitCode()).isEqualTo("KGS");
        assertThat(detail.planningLevel()).isEqualTo(MaterialPlanningLevel.ORDER_GROUP);
        assertThat(detail.attributes()).containsEntry("attr1", "90%白鸭绒");
        assertThat(detail.updatedBy()).isEqualTo("张三");
    }

    @Test
    void createPersistsZipperBrandAndMaterialForZipperAccessory() {
        MaterialType type = new MaterialType();
        type.setId(205L);
        type.setCode("ZP");
        type.setCodePrefix("ZP");
        type.setMajorCategory("02");
        type.setName("拉链");

        when(materialTypeMapper.selectById(205L)).thenReturn(type);
        when(materialMapper.selectList(any())).thenReturn(List.of());
        when(materialMapper.insert(any(Material.class))).thenAnswer(inv -> {
            Material m = inv.getArgument(0);
            m.setId(55L);
            m.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0));
            when(materialMapper.selectById(55L)).thenReturn(m);
            return 1;
        });

        MaterialForm form = new MaterialForm(
                205L, "", "",
                "", "", "", "", "5# 闭尾拉链", "YKK", "尼龙",
                null, null, null,
                MaterialPlanningLevel.WORK_ORDER,
                null, false, null, null,
                "门襟用", "", Map.of()
        );

        var detail = service.create(form, "王五");

        assertThat(detail.id()).isEqualTo(55L);
        assertThat(detail.code()).isEqualTo("ZP-0001");
        assertThat(detail.majorCategory()).isEqualTo("02");
        assertThat(detail.specification()).isEqualTo("5# 闭尾拉链");
        assertThat(detail.zipperBrand()).isEqualTo("YKK");
        assertThat(detail.zipperMaterial()).isEqualTo("尼龙");
    }

    @Test
    void createGeneratesBackendCodeAndPersistsFabricAttributes() {
        MaterialType type = new MaterialType();
        type.setId(10L);
        type.setCode("WO");
        type.setCodePrefix("WO");
        type.setMajorCategory("01");
        type.setName("梭织");

        when(materialTypeMapper.selectById(10L)).thenReturn(type);
        when(materialMapper.selectList(any())).thenReturn(List.of());
        when(materialMapper.insert(any(Material.class))).thenAnswer(inv -> {
            Material m = inv.getArgument(0);
            m.setId(60L);
            m.setUpdatedAt(LocalDateTime.of(2026, 12, 15, 17, 10, 0));
            when(materialMapper.selectById(60L)).thenReturn(m);
            return 1;
        });

        MaterialForm form = new MaterialForm(
                10L, "", "斜纹 SUP-888",
                "152cm", "148cm", "100%棉", "260g/m²", "不应保存的规格", "YKK", "金属",
                null, null, null,
                MaterialPlanningLevel.WORK_ORDER,
                null, false, null, null,
                "", "", Map.of()
        );

        var detail = service.create(form, "李四");

        assertThat(detail.id()).isEqualTo(60L);
        assertThat(detail.code()).isEqualTo("WO-0001");
        assertThat(detail.majorCategory()).isEqualTo("01");
        assertThat(detail.description()).isEqualTo("斜纹 SUP-888");
        assertThat(detail.edgeToEdgeWidth()).isEqualTo("152cm");
        assertThat(detail.cuttableWidth()).isEqualTo("148cm");
        assertThat(detail.composition()).isEqualTo("100%棉");
        assertThat(detail.gramWeight()).isEqualTo("260g/m²");
        assertThat(detail.specification()).isEmpty();
        assertThat(detail.zipperBrand()).isEmpty();
        assertThat(detail.zipperMaterial()).isEmpty();
    }

    @Test
    void nextCodeGeneratesIncrementalCodeFromPrefix() {
        MaterialType type = new MaterialType();
        type.setId(10L);
        type.setCode("WO");
        type.setCodePrefix("WO");
        type.setName("梭织");

        Material m1 = new Material();
        m1.setCode("WO-0001");
        Material m2 = new Material();
        m2.setCode("WO-0007");
        Material mOther = new Material();
        mOther.setCode("WO-CUSTOM");

        when(materialTypeMapper.selectById(10L)).thenReturn(type);
        when(materialMapper.selectList(any())).thenReturn(List.of(m1, m2, mOther));

        assertThat(service.nextCode(10L)).isEqualTo("WO-0008");
    }

    @Test
    void detailByCodeFindsMaterialAndThrowsWhenMissing() {
        MaterialType type = new MaterialType();
        type.setId(10L);
        type.setCode("WO");
        type.setMajorCategory("01");
        type.setName("梭织");

        Material row = new Material();
        row.setId(77L);
        row.setMaterialTypeId(10L);
        row.setCode("WO-0005");
        row.setDescription("TC鱼骨纹袋布");
        row.setCuttableWidth("145CM");
        row.setBomUnitId(1L);
        row.setPurchaseUnitId(1L);
        row.setPlanningLevel(MaterialPlanningLevel.WORK_ORDER);
        row.setDisabled(false);

        when(materialMapper.selectOne(any())).thenReturn(row);
        when(materialTypeMapper.selectById(10L)).thenReturn(type);
        when(measurementUnitMapper.selectByIds(any())).thenReturn(List.of(unit(1L, "M", "米", MeasurementUnitType.LENGTH)));

        var detail = service.detailByCode(" wo-0005 ");
        assertThat(detail.id()).isEqualTo(77L);
        assertThat(detail.code()).isEqualTo("WO-0005");
        assertThat(detail.materialTypeCode()).isEqualTo("WO");
        assertThat(detail.cuttableWidth()).isEqualTo("145CM");
        assertThat(detail.bomUnitCode()).isEqualTo("M");

        when(materialMapper.selectOne(any())).thenReturn(null);
        assertThatThrownBy(() -> service.detailByCode("NOT-EXIST"))
                .hasMessageContaining("未找到编号为「NOT-EXIST」的物料");
    }

    @Test
    void listUsesElasticsearchHitOrderWhenAvailable() {
        MaterialSearchService searchService = mock(MaterialSearchService.class);
        MaterialService esEnabledService = new MaterialService(
                materialMapper,
                materialTypeMapper,
                measurementUnitMapper,
                partnerRepository,
                currencyMapper,
                new ObjectMapper(),
                searchService
        );

        MaterialFilter filter = new MaterialFilter("鱼骨纹", "01", null, null, false);
        when(searchService.isEnabled()).thenReturn(true);
        when(searchService.search(filter, 1, 20))
                .thenReturn(Optional.of(new MaterialSearchService.SearchHitPage(List.of(20L, 10L), 2L)));

        Material m10 = new Material();
        m10.setId(10L);
        m10.setMaterialTypeId(1L);
        m10.setCode("WO-0010");
        m10.setDescription("普通斜纹");
        m10.setDisabled(false);

        Material m20 = new Material();
        m20.setId(20L);
        m20.setMaterialTypeId(1L);
        m20.setCode("WO-0020");
        m20.setDescription("TC鱼骨纹袋布");
        m20.setDisabled(false);

        MaterialType type = new MaterialType();
        type.setId(1L);
        type.setCode("WO");
        type.setName("梭织");
        type.setMajorCategory("01");

        when(materialMapper.selectByIds(List.of(20L, 10L))).thenReturn(List.of(m10, m20));
        when(materialTypeMapper.selectByIds(any())).thenReturn(List.of(type));

        var page = esEnabledService.list(filter, 1, 20);
        assertThat(page.total()).isEqualTo(2L);
        assertThat(page.records()).extracting("id").containsExactly(20L, 10L);
    }

    private static MeasurementUnit unit(Long id, String code, String name, MeasurementUnitType type) {
        MeasurementUnit unit = new MeasurementUnit();
        unit.setId(id);
        unit.setCode(code);
        unit.setName(name);
        unit.setUnitType(type);
        unit.setDisabled(false);
        return unit;
    }
}
