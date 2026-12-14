package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ExpenseTypeFilter;
import com.ppl.erp.dto.ExpenseTypeForm;
import com.ppl.erp.entity.ExpenseType;
import com.ppl.erp.mapper.ExpenseTypeMapper;
import com.ppl.erp.vo.ExpenseTypePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class ExpenseTypeService {

    private final ExpenseTypeMapper mapper;

    public ExpenseTypePage list(ExpenseTypeFilter filter, int page, int size) {
        Page<ExpenseType> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ExpenseTypePage(result.getRecords(), result.getTotal());
    }

    public void create(ExpenseTypeForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("费用类型编号已存在");
        }
    }

    public void update(long id, ExpenseTypeForm form) {
        ExpenseType row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("费用类型编号已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ExpenseType>lambdaUpdate()
                .eq(ExpenseType::getId, id)
                .set(ExpenseType::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(ExpenseTypeFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF类型,描述,账目,禁止,最后修改日期\r\n");
        for (ExpenseType row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(csvCell(row.getAccount())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<ExpenseType> query(ExpenseTypeFilter filter) {
        LambdaQueryWrapper<ExpenseType> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("account LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, ExpenseType::getDisabled, filter.disabled())
                .orderByAsc(ExpenseType::getCode);
    }

    private static ExpenseType toEntity(ExpenseTypeForm form) {
        ExpenseType row = new ExpenseType();
        row.setCode(form.code());
        row.setDescription(form.description());
        row.setAccount(form.account());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
