package com.ppl.erp.security;

import com.ppl.erp.vo.SampleOrderPersonnelOptionsVO;
import com.ppl.erp.vo.SampleOrderPersonnelOptionsVO.PersonnelOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderPersonnelDirectory {

    public static final String ROLE_MERCHANDISER = "MERCHANDISER";
    public static final String ROLE_PATTERN_MAKER = "PATTERN_MAKER";
    public static final String ROLE_TECHNICIAN = "TECHNICIAN";
    public static final String ROLE_BUYER = "BUYER";

    private final JdbcClient jdbc;

    @Transactional(readOnly = true)
    public SampleOrderPersonnelOptionsVO listOptions() {
        List<RoleUserRow> rows = jdbc.sql("""
                        SELECT r.system_code, u.id, u.username, u.display_name
                        FROM erp_role r
                        JOIN erp_user_role ur ON ur.role_id = r.id
                        JOIN erp_user u ON u.id = ur.user_id
                        WHERE r.system_code IN (:codes)
                          AND u.locked = FALSE
                        ORDER BY u.display_name, u.username, u.id
                        """)
                .param("codes", List.of(ROLE_MERCHANDISER, ROLE_PATTERN_MAKER, ROLE_TECHNICIAN, ROLE_BUYER))
                .query(RoleUserRow.class)
                .list();

        List<PersonnelOption> merchandisers = new ArrayList<>();
        List<PersonnelOption> patternMakers = new ArrayList<>();
        List<PersonnelOption> technicians = new ArrayList<>();
        List<PersonnelOption> buyers = new ArrayList<>();

        for (RoleUserRow row : rows) {
            PersonnelOption option = new PersonnelOption(row.id(), row.username(), row.displayName());
            switch (row.systemCode()) {
                case ROLE_MERCHANDISER -> merchandisers.add(option);
                case ROLE_PATTERN_MAKER -> patternMakers.add(option);
                case ROLE_TECHNICIAN -> technicians.add(option);
                case ROLE_BUYER -> buyers.add(option);
                default -> {
                }
            }
        }
        return new SampleOrderPersonnelOptionsVO(merchandisers, patternMakers, technicians, buyers);
    }

    private record RoleUserRow(String systemCode, long id, String username, String displayName) {
    }
}
