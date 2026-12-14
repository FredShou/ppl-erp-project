package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ProcessVocabularyFilter;
import com.ppl.erp.dto.ProcessVocabularyForm;
import com.ppl.erp.entity.ProcessVocabulary;
import com.ppl.erp.entity.StandardTimeConfig;
import com.ppl.erp.mapper.ProcessVocabularyMapper;
import com.ppl.erp.mapper.StandardTimeConfigMapper;
import com.ppl.erp.vo.ProcessVocabularyPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;
import static com.ppl.erp.entity.ProcessVocabularyOption.Category.FABRIC_LEVEL;
import static com.ppl.erp.entity.ProcessVocabularyOption.Category.MACHINE_TYPE;
import static com.ppl.erp.entity.ProcessVocabularyOption.Category.PROCESS_GRADE;

@Service
@RequiredArgsConstructor
public class ProcessVocabularyService {

    private final ProcessVocabularyMapper mapper;
    private final StandardTimeConfigMapper standardTimeMapper;
    private final ProcessVocabularyOptionService options;

    public ProcessVocabularyPage list(ProcessVocabularyFilter filter, int page, int size) {
        Page<ProcessVocabulary> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ProcessVocabularyPage(result.getRecords(), result.getTotal());
    }

    public List<Section> sections() {
        return mapper.selectList(Wrappers.<ProcessVocabulary>lambdaQuery()
                        .select(ProcessVocabulary::getProcessType, ProcessVocabulary::getProcessGroup)
                        .groupBy(ProcessVocabulary::getProcessType, ProcessVocabulary::getProcessGroup)
                        .orderByAsc(ProcessVocabulary::getProcessType, ProcessVocabulary::getProcessGroup))
                .stream().map(row -> new Section(row.getProcessType(), row.getProcessGroup())).toList();
    }

    public List<Source> sources(String keyword) {
        String term = clean(keyword);
        String pattern = contains(term);
        LambdaQueryWrapper<StandardTimeConfig> query = Wrappers.<StandardTimeConfig>lambdaQuery()
                .select(StandardTimeConfig::getId, StandardTimeConfig::getProcessName, StandardTimeConfig::getSourceFileName,
                        StandardTimeConfig::getSheetName, StandardTimeConfig::getVariantNo, StandardTimeConfig::getStandardMinutes)
                .eq(StandardTimeConfig::getDisabled, false)
                .and(!term.isEmpty(), group -> group.apply("process_name LIKE {0} ESCAPE '!'", pattern)
                        .or().apply("source_file_name LIKE {0} ESCAPE '!'", pattern)
                        .or().apply("sheet_name LIKE {0} ESCAPE '!'", pattern))
                .orderByAsc(StandardTimeConfig::getProcessName, StandardTimeConfig::getId)
                .last("LIMIT 50");
        return standardTimeMapper.selectList(query).stream()
                .map(row -> new Source(row.getId(), row.getProcessName(), row.getSourceFileName(), row.getSheetName(),
                        row.getVariantNo(), row.getStandardMinutes().setScale(2, RoundingMode.HALF_UP)))
                .toList();
    }

    @Transactional
    public void create(ProcessVocabularyForm form) {
        try {
            mapper.insert(toEntity(form, null));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该页签和部位已存在同一工序、机器类型和等级的配置");
        }
    }

