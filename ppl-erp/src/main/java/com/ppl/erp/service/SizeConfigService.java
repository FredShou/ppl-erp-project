package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SizeConfigFilter;
import com.ppl.erp.dto.SizeConfigForm;
import com.ppl.erp.entity.SizeConfig;
import com.ppl.erp.mapper.SizeConfigMapper;
import com.ppl.erp.vo.SizeConfigPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class SizeConfigService {

    private final SizeConfigMapper mapper;

    public SizeConfigPage list(SizeConfigFilter filter, int page, int size) {
        Page<SizeConfig> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new SizeConfigPage(result.getRecords(), result.getTotal());
    }

    public List<String> listGroups() {
        return mapper.selectList(Wrappers.<SizeConfig>query()
                        .select("DISTINCT group_code")
                        .orderByAsc("group_code"))
                .stream()
                .map(SizeConfig::getGroupCode)
                .filter(code -> code != null && !code.isBlank())
                .distinct()
                .toList();
    }

    public void create(SizeConfigForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该组合下的尺码已存在");
        }
    }

    public void update(long id, SizeConfigForm form) {
        SizeConfig row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该组合下的尺码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<SizeConfig>lambdaUpdate()
                .eq(SizeConfig::getId, id)
                .set(SizeConfig::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该尺码已被引用，无法删除");
        }
    }

    public String export(SizeConfigFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF组合,尺码,序列号,禁止,最后修改日期\r\n");
        for (SizeConfig row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getGroupCode())).append(',')
                    .append(csvCell(row.getCode())).append(',')
                    .append(row.getSeqNo() == null ? "" : row.getSeqNo()).append(',')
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

    private static SizeConfig toEntity(SizeConfigForm form) {
        SizeConfig row = new SizeConfig();
        row.setGroupCode(form.groupCode());
        row.setCode(form.code());
        row.setSeqNo(form.seqNo());
        return row;
    }

    private static LambdaQueryWrapper<SizeConfig> query(SizeConfigFilter filter) {
        LambdaQueryWrapper<SizeConfig> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("group_code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("code LIKE {0} ESCAPE '!'", pattern));
        }
        String groupCode = filter.groupCode() == null ? "" : filter.groupCode().strip();
        return query.eq(!groupCode.isEmpty(), SizeConfig::getGroupCode, groupCode)
                .eq(filter.disabled() != null, SizeConfig::getDisabled, filter.disabled())
                .orderByAsc(SizeConfig::getGroupCode, SizeConfig::getSeqNo, SizeConfig::getId);
    }
}
