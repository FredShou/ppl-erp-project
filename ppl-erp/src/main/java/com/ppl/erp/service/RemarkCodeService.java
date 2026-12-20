package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.RemarkCodeFilter;
import com.ppl.erp.dto.RemarkCodeForm;
import com.ppl.erp.entity.RemarkCode;
import com.ppl.erp.entity.RemarkType;
import com.ppl.erp.mapper.RemarkCodeMapper;
import com.ppl.erp.mapper.RemarkTypeMapper;
import com.ppl.erp.vo.RemarkCodePage;
import com.ppl.erp.vo.RemarkTypeTreeOption;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class RemarkCodeService {

    private final RemarkCodeMapper mapper;
    private final RemarkTypeMapper remarkTypeMapper;

    public List<RemarkTypeTreeOption> listTypes() {
        List<RemarkType> types = remarkTypeMapper.selectList(Wrappers.<RemarkType>lambdaQuery()
                .orderByAsc(RemarkType::getCategory, RemarkType::getCode));
        Map<Long, Long> counts = mapper.selectList(Wrappers.<RemarkCode>query()
                        .select("remark_type_id"))
                .stream()
                .filter(row -> row.getRemarkTypeId() != null)
                .collect(Collectors.groupingBy(RemarkCode::getRemarkTypeId, Collectors.counting()));
        return types.stream()
                .map(type -> new RemarkTypeTreeOption(
                        type.getId(),
                        type.getCategory(),
                        type.getCode(),
                        type.getDescription(),
                        Boolean.TRUE.equals(type.getDisabled()),
                        counts.getOrDefault(type.getId(), 0L)))
                .toList();
    }

    public RemarkCodePage list(RemarkCodeFilter filter, int page, int size) {
        Page<RemarkCode> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new RemarkCodePage(result.getRecords(), result.getTotal());
    }

    public void create(RemarkCodeForm form) {
        RemarkType type = requireType(form.remarkTypeId());
        if (Boolean.TRUE.equals(type.getDisabled())) {
            throw new BizException("该备注类型已禁止，无法新增备注代码");
        }
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该备注类型下的代码已存在");
        }
    }

    public void update(long id, RemarkCodeForm form) {
        requireType(form.remarkTypeId());
        RemarkCode row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("该备注类型下的代码已存在");
        }
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(RemarkCodeFilter filter) {
        Map<Long, RemarkType> typesById = remarkTypeMapper.selectList(Wrappers.emptyWrapper())
                .stream()
                .collect(Collectors.toMap(RemarkType::getId, Function.identity(), (a, b) -> a));
        StringBuilder csv = new StringBuilder("\uFEFF备注类型,代码,备注,最后修改日期\r\n");
        for (RemarkCode row : mapper.selectList(query(filter))) {
            RemarkType type = typesById.get(row.getRemarkTypeId());
            String typeLabel = type == null ? "" : type.getDescription() + " (" + type.getCode() + ")";
            csv.append(csvCell(typeLabel)).append(',')
                    .append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getContent())).append(',')
                    .append(row.getUpdatedAt() == null ? "" : row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private RemarkType requireType(Long remarkTypeId) {
        RemarkType type = remarkTypeMapper.selectById(remarkTypeId);
        if (type == null) {
            throw new BizException("所选备注类型不存在，请刷新页面");
        }
        return type;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }

    private static RemarkCode toEntity(RemarkCodeForm form) {
        RemarkCode row = new RemarkCode();
        row.setRemarkTypeId(form.remarkTypeId());
        row.setCode(form.code());
        row.setContent(form.content());
        return row;
    }

    private static LambdaQueryWrapper<RemarkCode> query(RemarkCodeFilter filter) {
        LambdaQueryWrapper<RemarkCode> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("code LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("content LIKE {0} ESCAPE '!'", pattern));
        }
        return query.eq(filter.remarkTypeId() != null, RemarkCode::getRemarkTypeId, filter.remarkTypeId())
                .orderByAsc(RemarkCode::getCode, RemarkCode::getId);
    }
}
