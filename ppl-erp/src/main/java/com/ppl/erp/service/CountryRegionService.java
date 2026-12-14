package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.CountryRegionFilter;
import com.ppl.erp.dto.CountryRegionForm;
import com.ppl.erp.entity.CountryRegion;
import com.ppl.erp.mapper.CountryRegionMapper;
import com.ppl.erp.vo.CountryRegionPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class CountryRegionService {

    private final CountryRegionMapper mapper;

    public CountryRegionPage list(CountryRegionFilter filter, int page, int size) {
        Page<CountryRegion> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new CountryRegionPage(result.getRecords(), result.getTotal());
    }

    public void create(CountryRegionForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    public void update(long id, CountryRegionForm form) {
        CountryRegion row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<CountryRegion>lambdaUpdate()
                .eq(CountryRegion::getId, id)
                .set(CountryRegion::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(CountryRegionFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,地区,国家代码,状态,最后修改日期\r\n");
        for (CountryRegion row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
                    .append(csvCell(row.getRegion())).append(',')
                    .append(csvCell(row.getCountryCode())).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<CountryRegion> query(CountryRegionFilter filter) {
        LambdaQueryWrapper<CountryRegion> query = Wrappers.lambdaQuery();
        String keyword = clean(filter.keyword());
        String region = clean(filter.region());
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("name LIKE {0} ESCAPE '!'", pattern));
        }
        if (!region.isEmpty()) {
            query.apply("region LIKE {0} ESCAPE '!'", contains(region));
        }
        return query.eq(filter.disabled() != null, CountryRegion::getDisabled, filter.disabled())
                .orderByAsc(CountryRegion::getCode);
    }

    private static CountryRegion toEntity(CountryRegionForm form) {
        CountryRegion row = new CountryRegion();
        row.setCode(clean(form.code()));
        row.setName(clean(form.name()));
        row.setRegion(clean(form.region()));
        row.setCountryCode(clean(form.countryCode()));
        return row;
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
