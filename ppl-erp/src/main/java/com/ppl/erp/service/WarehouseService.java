package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.WarehouseFilter;
import com.ppl.erp.dto.WarehouseForm;
import com.ppl.erp.entity.Warehouse;
import com.ppl.erp.mapper.WarehouseMapper;
import com.ppl.erp.vo.WarehousePage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseMapper mapper;

    public WarehousePage list(WarehouseFilter filter, int page, int size) {
        Page<Warehouse> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new WarehousePage(result.getRecords(), result.getTotal());
    }

    public void create(WarehouseForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("仓库代码已存在");
        }
    }

    public void update(long id, WarehouseForm form) {
        Warehouse row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("仓库代码已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<Warehouse>lambdaUpdate()
                .eq(Warehouse::getId, id)
                .set(Warehouse::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(WarehouseFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,工厂,城市,禁止,仓库管理,最后修改日期\r\n");
        for (Warehouse row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
                    .append(csvCell(row.getFactory())).append(',')
                    .append(csvCell(row.getCity())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getWarehouseManaged() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<Warehouse> query(WarehouseFilter filter) {
        LambdaQueryWrapper<Warehouse> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            query.apply("(code LIKE {0} ESCAPE '!' OR name LIKE {0} ESCAPE '!' OR factory LIKE {0} ESCAPE '!' OR city LIKE {0} ESCAPE '!')", contains(keyword));
        }
        return query.eq(filter.disabled() != null, Warehouse::getDisabled, filter.disabled())
                .orderByAsc(Warehouse::getCode);
    }

    private static Warehouse toEntity(WarehouseForm form) {
        Warehouse row = new Warehouse();
        row.setCode(form.code());
        row.setName(form.name());
        row.setFactory(form.factory());
        row.setCity(form.city());
        row.setWarehouseManaged(form.warehouseManaged());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
