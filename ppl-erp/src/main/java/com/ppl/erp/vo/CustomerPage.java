package com.ppl.erp.vo;

import com.ppl.erp.entity.Customer;

import java.util.List;

public record CustomerPage(List<Customer> records, long total) {
}
