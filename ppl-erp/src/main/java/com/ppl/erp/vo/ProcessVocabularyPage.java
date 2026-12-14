package com.ppl.erp.vo;

import com.ppl.erp.entity.ProcessVocabulary;

import java.util.List;

public record ProcessVocabularyPage(List<ProcessVocabulary> records, long total) {
}
