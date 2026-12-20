/**
 * The only place that knows how to talk to the backend.
 * Feature api/ files call these helpers; pages never call fetch directly.
 */

const BASE = '/api/v1'

/** Error from the API, carrying the RFC 7807 problem details the backend sends. */
export class ApiError extends Error {
  readonly status: number
  readonly title: string

  constructor(status: number, title: string, detail: string) {
    super(detail || title)
    this.status = status
    this.title = title
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await fetch(BASE + path, {
    method,
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (!response.ok) {
    let title = response.statusText
    let detail = ''
    try {
      const problem = await response.json()
      title = problem.title ?? title
      detail = problem.detail ?? ''
    } catch {
      // not JSON: keep the status text
    }
    throw new ApiError(response.status, title, detail)
  }

  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

export const http = {
  get: <T>(path: string) => request<T>('GET', path),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body ?? {}),
  patch: <T>(path: string, body: unknown) => request<T>('PATCH', path, body),
}
