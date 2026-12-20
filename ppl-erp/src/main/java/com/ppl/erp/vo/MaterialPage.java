package com.ppl.erp.vo;

import java.util.List;

public record MaterialPage(List<MaterialItemVO> records, long total) {
}
