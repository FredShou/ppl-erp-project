import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface CurrencyFields {
  code: string
  name: string
  hasCent: boolean
  exchangeRate: string
  exchangeDate: string
}

export interface Currency extends CurrencyFields, BaseConfigRecord {}

export const currenciesApi = createBaseConfigApi<CurrencyFields, Currency, BaseConfigFilter>(
  '/api/base-config/currencies',
)
