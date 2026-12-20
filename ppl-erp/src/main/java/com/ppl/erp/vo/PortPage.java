package com.ppl.erp.vo;

import com.ppl.erp.entity.Port;

import java.util.List;

public record PortPage(List<Port> records, long total) {
}
