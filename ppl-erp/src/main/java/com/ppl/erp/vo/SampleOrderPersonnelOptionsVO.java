package com.ppl.erp.vo;

import java.util.List;

public record SampleOrderPersonnelOptionsVO(
        List<PersonnelOption> merchandisers,
        List<PersonnelOption> patternMakers,
        List<PersonnelOption> technicians,
        List<PersonnelOption> buyers
) {
    public record PersonnelOption(
            long id,
            String username,
            String displayName
    ) {
    }
}
