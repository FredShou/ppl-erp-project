import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export type RemarkTypeCategory = 'PRDT INST' | 'SYSTEM'

export const remarkTypeCategoryOptions: { value: RemarkTypeCategory; label: string; groupLabel: string }[] = [
  { value: 'SYSTEM', label: 'SYSTEM（系统定义）', groupLabel: '系统定义' },
  { value: 'PRDT INST', label: 'PRDT INST（生产指令）', groupLabel: '生产指令' },
]

export function formatRemarkCategoryLabel(category: string) {
  if (category === 'SYSTEM') return '系统定义'
  if (category === 'PRDT INST') return '生产指令'
  return category
}

export interface RemarkTypeFields {
  category: RemarkTypeCategory
  code: string
  description: string
}

export interface RemarkType extends RemarkTypeFields, BaseConfigRecord {}

export interface RemarkTypeFilter extends BaseConfigFilter {
  category?: RemarkTypeCategory
}

export const remarkTypesApi = createBaseConfigApi<RemarkTypeFields, RemarkType, RemarkTypeFilter>(
  '/api/base-config/remark-types',
  (query, filter) => {
    if (filter.category) query.set('category', filter.category)
  },
)
