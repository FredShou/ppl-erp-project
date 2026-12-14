package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ProcessingCategoryFilter;
import com.ppl.erp.dto.ProcessingCategoryForm;
import com.ppl.erp.entity.ProcessingCategory;
import com.ppl.erp.mapper.ProcessingCategoryMapper;
import com.ppl.erp.vo.ProcessingCategoryPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class ProcessingCategoryService {

    private final ProcessingCategoryMapper mapper;

    public ProcessingCategoryPage list(ProcessingCategoryFilter filter, int page, int size) {
        Page<ProcessingCategory> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ProcessingCategoryPage(result.getRecords(), result.getTotal());
    }

    public void create(ProcessingCategoryForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("加工类别代码已存在");
        }
    }

    public void update(long id, ProcessingCategoryForm form) {
        ProcessingCategory row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("加工类别代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ProcessingCategory>lambdaUpdate()
                .eq(ProcessingCategory::getId, id)
                .set(ProcessingCategory::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(ProcessingCategoryFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,描述,禁止,系统定义,特殊工艺,最后修改日期\r\n");
        for (ProcessingCategory row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getSystemDefined() ? "是" : "否").append(',')
                    .append(row.getSpecialProcess() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    private static ProcessingCategory toEntity(ProcessingCategoryForm form) {
        ProcessingCategory row = new ProcessingCategory();
        row.setCode(form.code());
        row.setDescription(form.description());
        row.setSystemDefined(form.systemDefined());
        row.setSpecialProcess(form.specialProcess());
        return row;
    }

    private static LambdaQueryWrapper<ProcessingCategory> query(ProcessingCategoryFilter filter) {
        LambdaQueryWrapper<ProcessingCategory> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, ProcessingCategory::getDisabled, filter.disabled())
                .orderByAsc(ProcessingCategory::getCode);
    }
}
