package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.StyleProcessSheetFilter;
import com.ppl.erp.dto.StyleProcessSheetForm;
import com.ppl.erp.entity.StyleProcessSheet;
import com.ppl.erp.mapper.StyleProcessSheetMapper;
import com.ppl.erp.vo.StyleProcessSheetPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class StyleProcessSheetService {

    private final StyleProcessSheetMapper mapper;

    public StyleProcessSheetPage list(StyleProcessSheetFilter filter, int page, int size) {
        Page<StyleProcessSheet> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new StyleProcessSheetPage(result.getRecords(), result.getTotal());
    }

    public void create(StyleProcessSheetForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("同一订单和款式下的工序号已存在");
        }
    }

    public void update(long id, StyleProcessSheetForm form) {
        StyleProcessSheet row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("同一订单和款式下的工序号已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<StyleProcessSheet>lambdaUpdate()
                .eq(StyleProcessSheet::getId, id)
                .set(StyleProcessSheet::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(StyleProcessSheetFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF订单编号,款式描述,客户,款式编号,分析日期,分析员,GST时间分钟,工序号,视频编码,工序描述,机器类型,面料类型,工序等级,基础时间,GST时间分钟,视频时间（分钟）,速度分,最终时间,状态,最后修改日期\r\n");
        for (StyleProcessSheet row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getOrderNumber())).append(',')
                    .append(csvCell(row.getStyleDescription())).append(',')
                    .append(csvCell(row.getCustomer())).append(',')
                    .append(csvCell(row.getStyleNumber())).append(',')
                    .append(row.getAnalysisDate().format(CSV_DATE_FORMAT)).append(',')
                    .append(csvCell(row.getAnalyst())).append(',')
                    .append(decimal(row.getGstMinutes())).append(',')
                    .append(row.getProcessNo()).append(',')
                    .append(csvCell(row.getVideoCode())).append(',')
                    .append(csvCell(row.getProcessDescription())).append(',')
                    .append(csvCell(row.getMachineType())).append(',')
                    .append(csvCell(row.getFabricType())).append(',')
                    .append(csvCell(row.getProcessGrade())).append(',')
                    .append(decimal(row.getBasicTime())).append(',')
                    .append(decimal(row.getGstTimeMinutes())).append(',')
                    .append(decimal(row.getVideoTimeMinutes())).append(',')
                    .append(decimal(row.getSpeedFactor())).append(',')
                    .append(decimal(row.getFinalTime())).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<StyleProcessSheet> query(StyleProcessSheetFilter filter) {
        LambdaQueryWrapper<StyleProcessSheet> query = Wrappers.lambdaQuery();
        String keyword = clean(filter.keyword());
        if (!keyword.isEmpty()) {
            String pattern = contains(keyword);
            query.and(group -> group.apply("order_number LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("style_description LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("customer LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("style_number LIKE {0} ESCAPE '!'", pattern)
                    .or().apply("process_description LIKE {0} ESCAPE '!'", pattern));
        }
        String orderNumber = clean(filter.orderNumber());
        String styleNumber = clean(filter.styleNumber());
        if (!orderNumber.isEmpty()) query.apply("order_number LIKE {0} ESCAPE '!'", contains(orderNumber));
        if (!styleNumber.isEmpty()) query.apply("style_number LIKE {0} ESCAPE '!'", contains(styleNumber));
        return query.eq(filter.disabled() != null, StyleProcessSheet::getDisabled, filter.disabled())
                .orderByAsc(StyleProcessSheet::getOrderNumber)
                .orderByAsc(StyleProcessSheet::getStyleNumber)
                .orderByAsc(StyleProcessSheet::getProcessNo);
    }

    private static StyleProcessSheet toEntity(StyleProcessSheetForm form) {
        StyleProcessSheet row = new StyleProcessSheet();
        row.setOrderNumber(form.orderNumber());
        row.setStyleDescription(form.styleDescription());
        row.setCustomer(form.customer());
        row.setStyleNumber(form.styleNumber());
        row.setAnalysisDate(form.analysisDate());
        row.setAnalyst(form.analyst());
        row.setGstMinutes(form.gstMinutes());
        row.setImageUrl(form.imageUrl());
        row.setProcessNo(form.processNo());
        row.setVideoCode(form.videoCode());
        row.setProcessDescription(form.processDescription());
        row.setMachineType(form.machineType());
        row.setFabricType(form.fabricType());
        row.setProcessGrade(form.processGrade());
        row.setBasicTime(form.basicTime());
        row.setGstTimeMinutes(form.gstTimeMinutes());
        row.setVideoTimeMinutes(form.videoTimeMinutes());
        row.setSpeedFactor(form.speedFactor());
        row.setFinalTime(form.finalTime());
        return row;
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    private static String decimal(java.math.BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) throw new BizException("该记录已不存在，请刷新列表");
    }
}
