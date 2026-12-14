package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PriceTermFilter;
import com.ppl.erp.dto.PriceTermForm;
import com.ppl.erp.entity.PriceTerm;
import com.ppl.erp.mapper.PriceTermMapper;
import com.ppl.erp.vo.PriceTermPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class PriceTermService {

    private final PriceTermMapper mapper;

    public PriceTermPage list(PriceTermFilter filter, int page, int size) {
        Page<PriceTerm> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new PriceTermPage(result.getRecords(), result.getTotal());
    }

    public void create(PriceTermForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("价格条款描述已存在");
        }
    }

    public void update(long id, PriceTermForm form) {
        PriceTerm row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("价格条款描述已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<PriceTerm>lambdaUpdate()
                .eq(PriceTerm::getId, id)
                .set(PriceTerm::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(PriceTermFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF描述,禁止,最后修改日期\r\n");
        for (PriceTerm row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getDescription())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<PriceTerm> query(PriceTermFilter filter) {
        LambdaQueryWrapper<PriceTerm> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            query.apply("description LIKE {0} ESCAPE '!'", contains(keyword));
        }
        return query.eq(filter.disabled() != null, PriceTerm::getDisabled, filter.disabled())
                .orderByAsc(PriceTerm::getDescription);
    }

    private static PriceTerm toEntity(PriceTermForm form) {
        PriceTerm row = new PriceTerm();
        row.setDescription(form.description());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
