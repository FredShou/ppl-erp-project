package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PaymentMethodFilter;
import com.ppl.erp.dto.PaymentMethodForm;
import com.ppl.erp.entity.PaymentMethod;
import com.ppl.erp.mapper.PaymentMethodMapper;
import com.ppl.erp.vo.PaymentMethodPage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class PaymentMethodService {

    private final PaymentMethodMapper mapper;

    public PaymentMethodPage list(PaymentMethodFilter filter, int page, int size) {
        Page<PaymentMethod> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new PaymentMethodPage(result.getRecords(), result.getTotal());
    }

    public void create(PaymentMethodForm form) {
        try {
            mapper.insert(toEntity(form));
        } catch (DuplicateKeyException ex) {
            throw new BizException("付款方式描述已存在");
        }
    }

    public void update(long id, PaymentMethodForm form) {
        PaymentMethod row = toEntity(form);
        row.setId(id);
        try {
            requireExisting(mapper.updateById(row));
        } catch (DuplicateKeyException ex) {
            throw new BizException("付款方式描述已存在");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        requireExisting(mapper.update(Wrappers.<PaymentMethod>lambdaUpdate()
                .eq(PaymentMethod::getId, id)
                .set(PaymentMethod::getDisabled, disabled)));
    }

    public void delete(long id) {
        requireExisting(mapper.deleteById(id));
    }

    public String export(PaymentMethodFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFF描述,信用证,付款周期（天）,状态,最后修改日期\r\n");
        for (PaymentMethod row : mapper.selectList(query(filter))) {
            csv.append(csvCell(row.getDescription())).append(',')
                    .append(row.getLetterOfCredit() ? "是" : "否").append(',')
                    .append(row.getPaymentDays()).append(',')
                    .append(row.getDisabled() ? "已停用" : "已启用").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n");
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<PaymentMethod> query(PaymentMethodFilter filter) {
        LambdaQueryWrapper<PaymentMethod> query = Wrappers.lambdaQuery();
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        if (!keyword.isEmpty()) {
            query.apply("description LIKE {0} ESCAPE '!'", contains(keyword));
        }
        return query.eq(filter.disabled() != null, PaymentMethod::getDisabled, filter.disabled())
                .orderByAsc(PaymentMethod::getDescription);
    }

    private static PaymentMethod toEntity(PaymentMethodForm form) {
        PaymentMethod row = new PaymentMethod();
        row.setDescription(form.description());
        row.setLetterOfCredit(form.letterOfCredit());
        row.setPaymentDays(form.paymentDays().intValueExact());
        return row;
    }

    private static void requireExisting(int affectedRows) {
        if (affectedRows == 0) {
            throw new BizException("该记录已不存在，请刷新列表");
        }
    }
}
