import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface PriceTermFields {
  description: string
}

export interface PriceTerm extends PriceTermFields, BaseConfigRecord {}

export const priceTermsApi = createBaseConfigApi<PriceTermFields, PriceTerm, BaseConfigFilter>(
  '/api/base-config/price-terms',
)
