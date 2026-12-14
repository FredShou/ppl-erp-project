import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface PaymentMethodFields {
  description: string
  letterOfCredit: boolean
  paymentDays: number
}

export interface PaymentMethod extends PaymentMethodFields, BaseConfigRecord {}

export const paymentMethodsApi = createBaseConfigApi<PaymentMethodFields, PaymentMethod, BaseConfigFilter>(
  '/api/base-config/payment-methods',
)
