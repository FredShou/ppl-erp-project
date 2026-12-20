package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SampleTypeFilter;
import com.ppl.erp.dto.SampleTypeForm;
import com.ppl.erp.entity.SampleType;
import com.ppl.erp.mapper.SampleTypeMapper;
import com.ppl.erp.vo.SampleTypePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class SampleTypeService {

    private final SampleTypeMapper mapper;

    public SampleTypePage list(SampleTypeFilter filter, int page, int size) {
        Page<SampleType> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new SampleTypePage(result.getRecords(), result.getTotal());
    }

    public void create(SampleTypeForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该样板类型代码已存在");
        }
    }

    public void update(long id, SampleTypeForm form) {
        SampleType row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该样板类型代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<SampleType>lambdaUpdate()
                .eq(SampleType::getId, id)
                .set(SampleType::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该样板类型已被引用，无法删除");
        }
    }

    public String export(SampleTypeFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,描述,禁止,最后修改日期\r\n");
        for (SampleType row : mapper.selectList(query(filter))) {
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

    private static SampleType toEntity(SampleTypeForm form) {
        SampleType row = new SampleType();
        row.setCode(form.code());
        row.setDescription(form.description());
        return row;
    }

    private static LambdaQueryWrapper<SampleType> query(SampleTypeFilter filter) {
        LambdaQueryWrapper<SampleType> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, SampleType::getDisabled, filter.disabled())
                .orderByAsc(SampleType::getCode, SampleType::getId);
    }
}
