import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface GarmentTypeFields {
  code: string
  description: string
  defaultSmv: string
  disabled: boolean
}

export interface GarmentType extends GarmentTypeFields, BaseConfigRecord {}

export const garmentTypesApi = createBaseConfigApi<GarmentTypeFields, GarmentType, BaseConfigFilter>(
  '/api/base-config/garment-types',
  undefined,
  true,
)
