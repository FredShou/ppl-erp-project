import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export type ZipperOptionType = 'BRAND' | 'MATERIAL' | 'SLIDER' | 'TEETH_COLOR'

export const zipperOptionTypeLabels: Record<ZipperOptionType, string> = {
  BRAND: '品牌',
  MATERIAL: '材质',
  SLIDER: '拉头',
  TEETH_COLOR: '拉齿颜色',
}

export interface ZipperOptionFields {
  optionType: ZipperOptionType
  value: string
  sortOrder: number
  remark: string
}

export interface ZipperOptionRecord extends BaseConfigRecord, ZipperOptionFields {}

export interface ZipperOptionFilter extends BaseConfigFilter {
  optionType?: ZipperOptionType
}

const endpoint = '/api/base-config/zippers'

export const zippersApi = {
  ...createBaseConfigApi<ZipperOptionFields, ZipperOptionRecord, ZipperOptionFilter>(
    endpoint,
    (query, filter) => {
      if (filter.optionType) query.set('optionType', filter.optionType)
    },
  ),
  reorder(optionType: ZipperOptionType, orderedIds: number[]) {
    return request<void>(`${endpoint}/reorder`, {
      method: 'PUT',
      body: JSON.stringify({ optionType, orderedIds }),
    })
  },
}
