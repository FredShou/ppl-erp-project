import { shallowRef } from 'vue'
import { ApiError, clearCsrf, request } from './api/http'

interface Identity {
  id: number
  username: string
  displayName: string
  passwordChangeRequired: boolean
  permissions: string[]
}

export const identity = shallowRef<Identity | null>(null)
export const sessionNotice = shallowRef('')

export function clearIdentity() {
  clearCsrf()
  identity.value = null
}

export function endInvalidSession(error: ApiError) {
  if (error.code === 4011 || error.code === 4012) {
    sessionNotice.value = error.message
  }
  clearIdentity()
}

export async function refreshIdentity() {
  try {
    identity.value = await request<Identity>('/api/auth/me', {}, false)
  } catch (error) {
    if (!(error instanceof ApiError && error.status === 401)) throw error
    endInvalidSession(error)
  }
  return identity.value
}

export async function login(username: string, password: string) {
  await request<void>('/api/auth/login', {
    method: 'POST',
    body: new URLSearchParams({ username, password }),
  }, false)
  clearCsrf()
  if (!await refreshIdentity()) throw new Error('登录会话建立失败，请重试')
  sessionNotice.value = ''
}

export async function logout() {
  try {
    await request<void>('/api/auth/logout', { method: 'POST' }, false)
  } catch (error) {
    if (!(error instanceof ApiError && error.status === 401)) throw error
  }
  clearIdentity()
}

export async function changePassword(newPassword: string, currentPassword?: string) {
  await request<void>('/api/auth/password', {
    method: 'POST',
    body: JSON.stringify({ currentPassword, newPassword }),
  })
  clearCsrf()
}

export function canAdmin() {
  return identity.value?.permissions.includes('SYSTEM_ADMIN') ?? false
}

export function canSuperAdmin() {
  return identity.value?.permissions.includes('SUPER_ADMIN') ?? false
}

export function canWrite(module: string) {
  return canAdmin() || identity.value?.permissions.includes(`${module}:write`) || false
}

export function canRead(module: string) {
  return canWrite(module) || identity.value?.permissions.includes(`${module}:read`) || false
}
