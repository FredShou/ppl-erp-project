package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ActionCodeFilter;
import com.ppl.erp.dto.ActionCodeForm;
import com.ppl.erp.entity.ActionCode;
import com.ppl.erp.mapper.ActionCodeMapper;
import com.ppl.erp.vo.ActionCodePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class ActionCodeService {

    private final ActionCodeMapper mapper;

    public ActionCodePage list(ActionCodeFilter filter, int page, int size) {
        Page<ActionCode> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ActionCodePage(result.getRecords(), result.getTotal());
    }

    public void create(ActionCodeForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("动作代码已存在，请直接编辑原有配置");
        }
    }

    public void update(long id, ActionCodeForm form) {
        ActionCode row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("动作代码已存在，请直接编辑原有配置");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ActionCode>lambdaUpdate()
                .eq(ActionCode::getId, id).set(ActionCode::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new BizException("该动作代码正在标准工时配置中使用，不能删除");
        }
    }

    @Transactional
    public void deleteBatch(List<Long> ids) {
        for (Long id : ids.stream().distinct().toList()) {
            try {
                requireExisting(mapper.deleteById(id));
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                throw new BizException("所选动作代码仍被标准工时配置引用，请先删除相关标准工时或移除对应动作明细；本次批量删除已取消");
            }
        }
    }

    public String export(ActionCodeFilter filter) {
        StringBuilder csv = new StringBuilder("分类,分组,序号,动作描述,中文缩写,动作代码,TMU,min,动素,应用范围举例说明,状态,最后修改日期\r\n");
        for (ActionCode row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCategory())).append(',')
                    .append(csvCell(row.getActionGroup())).append(',')
                    .append(row.getSourceSequence() == null ? "" : row.getSourceSequence()).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(csvCell(row.getShortName())).append(',')
                    .append(csvCell(row.getCode())).append(',')
                    .append(decimal(row.getTmu())).append(',')
                    .append(decimal(row.getMinutes())).append(',')
                    .append(csvCell(row.getMotionElements())).append(',')
                    .append(csvCell(row.getApplicationScope())).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return "\uFEFF" + csv;
    }

    private static LambdaQueryWrapper<ActionCode> query(ActionCodeFilter filter) {
        LambdaQueryWrapper<ActionCode> query = Wrappers.lambdaQuery();
        String keyword = clean(filter.keyword());
        String category = clean(filter.category());
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("short_name LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("action_group LIKE {0} ESCAPE '!'", pattern));
        }
        if (!category.isEmpty()) query.apply("category LIKE {0} ESCAPE '!'", contains(category));
        // The workbook rows are inserted in file order. Its sequence numbers restart in each group.
        return query.eq(filter.disabled() != null, ActionCode::getDisabled, filter.disabled())
                .orderByAsc(ActionCode::getId);
    }

    private static ActionCode toEntity(ActionCodeForm form) {
        ActionCode row = new ActionCode();
        row.setCategory(form.category()); row.setActionGroup(form.actionGroup()); row.setSourceSequence(form.sourceSequence());
        row.setDescription(form.description()); row.setShortName(form.shortName()); row.setCode(form.code());
        row.setTmu(form.tmu()); row.setMinutes(form.minutes()); row.setMotionElements(form.motionElements()); row.setApplicationScope(form.applicationScope());
        return row;
    }

    private static String clean(String value) { return value == null ? "" : value.strip(); }
    private static String decimal(java.math.BigDecimal value) { return value == null ? "" : value.stripTrailingZeros().toPlainString(); }
    private static void requireExisting(int affectedRows) { if (affectedRows == 0) throw new BizException("该记录已不存在，请刷新列表"); }
}
