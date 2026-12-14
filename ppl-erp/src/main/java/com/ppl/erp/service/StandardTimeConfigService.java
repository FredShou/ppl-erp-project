package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.StandardTimeActionForm;
import com.ppl.erp.dto.StandardTimeConfigFilter;
import com.ppl.erp.dto.StandardTimeConfigForm;
import com.ppl.erp.entity.ProcessVocabulary;
import com.ppl.erp.entity.StandardTimeAction;
import com.ppl.erp.entity.StandardTimeConfig;
import com.ppl.erp.mapper.StandardTimeActionMapper;
import com.ppl.erp.mapper.StandardTimeConfigMapper;
import com.ppl.erp.mapper.ProcessVocabularyMapper;
import com.ppl.erp.vo.StandardTimeConfigDetail;
import com.ppl.erp.vo.StandardTimeConfigPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class StandardTimeConfigService {

    private static final BigDecimal MACHINE_FACTOR = new BigDecimal("1.17");
    private static final BigDecimal MANUAL_FACTOR = new BigDecimal("1.11");

    private final StandardTimeConfigMapper configMapper;
    private final StandardTimeActionMapper actionMapper;
    private final ProcessVocabularyMapper vocabularyMapper;

    public StandardTimeConfigPage list(StandardTimeConfigFilter filter, int page, int size) {
        Page<StandardTimeConfig> result = configMapper.selectPage(new Page<>(page, size), query(filter));
        return new StandardTimeConfigPage(result.getRecords(), result.getTotal());
    }

    public StandardTimeConfigDetail detail(long id) {
        StandardTimeConfig config = configMapper.selectById(id);
        if (config == null) throw new BizException("该标准工时配置已不存在，请刷新列表");
        List<StandardTimeAction> actions = actionMapper.selectList(Wrappers.<StandardTimeAction>lambdaQuery()
                .eq(StandardTimeAction::getStandardTimeId, id).orderByAsc(StandardTimeAction::getLineNo));
        return new StandardTimeConfigDetail(config, actions);
    }

    @Transactional
    public void create(StandardTimeConfigForm form) {
        try {
            StandardTimeConfig config = toConfig(form, null);
            configMapper.insert(config);
            replaceActions(config.getId(), form.actions());
        } catch (DuplicateKeyException ex) {
            throw new BizException("同一文件、Sheet 和工序版本号已存在");
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("动作代码不存在，请先维护动作代码配置");
        }
    }

    @Transactional
    public void update(long id, StandardTimeConfigForm form) {
        try {
            StandardTimeConfig config = toConfig(form, id);
            requireExisting(configMapper.updateById(config));
            vocabularyMapper.update(Wrappers.<ProcessVocabulary>lambdaUpdate()
                    .eq(ProcessVocabulary::getStandardTimeId, id)
                    .set(ProcessVocabulary::getDescription, config.getProcessName()));
            actionMapper.delete(Wrappers.<StandardTimeAction>lambdaQuery().eq(StandardTimeAction::getStandardTimeId, id));
            replaceActions(id, form.actions());
        } catch (DuplicateKeyException ex) {
            throw new BizException("同一文件、Sheet 和工序版本号已存在");
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("动作代码不存在，请先维护动作代码配置");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(configMapper.update(Wrappers.<StandardTimeConfig>lambdaUpdate()
                .eq(StandardTimeConfig::getId, id).set(StandardTimeConfig::getDisabled, disabled)));
    }

    @Transactional
    public void delete(long id) {
        try {
            requireExisting(configMapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该工序已被工序词库引用，请先调整对应的词库配置");
        }
    }

    @Transactional
    public void deleteBatch(List<Long> ids) {
        List<Long> uniqueIds = ids.stream().distinct().toList();
        int deleted;
        try {
            deleted = configMapper.deleteByIds(uniqueIds);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("所选工序中有工序已被词库引用，本次批量删除已取消");
        }
        if (deleted != uniqueIds.size()) {
            throw new BizException("部分标准工时已不存在，请刷新列表后重试；本次批量删除已取消");
        }
    }

    public String export(StandardTimeConfigFilter filter) {
        StringBuilder csv = new StringBuilder("来源文件名,Sheet,版本号,工序标准工时,机器时间,手工时间,总TMU,加权TMU,标准工时/分钟,状态,最后修改日期\r\n");
        for (StandardTimeConfig row : configMapper.selectList(query(filter))) {
            csv.append(csvCell(row.getSourceFileName())).append(',')
                    .append(csvCell(row.getSheetName())).append(',').append(row.getVariantNo()).append(',')
                    .append(csvCell(row.getProcessName())).append(',').append(decimal(row.getMachineTimeTotal())).append(',')
                    .append(decimal(row.getManualTimeTotal())).append(',').append(decimal(row.getTotalTmu())).append(',')
                    .append(decimal(row.getWeightedTmu())).append(',').append(decimal(row.getStandardMinutes())).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return "\uFEFF" + csv;
    }

    private void replaceActions(long configId, List<StandardTimeActionForm> forms) {
        int lineNo = 0;
        for (StandardTimeActionForm form : forms) {
            StandardTimeAction row = new StandardTimeAction();
            row.setStandardTimeId(configId);
            row.setLineNo(++lineNo);
            row.setSourceSequence(form.sourceSequence());
            row.setActionCode(form.actionCode());
            row.setFrequency(form.frequency());
            row.setMachineTime(form.machineTime());
            row.setManualTime(form.manualTime());
            actionMapper.insert(row);
        }
    }

    private static StandardTimeConfig toConfig(StandardTimeConfigForm form, Long id) {
        BigDecimal machine = form.actions().stream().map(StandardTimeActionForm::machineTime).map(StandardTimeConfigService::zeroIfNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal manual = form.actions().stream().map(StandardTimeActionForm::manualTime).map(StandardTimeConfigService::zeroIfNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = machine.add(manual).setScale(2, RoundingMode.HALF_UP);
        BigDecimal weighted = manual.multiply(MANUAL_FACTOR).add(machine.multiply(MACHINE_FACTOR)).add(new BigDecimal("2"))
                .setScale(4, RoundingMode.HALF_UP);
        StandardTimeConfig row = new StandardTimeConfig();
        row.setId(id); row.setSourceFileName(form.sourceFileName()); row.setSheetName(form.sheetName());
        row.setVariantNo(form.variantNo()); row.setProcessName(form.processName()); row.setMachineTimeTotal(machine);
        row.setManualTimeTotal(manual); row.setTotalTmu(total); row.setWeightedTmu(weighted);
        row.setStandardMinutes(weighted.divide(new BigDecimal("60"), 4, RoundingMode.HALF_UP));
        return row;
    }

    private static BigDecimal zeroIfNull(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }

    private static LambdaQueryWrapper<StandardTimeConfig> query(StandardTimeConfigFilter filter) {
        LambdaQueryWrapper<StandardTimeConfig> query = Wrappers.lambdaQuery();
        String keyword = clean(filter.keyword());
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("source_file_name LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("sheet_name LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("process_name LIKE {0} ESCAPE '!'", pattern));
        }
        String file = clean(filter.sourceFileName());
        String sheet = clean(filter.sheetName());
        if (!file.isEmpty()) query.apply("source_file_name LIKE {0} ESCAPE '!'", contains(file));
        if (!sheet.isEmpty()) query.apply("sheet_name LIKE {0} ESCAPE '!'", contains(sheet));
        // 按录入顺序展示：标准工时按文件、Sheet、版本的顺序录入，新增的记录排在最后
        return query.eq(filter.disabled() != null, StandardTimeConfig::getDisabled, filter.disabled())
                .orderByAsc(StandardTimeConfig::getId);
    }

    private static String clean(String value) { return value == null ? "" : value.strip(); }
    private static String decimal(BigDecimal value) { return value == null ? "" : value.stripTrailingZeros().toPlainString(); }
    private static void requireExisting(int rows) { if (rows == 0) throw new BizException("该记录已不存在，请刷新列表"); }
}
