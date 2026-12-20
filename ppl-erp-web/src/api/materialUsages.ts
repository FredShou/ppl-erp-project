import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface MaterialUsageFields {
  name: string
}

export interface MaterialUsageRecord extends MaterialUsageFields, BaseConfigRecord {}

export const materialUsagesApi = createBaseConfigApi<MaterialUsageFields, MaterialUsageRecord, BaseConfigFilter>(
  '/api/base-config/material-usages',
)
