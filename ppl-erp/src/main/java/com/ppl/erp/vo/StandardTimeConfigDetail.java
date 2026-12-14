package com.ppl.erp.vo;

import com.ppl.erp.entity.StandardTimeAction;
import com.ppl.erp.entity.StandardTimeConfig;

import java.util.List;

public record StandardTimeConfigDetail(StandardTimeConfig config, List<StandardTimeAction> actions) {
}
