import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface CustomerFields {
  code: string
  name: string
  alternateName: string
  countryCode: string
  city: string
  currencyCode: string
  parentCompany: string
  paymentTerm: string
  priceTerm: string
  disabled: boolean
}

export interface Customer extends CustomerFields, BaseConfigRecord {
  updatedBy: string
}

export const customersApi = createBaseConfigApi<CustomerFields, Customer, BaseConfigFilter>(
  '/api/base-config/customers',
)
