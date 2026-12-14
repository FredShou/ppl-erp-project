import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface StyleProcessSheetFields {
  orderNumber: string; styleDescription: string; customer: string; styleNumber: string; analysisDate: string; analyst: string; gstMinutes: number; imageUrl: string; processNo: number; videoCode: string; processDescription: string; machineType: string; fabricType: string; processGrade: string; basicTime: number; gstTimeMinutes: number; videoTimeMinutes: number; speedFactor: number; finalTime: number
}
export interface StyleProcessSheet extends Omit<StyleProcessSheetFields, 'gstMinutes'|'basicTime'|'gstTimeMinutes'|'videoTimeMinutes'|'speedFactor'|'finalTime'>, BaseConfigRecord { gstMinutes: string; basicTime: string; gstTimeMinutes: string; videoTimeMinutes: string; speedFactor: string; finalTime: string }
export interface StyleProcessSheetFilter extends BaseConfigFilter { orderNumber: string; styleNumber: string }
export const styleProcessSheetsApi = createBaseConfigApi<StyleProcessSheetFields, StyleProcessSheet, StyleProcessSheetFilter>('/api/base-config/style-process-sheets', (query, filter) => { if (filter.orderNumber) query.set('orderNumber', filter.orderNumber); if (filter.styleNumber) query.set('styleNumber', filter.styleNumber) })
