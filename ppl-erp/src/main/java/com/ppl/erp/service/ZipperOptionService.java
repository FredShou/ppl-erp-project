package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ZipperOptionFilter;
import com.ppl.erp.dto.ZipperOptionForm;
import com.ppl.erp.entity.ZipperOption;
import com.ppl.erp.entity.ZipperOptionType;
import com.ppl.erp.mapper.ZipperOptionMapper;
import com.ppl.erp.vo.ZipperOptionPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class ZipperOptionService {

    private final ZipperOptionMapper mapper;

    public ZipperOptionPage list(ZipperOptionFilter filter, int page, int size) {
        Page<ZipperOption> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ZipperOptionPage(result.getRecords(), result.getTotal());
    }

    public List<String> listEnabledValues(ZipperOptionType type) {
        return mapper.selectList(Wrappers.<ZipperOption>lambdaQuery()
                        .eq(ZipperOption::getOptionType, type)
                        .eq(ZipperOption::getDisabled, false)
                        .orderByAsc(ZipperOption::getSortOrder, ZipperOption::getId))
                .stream()
                .map(ZipperOption::getValue)
                .filter(v -> v != null && !v.isBlank())
                .toList();
    }

    public void create(ZipperOptionForm form) {
        ZipperOption row = toEntity(form);
        row.setDisabled(false);
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException ex) {
            throw new BizException("该" + form.optionType().label() + "已存在");
        }
    }

    public void update(long id, ZipperOptionForm form) {
        ZipperOption row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该" + form.optionType().label() + "已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ZipperOption>lambdaUpdate()
                .eq(ZipperOption::getId, id)
                .set(ZipperOption::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该记录已被引用，无法删除");
        }
    }

    @Transactional
    public void reorder(ZipperOptionType optionType, List<Long> orderedIds) {
        if (optionType == null || orderedIds == null || orderedIds.isEmpty()) {
            return;
        }
        List<ZipperOption> allRows = mapper.selectList(Wrappers.<ZipperOption>lambdaQuery()
                .eq(ZipperOption::getOptionType, optionType)
                .orderByAsc(ZipperOption::getSortOrder, ZipperOption::getId));
        if (allRows.isEmpty()) {
            return;
        }
        Map<Long, ZipperOption> byId = allRows.stream()
                .collect(Collectors.toMap(ZipperOption::getId, Function.identity()));
        List<Long> validOrdered = new ArrayList<>(new LinkedHashSet<>(orderedIds)).stream()
                .filter(byId::containsKey)
                .toList();
        if (validOrdered.size() < 2) {
            return;
        }
        Set<Long> movedSet = new LinkedHashSet<>(validOrdered);
        List<ZipperOption> finalOrder = new ArrayList<>(allRows.size());
        int cursor = 0;
        for (ZipperOption row : allRows) {
            if (movedSet.contains(row.getId())) {
                finalOrder.add(byId.get(validOrdered.get(cursor++)));
            } else {
                finalOrder.add(row);
            }
        }
        for (int i = 0; i < finalOrder.size(); i++) {
            ZipperOption row = finalOrder.get(i);
            int nextSort = i + 1;
            if (!Integer.valueOf(nextSort).equals(row.getSortOrder())) {
                ZipperOption patch = new ZipperOption();
                patch.setId(row.getId());
                patch.setSortOrder(nextSort);
                mapper.updateById(patch);
            }
        }
    }

    public String export(ZipperOptionFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF类型,名称,排序号,备注,状态,最后修改日期\r\n");
        for (ZipperOption row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getOptionType() == null ? "" : row.getOptionType().label())).append(',')
                    .append(csvCell(row.getValue())).append(',')
                    .append(row.getSortOrder() == null ? 0 : row.getSortOrder()).append(',')
                    .append(csvCell(row.getRemark())).append(',')
                    .append(Boolean.TRUE.equals(row.getDisabled()) ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt() == null ? "" : row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    private static ZipperOption toEntity(ZipperOptionForm form) {
        ZipperOption row = new ZipperOption();
        row.setOptionType(form.optionType());
        row.setValue(form.value().strip());
        row.setSortOrder(form.sortOrder() == null ? 0 : form.sortOrder());
        row.setRemark(form.remark() == null ? "" : form.remark().strip());
        return row;
    }

    private static LambdaQueryWrapper<ZipperOption> query(ZipperOptionFilter filter) {
        LambdaQueryWrapper<ZipperOption> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("value LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("remark LIKE {0} ESCAPE '!'", pattern));
        }
        return query
                .eq(filter.optionType() != null, ZipperOption::getOptionType, filter.optionType())
                .eq(filter.disabled() != null, ZipperOption::getDisabled, filter.disabled())
                .orderByAsc(ZipperOption::getOptionType, ZipperOption::getSortOrder, ZipperOption::getId);
    }
}
