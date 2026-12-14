import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface SeasonFields {
  code: string
  description: string
    disabled: boolean
}

export interface Season extends SeasonFields, BaseConfigRecord {}

export const seasonsApi = createBaseConfigApi<SeasonFields, Season, BaseConfigFilter>(
  '/api/base-config/seasons',
  undefined,
  true,
)
