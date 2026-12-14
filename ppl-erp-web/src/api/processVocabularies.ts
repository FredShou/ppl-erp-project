import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface ProcessVocabularyFields {
  standardTimeId: number | null
  processType: string
  processGroup: string
  machineType: string
  fabricLevel: string
  processGrade: string
  gstMinutes: number
  tovValue: number | null
  unitPrice: number | null
}

export interface ProcessVocabulary extends BaseConfigRecord {
  standardTimeId: number | null
  processType: string
  processGroup: string
  description: string
  machineType: string
  fabricLevel: string
  processGrade: string
  gstMinutes: string
  tovValue: string | null
  unitPrice: string | null
}

export interface ProcessVocabularyDraft {
  standardTimeId: number | null
  processType: string
  processGroup: string
  machineType: string
  fabricLevel: string
  processGrade: string
  gstMinutes: string
  tovValue: string
  unitPrice: string
}

export interface ProcessVocabularyFilter extends BaseConfigFilter {
  sourcePage: string
  processGroup: string
  machineType: string
}

export interface ProcessVocabularySection {
  processType: string
  processGroup: string
}

export interface ProcessVocabularySource {
  id: number
  processName: string
  sourceFileName: string
  sheetName: string
  variantNo: number
  gstMinutes: string
}

export const vocabularyOptionLabels = {
  MACHINE_TYPE: '机器类型',
  FABRIC_LEVEL: '面料等级',
  PROCESS_GRADE: '工序等级',
}

export type VocabularyOptionCategory = keyof typeof vocabularyOptionLabels

export interface VocabularyOptionForm {
  category: VocabularyOptionCategory
  value: string
  note: string
}

export interface VocabularyOption extends VocabularyOptionForm {
  id: number
  disabled: boolean
}

const endpoint = '/api/base-config/process-vocabularies'
const crud = createBaseConfigApi<
  ProcessVocabularyFields, ProcessVocabulary, ProcessVocabularyFilter
>(endpoint, (query, filter) => {
  if (filter.sourcePage) query.set('sourcePage', filter.sourcePage)
  if (filter.processGroup) query.set('processGroup', filter.processGroup)
  if (filter.machineType) query.set('machineType', filter.machineType)
})

export const processVocabulariesApi = {
  ...crud,
  sections(signal: AbortSignal) {
    return request<ProcessVocabularySection[]>(`${endpoint}/sections`, { signal })
  },
  sources(keyword: string, signal: AbortSignal) {
    const query = new URLSearchParams({ keyword: keyword.trim().slice(0, 120) })
    return request<ProcessVocabularySource[]>(`${endpoint}/sources?${query}`, { signal })
  },
  options(signal: AbortSignal) {
    return request<VocabularyOption[]>(`${endpoint}/options`, { signal })
  },
  saveOption(form: VocabularyOptionForm, id?: number) {
    return request<void>(id === undefined ? `${endpoint}/options` : `${endpoint}/options/${id}`, {
      method: id === undefined ? 'POST' : 'PUT', body: JSON.stringify(form),
    })
  },
  setOptionDisabled(id: number, disabled: boolean) {
    return request<void>(`${endpoint}/options/${id}/status`, {
      method: 'PATCH', body: JSON.stringify({ disabled }),
    })
  },
  removeOption(id: number) {
    return request<void>(`${endpoint}/options/${id}`, { method: 'DELETE' })
  },
}
