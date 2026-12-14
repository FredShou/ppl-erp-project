package com.ppl.erp.vo;

import com.ppl.erp.entity.PaymentMethod;

import java.util.List;

public record PaymentMethodPage(List<PaymentMethod> records, long total) {
}
