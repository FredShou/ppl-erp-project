package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SalesGroupFilter;
import com.ppl.erp.dto.SalesGroupForm;
import com.ppl.erp.entity.SalesGroup;
import com.ppl.erp.mapper.SalesGroupMapper;
import com.ppl.erp.vo.SalesGroupPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class SalesGroupService {

    private final SalesGroupMapper mapper;

    public SalesGroupPage list(SalesGroupFilter filter, int page, int size) {
        Page<SalesGroup> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new SalesGroupPage(result.getRecords(), result.getTotal());
    }

    public void create(SalesGroupForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该销售分组代码已存在");
        }
    }

    public void update(long id, SalesGroupForm form) {
        SalesGroup row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该销售分组代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<SalesGroup>lambdaUpdate()
                .eq(SalesGroup::getId, id)
                .set(SalesGroup::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该销售分组已被引用，无法删除");
        }
    }

    public String export(SalesGroupFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,描述,禁止,最后修改日期\r\n");
        for (SalesGroup row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(Boolean.TRUE.equals(row.getDisabled()) ? "是" : "否").append(',')
                    .append(row.getUpdatedAt() == null ? "" : row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    private static SalesGroup toEntity(SalesGroupForm form) {
        SalesGroup row = new SalesGroup();
        row.setCode(form.code());
        row.setDescription(form.description());
        return row;
    }

    private static LambdaQueryWrapper<SalesGroup> query(SalesGroupFilter filter) {
        LambdaQueryWrapper<SalesGroup> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, SalesGroup::getDisabled, filter.disabled())
                .orderByAsc(SalesGroup::getCode, SalesGroup::getId);
    }
}
