import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface SalesGroupFields {
  code: string
  description: string
}

export interface SalesGroupRecord extends SalesGroupFields, BaseConfigRecord {}

export const salesGroupsApi = createBaseConfigApi<SalesGroupFields, SalesGroupRecord, BaseConfigFilter>(
  '/api/base-config/sales-groups',
)
