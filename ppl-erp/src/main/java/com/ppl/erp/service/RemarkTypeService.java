package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.RemarkTypeFilter;
import com.ppl.erp.dto.RemarkTypeForm;
import com.ppl.erp.entity.RemarkCode;
import com.ppl.erp.entity.RemarkType;
import com.ppl.erp.mapper.RemarkCodeMapper;
import com.ppl.erp.mapper.RemarkTypeMapper;
import com.ppl.erp.vo.RemarkTypePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class RemarkTypeService {

    private final RemarkTypeMapper mapper;
    private final RemarkCodeMapper remarkCodeMapper;

    public RemarkTypePage list(RemarkTypeFilter filter, int page, int size) {
        Page<RemarkType> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new RemarkTypePage(result.getRecords(), result.getTotal());
    }

    public void create(RemarkTypeForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该类型下的备注类型代码已存在");
        }
    }

    public void update(long id, RemarkTypeForm form) {
        RemarkType row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该类型下的备注类型代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<RemarkType>lambdaUpdate()
                .eq(RemarkType::getId, id)
                .set(RemarkType::getDisabled, disabled)));
    }

    public void delete(long id) {
        Long codeCount = remarkCodeMapper.selectCount(Wrappers.<RemarkCode>lambdaQuery()
                .eq(RemarkCode::getRemarkTypeId, id));
        if (codeCount != null && codeCount > 0) {
            throw new BizException("该备注类型下已维护备注代码，请先删除相关备注代码");
        }
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该备注类型已被引用，无法删除");
        }
    }

    public String export(RemarkTypeFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF类型,代码,描述,禁止,最后修改日期\r\n");
        for (RemarkType row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCategory())).append(',')
                    .append(csvCell(row.getCode())).append(',')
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

    private static RemarkType toEntity(RemarkTypeForm form) {
        RemarkType row = new RemarkType();
        row.setCategory(form.category());
        row.setCode(form.code());
        row.setDescription(form.description());
        return row;
    }

    private static LambdaQueryWrapper<RemarkType> query(RemarkTypeFilter filter) {
        LambdaQueryWrapper<RemarkType> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("category LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        String category = filter.category() == null ? "" : filter.category().strip();
        return query.eq(!category.isEmpty(), RemarkType::getCategory, category)
                .eq(filter.disabled() != null, RemarkType::getDisabled, filter.disabled())
                .orderByAsc(RemarkType::getCategory, RemarkType::getCode);
    }
}
