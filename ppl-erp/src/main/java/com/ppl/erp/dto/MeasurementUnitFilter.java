package com.ppl.erp.dto;

import com.ppl.erp.entity.MeasurementUnitType;
import jakarta.validation.constraints.Size;

public record MeasurementUnitFilter(@Size(max = 120) String keyword, Boolean disabled, MeasurementUnitType unitType) {
}
