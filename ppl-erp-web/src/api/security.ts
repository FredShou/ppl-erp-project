import { request } from './http'

export interface Page<T> {
  records: T[]
  total: number
}

export interface UserSummary {
  id: number
  username: string
  displayName: string
  administrator: boolean
  superAdministrator: boolean
  locked: boolean
}

export interface UserProfile extends UserSummary {
  company: string
  department: string
  email: string
  phone: string
  webReports: boolean
  signature: string | null
}

export interface Membership {
  groupId?: number
  accessLevel: number
  defaultGroup: boolean
}

export interface UserDetails {
  profile: UserProfile
  roleIds: number[]
  groups: Membership[]
}

export type UserForm = Omit<UserProfile, 'id' | 'superAdministrator'> & {
  roleIds: number[]
  groups: Membership[]
}

export interface NamedEntry {
  id: number
  name: string
  description: string
  memberCount: number
  builtIn?: boolean
  salesGroupCodes?: string[]
}

export interface SalesGroupOption {
  id: number
  code: string
  description: string
  disabled: boolean
}

interface Member {
  id: number
  username: string
  displayName: string
}

export interface RoleDetails {
  name: string
  description: string
  permissions: string[]
  members: Member[]
  builtIn?: boolean
}

export interface GroupDetails {
  name: string
  description: string
  documentTypes: string[]
  salesGroupIds: number[]
  members: (Member & { accessLevel: number; defaultGroup: boolean })[]
}

export interface ModulePermission {
  key: string
  label: string
  read: string
  write: string
}

export interface LoginSession {
  id: string
  username: string
  ip?: string
  client?: string
  createdAt: string
  lastAccessAt: string
  current: boolean
  administrator: boolean
  superAdministrator: boolean
}

const root = '/api/security'

function save<T>(section: string, fields: unknown, id?: number) {
  return request<T>(id === undefined ? `${root}/${section}` : `${root}/${section}/${id}`, {
    method: id === undefined ? 'POST' : 'PUT',
    body: JSON.stringify(fields),
  })
}

export const securityApi = {
  users(keyword: string, page: number, signal: AbortSignal) {
    return request<Page<UserSummary>>(`${root}/users?${new URLSearchParams({ keyword, page: String(page) })}`, { signal })
  },
  user(id: number) {
    return request<UserDetails>(`${root}/users/${id}`)
  },
  saveUser(fields: UserForm, id?: number) {
    return save<number | null>('users', fields, id)
  },
  deleteUser(id: number) {
    return request<void>(`${root}/users/${id}`, { method: 'DELETE' })
  },
  resetUserPassword(id: number) {
    return request<void>(`${root}/users/${id}/reset-password`, { method: 'POST' })
  },
  entries(section: 'roles' | 'groups') {
    return request<NamedEntry[]>(`${root}/${section}`)
  },
  role(id: number) {
    return request<RoleDetails>(`${root}/roles/${id}`)
  },
  group(id: number) {
    return request<GroupDetails>(`${root}/groups/${id}`)
  },
  saveRole(fields: Omit<RoleDetails, 'members'>, id?: number) {
    return save<number>('roles', fields, id)
  },
  saveGroup(fields: Omit<GroupDetails, 'members'>, id?: number) {
    return save<number>('groups', fields, id)
  },
  deleteEntry(section: 'roles' | 'groups', id: number) {
    return request<void>(`${root}/${section}/${id}`, { method: 'DELETE' })
  },
  modules() {
    return request<ModulePermission[]>(`${root}/modules`)
  },
  salesGroups() {
    return request<SalesGroupOption[]>(`${root}/sales-groups`)
  },
  sessions(page: number) {
    return request<Page<LoginSession>>(`${root}/sessions?page=${page}`)
  },
  revokeSession(id: string) {
    return request<void>(`${root}/sessions/${id}`, { method: 'DELETE' })
  },
}
