import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface WarehouseFields {
  code: string
  name: string
  factory: string
  city: string
  warehouseManaged: boolean
}

export interface Warehouse extends WarehouseFields, BaseConfigRecord {}

export const warehousesApi = createBaseConfigApi<WarehouseFields, Warehouse, BaseConfigFilter>(
  '/api/base-config/warehouses',
)
