import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface ExpenseTypeFields {
  code: string
  description: string
  account: string
}

export interface ExpenseType extends ExpenseTypeFields, BaseConfigRecord {}

export const expenseTypesApi = createBaseConfigApi<ExpenseTypeFields, ExpenseType, BaseConfigFilter>(
  '/api/base-config/expense-types',
)
