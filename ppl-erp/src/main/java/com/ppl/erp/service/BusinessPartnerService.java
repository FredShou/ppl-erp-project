package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.PartnerCompanyForm;
import com.ppl.erp.dto.PartnerRoleForm;
import com.ppl.erp.entity.PartnerKind;
import com.ppl.erp.mapper.PartnerRepository;
import com.ppl.erp.mapper.PartnerRepository.Company;
import com.ppl.erp.mapper.PartnerRepository.Role;
import com.ppl.erp.mapper.PartnerRepository.Search;
import com.ppl.erp.security.PartnerAccess;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.contains;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class BusinessPartnerService {

    private final PartnerRepository repository;

    @Transactional(readOnly = true)
    public PartnerPage list(Filter filter, int page, int size, PartnerAccess access) {
        var result = find(filter, page, size, access);
        return new PartnerPage(result.companies().stream().map(company -> {
            var roles = result.roles().getOrDefault(company.id(), List.of());
            return new PartnerItem(company.id(), company.code(), company.name(), company.alternateName(),
                    company.countryCode(), company.city(), company.currencyCode(), company.updatedAt(),
                    roles.stream().allMatch(Role::disabled),
                    roles.stream().map(role -> new RoleItem(role.type(), role.disabled())).toList());
        }).toList(), result.total());
    }

    @Transactional(readOnly = true)
    public Details detail(long id, PartnerAccess access) {
        Company company = repository.find(id, false).orElseThrow(BusinessPartnerService::missing);
        var allRoles = repository.roles(List.of(id), List.of(PartnerKind.values()));
        var roles = allRoles.stream()
                .filter(role -> role.type() != PartnerKind.BANK && access.canRead(role.type()))
                .toList();
        if (roles.isEmpty()) throw missing();
        return new Details(company, roles, canEditCompany(allRoles, access));
    }

    @Transactional(readOnly = true)
    public String export(Filter filter, PartnerAccess access) {
        var result = find(filter, 1, null, access);
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,名称(2),国家,城市,货币,总公司,身份,禁止,付款期限,价格条款,账号,开户行,国际代码,税号,图片,最后修改日期,最后修改人\r\n");
        for (Company company : result.companies()) {
            for (Role role : result.roles().getOrDefault(company.id(), List.of())) {
                if (filter.kind() != null && role.type() != filter.kind()) continue;
                if (filter.disabled() != null && role.disabled() != filter.disabled()) continue;
                csv.append(csvCell(company.code())).append(',')
                        .append(csvCell(company.name())).append(',')
                        .append(csvCell(company.alternateName())).append(',')
                        .append(csvCell(company.countryCode())).append(',')
                        .append(csvCell(company.city())).append(',')
                        .append(csvCell(company.currencyCode())).append(',')
                        .append(csvCell(company.parentCompany())).append(',')
                        .append(csvCell(role.type().label())).append(',')
                        .append(role.disabled() ? "是" : "否").append(',')
                        .append(csvCell(role.paymentTerm())).append(',')
                        .append(csvCell(role.priceTerm())).append(',')
                        .append(csvCell(role.accountNumber())).append(',')
                        .append(csvCell(role.bankName())).append(',')
                        .append(csvCell(role.internationalCode())).append(',')
                        .append(csvCell(role.taxNumber())).append(',')
                        .append(role.type() == PartnerKind.EXPORTER_IMPORTER ? (role.hasImage() ? "是" : "否") : "").append(',')
                        .append(role.updatedAt().format(CSV_DATE_FORMAT)).append(',')
                        .append(csvCell(role.updatedBy())).append("\r\n");
            }
        }
        return csv.toString();
    }

    @Transactional
    public void create(PartnerCompanyForm company, PartnerRoleForm role, String user, PartnerAccess access) {
        access.requireWrite(role.kind());
        try {
            long id = repository.insertCompany(company, null, user);
            repository.insertRole(id, role, null, user);
        } catch (DuplicateKeyException ex) {
            throw new BizException("单位代码已存在，请查找该单位并添加身份");
        }
    }

    @Transactional
    public void updateCompany(long id, PartnerCompanyForm form, String user, PartnerAccess access) {
        lockCompany(id);
        var roles = repository.lockRoles(id);
        requireVisible(roles, access);
        updateSharedFields(id, form, roles, user, access);
    }

    @Transactional
    public void addRole(long id, PartnerRoleForm form, String user, PartnerAccess access) {
        access.requireWrite(form.kind());
        lockCompany(id);
        var roles = repository.lockRoles(id);
        requireVisible(roles, access);
        if (roles.stream().anyMatch(role -> role.type() == form.kind())) {
            throw new BizException("该单位已拥有此身份");
        }
        repository.insertRole(id, form, null, user);
    }

    @Transactional
    public void updateRole(long id, PartnerRoleForm form, String user, PartnerAccess access) {
        lockRole(id, form.kind(), access);
        repository.updateRole(id, form, user);
    }

    @Transactional
    public void deleteRole(long id, PartnerKind kind, PartnerAccess access) {
        lockRole(id, kind, access);
        repository.deleteRole(id, kind);
    }

    @Transactional
    public ImportResult importRows(List<ImportRow> rows, PartnerAccess access) {
        rows.stream().map(row -> row.role().kind()).distinct().forEach(access::requireWrite);
        int newCompanies = 0;
        int newRoles = 0;
        int skipped = 0;
        List<String> conflicts = new ArrayList<>();
        // Lock companies in a stable order across imports.
        try {
            for (ImportRow row : rows.stream().sorted(Comparator.comparing(row -> row.company().code())).toList()) {
                var existing = repository.lockByCode(row.company().code());
                long id;
                if (existing.isEmpty()) {
                    id = repository.insertCompany(row.company(), row.updatedAt(), row.updatedBy());
                    newCompanies++;
                } else {
                    Company company = existing.get();
                    id = company.id();
                    if (repository.lockRoles(id).stream().anyMatch(role -> role.type() == row.role().kind())) {
                        skipped++;
                        continue;
                    }
                    if (!company.name().equalsIgnoreCase(row.company().name())) {
                        conflicts.add(row.source());
                        continue;
                    }
                }
                repository.insertRole(id, row.role(), row.updatedAt(), row.updatedBy());
                newRoles++;
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException("导入时单位资料发生变化，请重新导入");
        }
        return new ImportResult(newCompanies, newRoles, skipped, conflicts);
    }

    Result find(Filter filter, int page, Integer size, PartnerAccess access) {
        List<PartnerKind> readable = access.readableKinds().stream()
                .filter(kind -> kind != PartnerKind.BANK)
                .toList();
        List<PartnerKind> matching = filter.kind() == null ? readable : List.of(filter.kind());
        if (!readable.containsAll(matching)) throw new AccessDeniedException("无权查看此身份");
        if (matching.isEmpty()) return new Result(List.of(), Map.of(), 0);
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        Search search = new Search(keyword.isEmpty() ? "" : contains(keyword),
                matching.stream().map(PartnerKind::name).toList(), filter.disabled());
        var companies = repository.search(search, size, size == null ? 0 : (page - 1L) * size);
        var roles = repository.roles(companies.stream().map(Company::id).toList(), readable)
                .stream().collect(Collectors.groupingBy(Role::partnerId));
        return new Result(companies, roles, size == null ? companies.size() : repository.count(search));
    }

    Company lockCompany(long id) {
        return repository.find(id, true).orElseThrow(BusinessPartnerService::missing);
    }

    Role lockRole(long id, PartnerKind kind, PartnerAccess access) {
        access.requireWrite(kind);
        lockCompany(id);
        return repository.lockRoles(id).stream().filter(role -> role.type() == kind)
                .findFirst().orElseThrow(BusinessPartnerService::missing);
    }

    void updateSharedFields(long id, PartnerCompanyForm form, List<Role> roles, String user, PartnerAccess access) {
        if (!canEditCompany(roles, access)) {
            throw new AccessDeniedException("修改基本资料需要该单位所有身份的维护权限");
        }
        try {
            repository.updateCompany(id, form, user);
        } catch (DuplicateKeyException ex) {
            throw new BizException("单位代码已存在");
        }
    }

    private static boolean canEditCompany(List<Role> roles, PartnerAccess access) {
        return !roles.isEmpty() && roles.stream().allMatch(role -> access.canWrite(role.type()));
    }

    private static void requireVisible(List<Role> roles, PartnerAccess access) {
        if (roles.stream().noneMatch(role -> access.canRead(role.type()))) throw missing();
    }

    private static BizException missing() {
        return new BizException("该记录已不存在或不可访问，请刷新列表");
    }

    public record Filter(@Size(max = 120) String keyword, PartnerKind kind, Boolean disabled) {
    }

    record Result(List<Company> companies, Map<Long, List<Role>> roles, long total) {
    }

    public record PartnerPage(List<PartnerItem> records, long total) {
    }

    public record PartnerItem(long id, String code, String name, String alternateName, String countryCode,
                              String city, String currencyCode, LocalDateTime updatedAt, boolean disabled,
                              List<RoleItem> roles) {
    }

    public record RoleItem(PartnerKind kind, boolean disabled) {
    }

    public record Details(Company company, List<Role> roles, boolean canEditCompany) {
    }

    public record ImportRow(PartnerCompanyForm company, PartnerRoleForm role, LocalDateTime updatedAt,
                            String updatedBy, String source) {
    }

    public record ImportResult(int newCompanies, int newRoles, int skipped, List<String> conflicts) {
    }
}
