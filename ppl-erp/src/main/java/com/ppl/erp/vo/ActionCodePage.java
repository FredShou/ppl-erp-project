package com.ppl.erp.vo;

import com.ppl.erp.entity.ActionCode;

import java.util.List;

public record ActionCodePage(List<ActionCode> records, long total) {
}
