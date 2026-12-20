package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.MaterialUsageFilter;
import com.ppl.erp.dto.MaterialUsageForm;
import com.ppl.erp.entity.MaterialUsage;
import com.ppl.erp.mapper.MaterialUsageMapper;
import com.ppl.erp.vo.MaterialUsagePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class MaterialUsageService {

    private final MaterialUsageMapper mapper;

    public MaterialUsagePage list(MaterialUsageFilter filter, int page, int size) {
        Page<MaterialUsage> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new MaterialUsagePage(result.getRecords(), result.getTotal());
    }

    public void create(MaterialUsageForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该物料用途已存在");
        }
    }

    public void update(long id, MaterialUsageForm form) {
        MaterialUsage row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该物料用途已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<MaterialUsage>lambdaUpdate()
                .eq(MaterialUsage::getId, id)
                .set(MaterialUsage::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该物料用途已被引用，无法删除");
        }
    }

    public String export(MaterialUsageFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF用途,禁止,最后修改日期\r\n");
        for (MaterialUsage row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getName())).append(',')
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

    private static MaterialUsage toEntity(MaterialUsageForm form) {
        MaterialUsage row = new MaterialUsage();
        row.setName(form.name());
        return row;
    }

    private static LambdaQueryWrapper<MaterialUsage> query(MaterialUsageFilter filter) {
        LambdaQueryWrapper<MaterialUsage> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            query.apply("name LIKE {0} ESCAPE '!'", contains(keyword));
        }
        return query.eq(filter.disabled() != null, MaterialUsage::getDisabled, filter.disabled())
                .orderByAsc(MaterialUsage::getId);
    }
}
