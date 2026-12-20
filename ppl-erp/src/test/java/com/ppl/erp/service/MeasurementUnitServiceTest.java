package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.dto.MeasurementUnitFilter;
import com.ppl.erp.entity.MeasurementUnit;
import com.ppl.erp.entity.MeasurementUnitType;
import com.ppl.erp.mapper.MeasurementUnitMapper;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeasurementUnitServiceTest {

    private static final String EXPECTED_ORDER_BY =
            "ORDER BY CASE unit_type"
                    + " WHEN 'QTY' THEN 0"
                    + " WHEN 'LENGTH' THEN 1"
                    + " WHEN 'AREA' THEN 2"
                    + " WHEN 'VOLUME' THEN 3"
                    + " WHEN 'WEIGHT' THEN 4"
                    + " ELSE 5 END ASC,code ASC";

    @Test
    @SuppressWarnings("unchecked")
    void listOrdersByUnitTypeThenCode() throws Exception {
        MeasurementUnitMapper mapper = mock(MeasurementUnitMapper.class);
        when(mapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>(1, 20));

        new MeasurementUnitService(mapper).list(new MeasurementUnitFilter(null, false, null), 1, 20);

        ArgumentCaptor<Wrapper<MeasurementUnit>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sqlSegment).contains(EXPECTED_ORDER_BY);

        // Verify JSqlParser (used by MyBatis-Plus PaginationInnerInterceptor) parses the generated SQL cleanly.
        CCJSqlParserUtil.parse("SELECT * FROM base_measurement_unit WHERE disabled = 0 " + EXPECTED_ORDER_BY);
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportOrdersByUnitTypeThenCode() {
        MeasurementUnitMapper mapper = mock(MeasurementUnitMapper.class);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        new MeasurementUnitService(mapper).export(new MeasurementUnitFilter(null, null, null));

        ArgumentCaptor<Wrapper<MeasurementUnit>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(wrapperCaptor.capture());
        assertThat(wrapperCaptor.getValue().getSqlSegment()).contains(EXPECTED_ORDER_BY);
    }

    @Test
    @SuppressWarnings("unchecked")
    void optionsOrdersByUnitTypeThenCode() {
        MeasurementUnitMapper mapper = mock(MeasurementUnitMapper.class);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        new MeasurementUnitService(mapper).options(MeasurementUnitType.LENGTH);

        ArgumentCaptor<Wrapper<MeasurementUnit>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(wrapperCaptor.capture());
        assertThat(wrapperCaptor.getValue().getSqlSegment()).contains(EXPECTED_ORDER_BY);
    }
}
