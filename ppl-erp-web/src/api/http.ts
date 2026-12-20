interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

interface CsrfToken {
  headerName: string
  token: string
}

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code = status,
    readonly data?: unknown,
  ) {
    super(message)
  }
}

let csrfRequest: Promise<CsrfToken> | undefined
let onUnauthorized: (error: ApiError) => void = () => {}

export function handleUnauthorized(handler: (error: ApiError) => void) {
  onUnauthorized = handler
}

export function clearCsrf() {
  csrfRequest = undefined
}

async function readResponse<T>(response: Response): Promise<ApiResponse<T> | null> {
  if (!response.headers.get('content-type')?.includes('application/json')) return null
  return response.json()
}

export async function checkResponse<T>(response: Response, notifyUnauthorized = true): Promise<T> {
  if (response.status === 204) return undefined as T
  const result = await readResponse<T>(response)
  if (!response.ok || result?.code !== 0) {
    const error = new ApiError(
      result?.message || '接口暂不可用，请稍后重试',
      response.status,
      result?.code,
      result?.data,
    )
    if (response.status === 401 && notifyUnauthorized) onUnauthorized(error)
    throw error
  }
  return result.data
}

function csrfToken() {
  csrfRequest ??= fetch('/api/auth/csrf').then((response) => checkResponse<CsrfToken>(response)).catch((error) => {
    clearCsrf()
    throw error
  })
  return csrfRequest
}

export async function request<T>(url: string, options: RequestInit = {}, notifyUnauthorized = true): Promise<T> {
  const method = options.method?.toUpperCase() ?? 'GET'
  const mutating = !['GET', 'HEAD', 'OPTIONS'].includes(method)
  const headers = new Headers(options.headers)
  if (typeof options.body === 'string' && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  async function send() {
    if (mutating) {
      const csrf = await csrfToken()
      headers.set(csrf.headerName, csrf.token)
    }
    return checkResponse<T>(await fetch(url, { ...options, headers }), notifyUnauthorized)
  }

  try {
    return await send()
  } catch (error) {
    if (mutating && error instanceof ApiError && error.code === 419) {
      clearCsrf()
      return send()
    }
    throw error
  }
}
