import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface ShippingMethodFields {
  description: string
}

export interface ShippingMethod extends ShippingMethodFields, BaseConfigRecord {}

export const shippingMethodsApi = createBaseConfigApi<ShippingMethodFields, ShippingMethod, BaseConfigFilter>(
  '/api/base-config/shipping-methods',
)
