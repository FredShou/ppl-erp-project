package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.CurrencyFilter;
import com.ppl.erp.dto.CurrencyForm;
import com.ppl.erp.entity.Currency;
import com.ppl.erp.mapper.CurrencyMapper;
import com.ppl.erp.vo.CurrencyPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class CurrencyService {

    private final CurrencyMapper mapper;

    public CurrencyPage list(CurrencyFilter filter, int page, int size) {
        Page<Currency> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new CurrencyPage(result.getRecords(), result.getTotal());
    }

    public void create(CurrencyForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    public void update(long id, CurrencyForm form) {
        Currency row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<Currency>lambdaUpdate()
                .eq(Currency::getId, id)
                .set(Currency::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(CurrencyFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,有辅币,汇率,兑换日期,状态,最后修改日期\r\n");
        for (Currency row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
                    .append(row.getHasCent() ? "是" : "否").append(',')
                    .append(row.getExchangeRate().toPlainString()).append(',')
                    .append(row.getExchangeDate()).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<Currency> query(CurrencyFilter filter) {
        LambdaQueryWrapper<Currency> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("name LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, Currency::getDisabled, filter.disabled())
                .orderByAsc(Currency::getCode);
    }

    private static Currency toEntity(CurrencyForm form) {
        int year = form.exchangeDate().getYear();
        if (year < 1000 || year > 9999) {
            throw new BizException("兑换日期须介于 1000-01-01 和 9999-12-31 之间");
        }
        Currency row = new Currency();
        row.setCode(form.code());
        row.setName(form.name());
        row.setHasCent(form.hasCent());
        row.setExchangeRate(form.exchangeRate());
        row.setExchangeDate(form.exchangeDate());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
