import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export const unitTypeLabels = {
  QTY: '数量',
  LENGTH: '长度',
  AREA: '面积',
  VOLUME: '体积',
  WEIGHT: '重量',
} as const

export type MeasurementUnitType = keyof typeof unitTypeLabels

export interface MeasurementUnitFields {
  code: string
  name: string
  unitType?: MeasurementUnitType
  baseUnit: boolean
  ratio: string
  minorUnitId: number | null
  displayFormat: boolean
}

export interface MeasurementUnit extends MeasurementUnitFields, BaseConfigRecord {
  unitType: MeasurementUnitType
  minorUnitCode: string
}

export interface MeasurementUnitFilter extends BaseConfigFilter {
  unitType?: MeasurementUnitType
}

export type MeasurementUnitOption = Pick<MeasurementUnit, 'id' | 'code' | 'name' | 'disabled'>

const endpoint = '/api/base-config/measurement-units'

export const measurementUnitsApi = {
  ...createBaseConfigApi<MeasurementUnitFields, MeasurementUnit, MeasurementUnitFilter>(
    endpoint,
    (query, filter) => {
      if (filter.unitType) query.set('unitType', filter.unitType)
    },
  ),
  options(unitType: MeasurementUnitType, signal: AbortSignal) {
    return request<MeasurementUnitOption[]>(`${endpoint}/options?unitType=${unitType}`, { signal })
  },
}
