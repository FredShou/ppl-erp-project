package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MeasurementUnitFilter;
import com.ppl.erp.dto.MeasurementUnitForm;
import com.ppl.erp.entity.MeasurementUnit;
import com.ppl.erp.entity.MeasurementUnitType;
import com.ppl.erp.mapper.MeasurementUnitMapper;
import com.ppl.erp.vo.MeasurementUnitOption;
import com.ppl.erp.vo.MeasurementUnitPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class MeasurementUnitService {

    private static final String UNIT_TYPE_ORDER_SQL = buildUnitTypeOrderSql();

    private final MeasurementUnitMapper mapper;

    @Transactional(readOnly = true)
    public MeasurementUnitPage list(MeasurementUnitFilter filter, int page, int size) {
        Page<MeasurementUnit> result = mapper.selectPage(new Page<>(page, size), query(filter));
        fillMinorUnitCodes(result.getRecords());
        return new MeasurementUnitPage(result.getRecords(), result.getTotal());
    }

    public List<MeasurementUnitOption> options(MeasurementUnitType unitType) {
        return mapper.selectList(Wrappers.<MeasurementUnit>query()
                        .eq(unitType != null, "unit_type", unitType)
                        .orderByAsc(UNIT_TYPE_ORDER_SQL)
                        .orderByAsc("code"))
                .stream()
                .map(row -> new MeasurementUnitOption(row.getId(), row.getCode(), row.getName(), row.getDisabled()))
                .toList();
    }

    @Transactional
    public void create(MeasurementUnitForm form) {
        Map<Long, MeasurementUnit> units = lockUnits();
        validate(null, form, units);
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    @Transactional
    public void update(long id, MeasurementUnitForm form) {
        Map<Long, MeasurementUnit> units = lockUnits();
        MeasurementUnit existing = units.get(id);
        requireExisting(existing != null);
        if (existing.getUnitType() != form.unitType() && isReferenced(id, units)) {
            throw new BizException("该单位已被引用，无法修改单位类型");
        }
        validate(id, form, units);
        MeasurementUnit row = toEntity(form);
        row.setId(id);
        try {
            mapper.updateById(row);
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<MeasurementUnit>lambdaUpdate()
                .eq(MeasurementUnit::getId, id)
                .set(MeasurementUnit::getDisabled, disabled)) > 0);
    }

    @Transactional
    public void delete(long id) {
        Map<Long, MeasurementUnit> units = lockUnits();
        requireExisting(units.containsKey(id));
        if (isReferenced(id, units)) {
            throw new BizException("该单位已被引用，无法删除");
        }
        mapper.deleteById(id);
    }

    @Transactional(readOnly = true)
    public String export(MeasurementUnitFilter filter) {
        List<MeasurementUnit> rows = mapper.selectList(query(filter));
        fillMinorUnitCodes(rows);
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,单位类型,基本单位,比率,小数单位,显示格式,状态,最后修改日期\r\n");
        for (MeasurementUnit row : rows) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
                    .append(row.getUnitType().label()).append(',')
                    .append(row.getBaseUnit() ? "是" : "否").append(',')
                    .append(row.getRatio().stripTrailingZeros().toPlainString()).append(',')
                    .append(csvCell(row.getMinorUnitCode())).append(',')
                    .append(row.getDisplayFormat() ? "是" : "否").append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static QueryWrapper<MeasurementUnit> query(MeasurementUnitFilter filter) {
        QueryWrapper<MeasurementUnit> query = Wrappers.query();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("name LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, "disabled", filter.disabled())
                .eq(filter.unitType() != null, "unit_type", filter.unitType())
                .orderByAsc(UNIT_TYPE_ORDER_SQL)
                .orderByAsc("code");
    }

    private static String buildUnitTypeOrderSql() {
        StringBuilder sql = new StringBuilder("CASE unit_type");
        MeasurementUnitType[] types = MeasurementUnitType.values();
        for (int i = 0; i < types.length; i++) {
            sql.append(" WHEN '").append(types[i].name()).append("' THEN ").append(i);
        }
        return sql.append(" ELSE ").append(types.length).append(" END").toString();
    }

    private void fillMinorUnitCodes(List<MeasurementUnit> rows) {
        List<Long> minorIds = rows.stream().map(MeasurementUnit::getMinorUnitId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, String> codes = minorIds.isEmpty() ? Map.of()
                : mapper.selectByIds(minorIds).stream()
                        .collect(Collectors.toMap(MeasurementUnit::getId, MeasurementUnit::getCode));
        for (MeasurementUnit row : rows) {
            row.setMinorUnitCode(row.getBaseUnit() ? row.getCode() : codes.get(row.getMinorUnitId()));
        }
    }

    private Map<Long, MeasurementUnit> lockUnits() {
        // Keep reference validation and writes together so concurrent edits cannot introduce a cycle.
        return mapper.selectList(Wrappers.<MeasurementUnit>lambdaQuery()
                        .orderByAsc(MeasurementUnit::getId).last("FOR UPDATE"))
                .stream().collect(Collectors.toMap(MeasurementUnit::getId, Function.identity()));
    }

    private static void validate(Long id, MeasurementUnitForm form, Map<Long, MeasurementUnit> units) {
        if (form.baseUnit()) {
            if (form.ratio().compareTo(BigDecimal.ONE) != 0 || form.minorUnitId() != null) {
                throw new BizException("基本单位的比率须为 1，小数单位为自身");
            }
            return;
        }
        MeasurementUnit minorUnit = units.get(form.minorUnitId());
        if (minorUnit == null || minorUnit.getUnitType() != form.unitType()) {
            throw new BizException("请选择同类型的小数单位");
        }
        while (minorUnit != null) {
            if (minorUnit.getId().equals(id)) {
                throw new BizException("小数单位不能形成循环引用");
            }
            minorUnit = units.get(minorUnit.getMinorUnitId());
        }
    }

    private static boolean isReferenced(long id, Map<Long, MeasurementUnit> units) {
        return units.values().stream().anyMatch(row -> Objects.equals(row.getMinorUnitId(), id));
    }

    private static MeasurementUnit toEntity(MeasurementUnitForm form) {
        MeasurementUnit row = new MeasurementUnit();
        row.setCode(form.code());
        row.setName(form.name());
        row.setUnitType(form.unitType());
        row.setBaseUnit(form.baseUnit());
        row.setRatio(form.ratio());
        row.setMinorUnitId(form.minorUnitId());
        row.setDisplayFormat(form.displayFormat());
        return row;
    }

    private static void requireExisting(boolean exists) {
        if (!exists) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
