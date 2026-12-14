package com.ppl.erp.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Customer {

    private Long id;
    private String code;
    private String name;
    private String alternateName;
    private String countryCode;
    private String city;
    private String currencyCode;
    private String parentCompany;
    private String paymentTerm;
    private String priceTerm;
    private Boolean disabled;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
