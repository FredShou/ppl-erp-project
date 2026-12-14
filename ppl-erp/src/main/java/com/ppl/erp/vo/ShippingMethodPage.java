package com.ppl.erp.vo;

import com.ppl.erp.entity.ShippingMethod;

import java.util.List;

public record ShippingMethodPage(List<ShippingMethod> records, long total) {
}
