package com.ppl.erp.vo;
import com.ppl.erp.entity.Season;
import java.util.List;
public record SeasonPage(List<Season> records, long total) {}
