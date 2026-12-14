package com.ppl.erp.mapper;

import com.ppl.erp.dto.PartnerCompanyForm;
import com.ppl.erp.dto.PartnerRoleForm;
import com.ppl.erp.entity.PartnerKind;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PartnerRepository {

    private static final String SEARCH = """
            FROM base_business_partner p
            WHERE (:pattern = '' OR p.code LIKE :pattern ESCAPE '!'
                OR p.name LIKE :pattern ESCAPE '!' OR p.alternate_name LIKE :pattern ESCAPE '!')
              AND EXISTS (
                SELECT 1 FROM base_business_partner_role r
                WHERE r.partner_id = p.id AND r.kind IN (:kinds)
                  AND (:disabled IS NULL OR r.disabled = :disabled)
              )
            """;

    private final JdbcClient jdbc;

    public long count(Search search) {
        return jdbc.sql("SELECT COUNT(*) " + SEARCH)
                .paramSource(search).query(Long.class).single();
    }

    public List<Company> search(Search search, Integer limit, long offset) {
        String sql = "SELECT p.* " + SEARCH + " ORDER BY p.code";
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("pattern", search.pattern());
        parameters.put("kinds", search.kinds());
        parameters.put("disabled", search.disabled());
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            parameters.put("limit", limit);
            parameters.put("offset", offset);
        }
        return jdbc.sql(sql).params(parameters).query(Company.class).list();
    }

    public List<Role> roles(List<Long> partnerIds, List<PartnerKind> kinds) {
        return roles(partnerIds, kinds, false);
    }

    public List<Role> lockRoles(long partnerId) {
        return roles(List.of(partnerId), List.of(PartnerKind.values()), true);
    }

    private List<Role> roles(List<Long> partnerIds, List<PartnerKind> kinds, boolean lock) {
        if (partnerIds.isEmpty() || kinds.isEmpty()) return List.of();
        return jdbc.sql("""
                SELECT * FROM base_business_partner_role
                WHERE partner_id IN (:ids) AND kind IN (:kinds)
                ORDER BY kind
                """ + (lock ? " FOR UPDATE" : "")).param("ids", partnerIds)
                .param("kinds", kinds.stream().map(PartnerKind::name).toList())
                .query(Role.class).list();
    }

    public Optional<Company> find(long id, boolean lock) {
        return jdbc.sql("SELECT * FROM base_business_partner WHERE id = :id" + (lock ? " FOR UPDATE" : ""))
                .param("id", id).query(Company.class).optional();
    }

    public Optional<Company> lockByCode(String code) {
        return jdbc.sql("SELECT * FROM base_business_partner WHERE code = :code FOR UPDATE")
                .param("code", code).query(Company.class).optional();
    }

    public long insertCompany(PartnerCompanyForm form, LocalDateTime updatedAt, String updatedBy) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO base_business_partner
                    (code, name, alternate_name, country_code, city, currency_code, parent_company, updated_at, updated_by)
                VALUES (:code, :name, :alternateName, :countryCode, :city, :currencyCode, :parentCompany,
                    COALESCE(:updatedAt, CURRENT_TIMESTAMP(6)), :updatedBy)
                """).paramSource(Company.of(0, form, updatedAt, updatedBy)).update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    public void updateCompany(long id, PartnerCompanyForm form, String updatedBy) {
        jdbc.sql("""
                UPDATE base_business_partner SET code = :code, name = :name, alternate_name = :alternateName,
                    country_code = :countryCode, city = :city, currency_code = :currencyCode,
                    parent_company = :parentCompany, updated_at = CURRENT_TIMESTAMP(6), updated_by = :updatedBy
                WHERE id = :id
                """).paramSource(Company.of(id, form, null, updatedBy)).update();
    }

    public void insertRole(long id, PartnerRoleForm form, LocalDateTime updatedAt, String updatedBy) {
        jdbc.sql("""
                INSERT INTO base_business_partner_role
                    (partner_id, kind, disabled, payment_term, price_term, account_number, bank_name,
                    international_code, tax_number, has_image, updated_at, updated_by)
                VALUES (:partnerId, :kind, :disabled, :paymentTerm, :priceTerm, :accountNumber, :bankName,
                    :internationalCode, :taxNumber, :hasImage, COALESCE(:updatedAt, CURRENT_TIMESTAMP(6)), :updatedBy)
                """).paramSource(Role.of(id, form, updatedAt, updatedBy)).update();
    }

    public void updateRole(long id, PartnerRoleForm form, String updatedBy) {
        jdbc.sql("""
                UPDATE base_business_partner_role SET disabled = :disabled, payment_term = :paymentTerm,
                    price_term = :priceTerm, account_number = :accountNumber, bank_name = :bankName,
                    international_code = :internationalCode, tax_number = :taxNumber, has_image = :hasImage,
                    updated_at = CURRENT_TIMESTAMP(6), updated_by = :updatedBy
                WHERE partner_id = :partnerId AND kind = :kind
                """).paramSource(Role.of(id, form, null, updatedBy)).update();
    }

    public void deleteRole(long id, PartnerKind kind) {
        jdbc.sql("DELETE FROM base_business_partner_role WHERE partner_id = :id AND kind = :kind")
                .param("id", id).param("kind", kind.name()).update();
        jdbc.sql("""
                DELETE FROM base_business_partner WHERE id = :id AND NOT EXISTS (
                    SELECT 1 FROM base_business_partner_role WHERE partner_id = :id
                )
                """).param("id", id).update();
    }

    public record Search(String pattern, List<String> kinds, Boolean disabled) {
    }

    public record Company(long id, String code, String name, String alternateName, String countryCode,
                          String city, String currencyCode, String parentCompany, LocalDateTime updatedAt,
                          String updatedBy) {
        static Company of(long id, PartnerCompanyForm form, LocalDateTime updatedAt, String updatedBy) {
            return new Company(id, form.code(), form.name(), form.alternateName(), form.countryCode(),
                    form.city(), form.currencyCode(), form.parentCompany(), updatedAt, updatedBy);
        }

        public PartnerCompanyForm form() {
            return new PartnerCompanyForm(code, name, alternateName, countryCode, city, currencyCode, parentCompany);
        }
    }

    public record Role(long partnerId, String kind, boolean disabled, String paymentTerm, String priceTerm,
                       String accountNumber, String bankName, String internationalCode, String taxNumber,
                       boolean hasImage, LocalDateTime updatedAt, String updatedBy) {
        static Role of(long id, PartnerRoleForm form, LocalDateTime updatedAt, String updatedBy) {
            return new Role(id, form.kind().name(), form.disabled(), form.paymentTerm(), form.priceTerm(),
                    form.accountNumber(), form.bankName(), form.internationalCode(), form.taxNumber(),
                    form.hasImage(), updatedAt, updatedBy);
        }

        public PartnerKind type() {
            return PartnerKind.valueOf(kind);
        }

        public PartnerRoleForm form(boolean disabled) {
            return new PartnerRoleForm(type(), disabled, paymentTerm, priceTerm, accountNumber,
                    bankName, internationalCode, taxNumber, hasImage);
        }
    }
}