    @Transactional
    public void update(long id, ProcessVocabularyForm form) {
        ProcessVocabulary existing = mapper.selectById(id);
        if (existing == null) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
        ProcessVocabulary row = toEntity(form, existing);
        try {
            int updated = mapper.update(row, Wrappers.<ProcessVocabulary>lambdaUpdate()
                    .eq(ProcessVocabulary::getId, id)
                    .eq(ProcessVocabulary::getMachineType, existing.getMachineType())
                    .eq(ProcessVocabulary::getFabricLevel, existing.getFabricLevel())
                    .eq(ProcessVocabulary::getProcessGrade, existing.getProcessGrade()));
            if (updated == 0) {
                throw new BizException("该记录已被修改或删除，请刷新列表");
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException("该页签和部位已存在同一工序、机器类型和等级的配置");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ProcessVocabulary>lambdaUpdate()
                .eq(ProcessVocabulary::getId, id)
                .set(ProcessVocabulary::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(ProcessVocabularyFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF工序页签,部位,工序,机器类型,面料等级,工序等级,GST时间/分钟,TOV值分,单价,状态,最后修改日期\r\n");
        for (ProcessVocabulary row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getProcessType())).append(',')
                    .append(csvCell(row.getProcessGroup())).append(',')
                    .append(csvCell(row.getDescription())).append(',')
                    .append(csvCell(row.getMachineType())).append(',')
                    .append(csvCell(row.getFabricLevel())).append(',')
                    .append(csvCell(row.getProcessGrade())).append(',')
                    .append(decimal(row.getGstMinutes())).append(',')
                    .append(decimal(row.getTovValue())).append(',')
                    .append(decimal(row.getUnitPrice())).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<ProcessVocabulary> query(ProcessVocabularyFilter filter) {
        LambdaQueryWrapper<ProcessVocabulary> query = Wrappers.lambdaQuery();
        String keyword = clean(filter.keyword());
        String processType = clean(filter.processType());
        String sourcePage = clean(filter.sourcePage());
        String processGroup = clean(filter.processGroup());
        String machineType = clean(filter.machineType());
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("process_type LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("process_group LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("description LIKE {0} ESCAPE '!'", pattern));
        }
        if (!processType.isEmpty()) {
            query.apply("process_type LIKE {0} ESCAPE '!'", contains(processType));
        }
        if (!machineType.isEmpty()) {
            query.apply("machine_type LIKE {0} ESCAPE '!'", contains(machineType));
        }
        return query.eq(!sourcePage.isEmpty(), ProcessVocabulary::getProcessType, sourcePage)
                .eq(!processGroup.isEmpty(), ProcessVocabulary::getProcessGroup, processGroup)
                .eq(filter.disabled() != null, ProcessVocabulary::getDisabled, filter.disabled())
                .orderByAsc(ProcessVocabulary::getProcessType)
                .orderByAsc(ProcessVocabulary::getProcessGroup)
                .orderByAsc(ProcessVocabulary::getDescription, ProcessVocabulary::getId);
    }

    private ProcessVocabulary toEntity(ProcessVocabularyForm form, ProcessVocabulary existing) {
        StandardTimeConfig source = standardTimeMapper.selectOne(Wrappers.<StandardTimeConfig>lambdaQuery()
                .eq(StandardTimeConfig::getId, form.standardTimeId())
                .last("FOR SHARE"));
        boolean keepingSource = existing != null && form.standardTimeId().equals(existing.getStandardTimeId());
        if (source == null || (source.getDisabled() && !keepingSource)) {
            throw new BizException("该工序已停用或不存在，请重新从工序大类中选择");
        }
        ProcessVocabulary row = new ProcessVocabulary();
        row.setProcessType(form.processType());
        row.setProcessGroup(form.processGroup());
        row.setStandardTimeId(source.getId());
        row.setDescription(source.getProcessName());
        row.setMachineType(options.resolve(MACHINE_TYPE, form.machineType(), existing == null ? null : existing.getMachineType()));
        row.setFabricLevel(options.resolve(FABRIC_LEVEL, form.fabricLevel(), existing == null ? null : existing.getFabricLevel()));
        row.setProcessGrade(options.resolve(PROCESS_GRADE, form.processGrade(), existing == null ? null : existing.getProcessGrade()));
        row.setGstMinutes(form.gstMinutes());
        row.setTovValue(form.tovValue());
        row.setUnitPrice(form.unitPrice());
        return row;
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    private static String decimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    public record Section(String processType, String processGroup) { }

    public record Source(long id, String processName, String sourceFileName, String sheetName, int variantNo,
                         @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal gstMinutes) { }
}
