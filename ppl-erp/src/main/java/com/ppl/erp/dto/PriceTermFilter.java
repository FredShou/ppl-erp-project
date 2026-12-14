package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record PriceTermFilter(@Size(max = 120) String keyword, Boolean disabled) {
}
