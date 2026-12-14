package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.ShippingMethodFilter;
import com.ppl.erp.dto.ShippingMethodForm;
import com.ppl.erp.entity.ShippingMethod;
import com.ppl.erp.mapper.ShippingMethodMapper;
import com.ppl.erp.vo.ShippingMethodPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class ShippingMethodService {

    private final ShippingMethodMapper mapper;

    public ShippingMethodPage list(ShippingMethodFilter filter, int page, int size) {
        Page<ShippingMethod> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new ShippingMethodPage(result.getRecords(), result.getTotal());
    }

    public void create(ShippingMethodForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("船运方法描述已存在");
        }
    }

    public void update(long id, ShippingMethodForm form) {
        ShippingMethod row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("船运方法描述已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<ShippingMethod>lambdaUpdate()
                .eq(ShippingMethod::getId, id)
                .set(ShippingMethod::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(ShippingMethodFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF描述,禁止,最后修改日期\r\n");
        for (ShippingMethod row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getDescription())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<ShippingMethod> query(ShippingMethodFilter filter) {
        LambdaQueryWrapper<ShippingMethod> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            query.apply("description LIKE {0} ESCAPE '!'", contains(keyword));
        }
        return query.eq(filter.disabled() != null, ShippingMethod::getDisabled, filter.disabled())
                .orderByAsc(ShippingMethod::getDescription);
    }

    private static ShippingMethod toEntity(ShippingMethodForm form) {
        ShippingMethod row = new ShippingMethod();
        row.setDescription(form.description());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
