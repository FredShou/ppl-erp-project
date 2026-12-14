import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export const partnerKinds = [
  { key: 'CUSTOMER', module: 'customers', label: '客户' },
  { key: 'SUPPLIER', module: 'suppliers', label: '供应商' },
  { key: 'AGENT', module: 'agents', label: '代理商' },
  { key: 'MANUFACTURER', module: 'manufacturers', label: '厂商' },
  { key: 'EXPORTER_IMPORTER', module: 'exporters-importers', label: '出口商 / 入口商' },
  { key: 'BANK', module: 'banks', label: '银行' },
] as const

export type PartnerKind = typeof partnerKinds[number]['key']

export function partnerKind(kind: PartnerKind) {
  return partnerKinds.find((option) => option.key === kind)!
}

export interface PartnerCompanyFields {
  code: string
  name: string
  alternateName: string
  countryCode: string
  city: string
  currencyCode: string
  parentCompany: string
}

export interface PartnerRoleFields {
  kind?: PartnerKind
  disabled: boolean
  paymentTerm: string
  priceTerm: string
  accountNumber: string
  bankName: string
  internationalCode: string
  taxNumber: string
  hasImage: boolean
}

interface RoleSummary {
  kind: PartnerKind
  disabled: boolean
}

export interface BusinessPartner extends Omit<PartnerCompanyFields, 'parentCompany'>, BaseConfigRecord {
  roles: RoleSummary[]
}

export interface PartnerRole extends PartnerRoleFields {
  kind: PartnerKind
  updatedAt: string
  updatedBy: string
}

export interface PartnerDetails {
  company: PartnerCompanyFields & { id: number; updatedAt: string; updatedBy: string }
  roles: PartnerRole[]
  canEditCompany: boolean
}

export interface PartnerFilter extends BaseConfigFilter {
  kind?: PartnerKind
}

interface CompanySave {
  company: PartnerCompanyFields
  role?: PartnerRoleFields
}

export interface PartnerImportResult {
  newCompanies: number
  newRoles: number
  skipped: number
  conflicts: string[]
}

const endpoint = '/api/base-config/business-partners'
const baseApi = createBaseConfigApi<CompanySave, BusinessPartner, PartnerFilter>(endpoint, (query, filter) => {
  if (filter.kind) query.set('kind', filter.kind)
})

export const businessPartnersApi = {
  ...baseApi,
  save(fields: CompanySave, id?: number) {
    if (id === undefined) return baseApi.save(fields)
    return request<void>(`${endpoint}/${id}`, { method: 'PUT', body: JSON.stringify(fields.company) })
  },
  detail(id: number) {
    return request<PartnerDetails>(`${endpoint}/${id}`)
  },
  saveRole(id: number, role: PartnerRoleFields, adding: boolean) {
    const path = `${endpoint}/${id}/roles`
    return request<void>(adding ? path : `${path}/${role.kind}`, {
      method: adding ? 'POST' : 'PUT', body: JSON.stringify(role),
    })
  },
  removeRole(id: number, kind: PartnerKind) {
    return request<void>(`${endpoint}/${id}/roles/${kind}`, { method: 'DELETE' })
  },
  importWorkbooks(files: File[]) {
    const body = new FormData()
    files.forEach((file) => body.append('files', file))
    return request<PartnerImportResult>(`${endpoint}/import`, { method: 'POST', body })
  },
}
