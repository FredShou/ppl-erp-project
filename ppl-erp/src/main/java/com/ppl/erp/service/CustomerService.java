package com.ppl.erp.service;

import com.ppl.erp.dto.CustomerFilter;
import com.ppl.erp.dto.CustomerForm;
import com.ppl.erp.entity.Customer;
import com.ppl.erp.mapper.PartnerRepository;
import com.ppl.erp.mapper.PartnerRepository.Company;
import com.ppl.erp.mapper.PartnerRepository.Role;
import com.ppl.erp.security.PartnerAccess;
import com.ppl.erp.vo.CustomerPage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.ppl.erp.entity.PartnerKind.CUSTOMER;
import static com.ppl.erp.service.BaseConfigText.CSV_DATE_FORMAT;
import static com.ppl.erp.service.BaseConfigText.csvCell;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final BusinessPartnerService partners;
    private final PartnerRepository repository;

    @Transactional(readOnly = true)
    public CustomerPage list(CustomerFilter filter, int page, int size, PartnerAccess access) {
        var result = partners.find(filter(filter), page, size, access);
        return new CustomerPage(result.companies().stream().map(company -> customer(company, result)).toList(),
                result.total());
    }

    public void create(CustomerForm form, String updatedBy, PartnerAccess access) {
        partners.create(form.company(), form.role(), updatedBy, access);
    }

    @Transactional
    public void update(long id, CustomerForm form, String updatedBy, PartnerAccess access) {
        partners.lockRole(id, CUSTOMER, access);
        Company company = partners.lockCompany(id);
        if (!company.form().equals(form.company())) {
            partners.updateSharedFields(id, form.company(), repository.lockRoles(id), updatedBy, access);
        }
        repository.updateRole(id, form.role(), updatedBy);
    }

    @Transactional
    public void setDisabled(long id, boolean disabled, String updatedBy, PartnerAccess access) {
        Role role = partners.lockRole(id, CUSTOMER, access);
        repository.updateRole(id, role.form(disabled), updatedBy);
    }

    public void delete(long id, PartnerAccess access) {
        partners.deleteRole(id, CUSTOMER, access);
    }

    @Transactional(readOnly = true)
    public String export(CustomerFilter filter, PartnerAccess access) {
        StringBuilder csv = new StringBuilder("\uFEFF代码,名称,名称(2),国家,城市,货币,总公司,付款期限,价格条款,禁止,最后修改日期,最后修改人\r\n");
        var result = partners.find(filter(filter), 1, null, access);
        for (Company company : result.companies()) {
            Customer row = customer(company, result);
            csv.append(csvCell(row.getCode())).append(',')
                    .append(csvCell(row.getName())).append(',')
                    .append(csvCell(row.getAlternateName())).append(',')
                    .append(csvCell(row.getCountryCode())).append(',')
                    .append(csvCell(row.getCity())).append(',')
                    .append(csvCell(row.getCurrencyCode())).append(',')
                    .append(csvCell(row.getParentCompany())).append(',')
                    .append(csvCell(row.getPaymentTerm())).append(',')
                    .append(csvCell(row.getPriceTerm())).append(',')
                    .append(row.getDisabled() ? "是" : "否").append(',')
                    .append(row.getUpdatedAt().format(CSV_DATE_FORMAT)).append(',')
                    .append(csvCell(row.getUpdatedBy())).append("\r\n");
        }
        return csv.toString();
    }

    private static BusinessPartnerService.Filter filter(CustomerFilter filter) {
        return new BusinessPartnerService.Filter(filter.keyword(), CUSTOMER, filter.disabled());
    }

    private static Customer customer(Company company, BusinessPartnerService.Result result) {
        Role role = result.roles().get(company.id()).stream().filter(item -> item.type() == CUSTOMER).findFirst()
                .orElseThrow();
        boolean roleUpdatedLater = !role.updatedAt().isBefore(company.updatedAt());
        Customer row = new Customer();
        row.setId(company.id());
        row.setCode(company.code());
        row.setName(company.name());
        row.setAlternateName(company.alternateName());
        row.setCountryCode(company.countryCode());
        row.setCity(company.city());
        row.setCurrencyCode(company.currencyCode());
        row.setParentCompany(company.parentCompany());
        row.setPaymentTerm(role.paymentTerm());
        row.setPriceTerm(role.priceTerm());
        row.setDisabled(role.disabled());
        row.setUpdatedBy(roleUpdatedLater ? role.updatedBy() : company.updatedBy());
        row.setUpdatedAt(roleUpdatedLater ? role.updatedAt() : company.updatedAt());
        return row;
    }
}
