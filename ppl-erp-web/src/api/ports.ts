import { createBaseConfigApi } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface PortFields {
  code: string
  name: string
}

export interface PortRecord extends PortFields, BaseConfigRecord {}

export const portsApi = createBaseConfigApi<PortFields, PortRecord, BaseConfigFilter>(
  '/api/base-config/ports',
)
