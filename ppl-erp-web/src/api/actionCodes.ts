import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface ActionCodeFields {
  category: string; actionGroup: string; sourceSequence: number | null; description: string; shortName: string
  code: string; tmu: number | null; minutes: number | null; motionElements: string; applicationScope: string
}
export interface ActionCode extends BaseConfigRecord {
  category: string; actionGroup: string; sourceSequence: number | null; description: string; shortName: string
  code: string; tmu: string | null; minutes: string | null; motionElements: string; applicationScope: string
}
export interface ActionCodeDraft {
  category: string; actionGroup: string; sourceSequence: string; description: string; shortName: string
  code: string; tmu: string; minutes: string; motionElements: string; applicationScope: string
}
export interface ActionCodeFilter extends BaseConfigFilter { category: string }

export const actionCodesApi = createBaseConfigApi<ActionCodeFields, ActionCode, ActionCodeFilter>(
  '/api/base-config/action-codes', (query, filter) => {
    if (filter.category) query.set('category', filter.category)
  },
)
