import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface CountryRegionFields {
  code: string
  name: string
  region: string
  countryCode: string
}

export interface CountryRegion extends CountryRegionFields, BaseConfigRecord {}

export interface CountryRegionFilter extends BaseConfigFilter {
  region: string
}

export const countryRegionsApi = createBaseConfigApi<CountryRegionFields, CountryRegion, CountryRegionFilter>(
  '/api/base-config/country-regions',
  (query, filter) => {
    if (filter.region) query.set('region', filter.region)
  },
)
