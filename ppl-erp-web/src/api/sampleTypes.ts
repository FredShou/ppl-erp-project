import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface SampleTypeFields {
  code: string
  description: string
}

export interface SampleTypeRecord extends SampleTypeFields, BaseConfigRecord {}

export const sampleTypesApi = createBaseConfigApi<SampleTypeFields, SampleTypeRecord, BaseConfigFilter>(
  '/api/base-config/sample-types',
)
