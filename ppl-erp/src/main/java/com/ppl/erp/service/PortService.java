package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PortFilter;
import com.ppl.erp.dto.PortForm;
import com.ppl.erp.entity.Port;
import com.ppl.erp.mapper.PortMapper;
import com.ppl.erp.vo.PortPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class PortService {

    private final PortMapper mapper;

    public PortPage list(PortFilter filter, int page, int size) {
        Page<Port> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new PortPage(result.getRecords(), result.getTotal());
    }

    public void create(PortForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该港口代码已存在");
        }
    }

    public void update(long id, PortForm form) {
        Port row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该港口代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<Port>lambdaUpdate()
                .eq(Port::getId, id)
                .set(Port::getDisabled, disabled)));
    }

    public void delete(long id) {
        try {
            requireExisting(mapper.deleteById(id));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException("该港口已被引用，无法删除");
        }
    }

    public String export(PortFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,禁止,最后修改日期\r\n");
        for (Port row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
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

    private static Port toEntity(PortForm form) {
        Port row = new Port();
        row.setCode(form.code());
        row.setName(form.name());
        return row;
    }

    private static LambdaQueryWrapper<Port> query(PortFilter filter) {
        LambdaQueryWrapper<Port> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("name LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.disabled() != null, Port::getDisabled, filter.disabled())
                .orderByAsc(Port::getCode, Port::getId);
    }
}
