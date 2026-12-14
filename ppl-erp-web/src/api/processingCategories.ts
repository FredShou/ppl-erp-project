import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface ProcessingCategoryFields {
  code: string
  description: string
  systemDefined: boolean
  specialProcess: boolean
}

export interface ProcessingCategory extends ProcessingCategoryFields, BaseConfigRecord {}

export const processingCategoriesApi = createBaseConfigApi<ProcessingCategoryFields, ProcessingCategory, BaseConfigFilter>(
  '/api/base-config/processing-categories',
)
