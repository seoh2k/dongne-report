/** 백엔드 오류 응답(RFC 9457 ProblemDetail)의 내용을 담는 오류 */
export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

const FALLBACK_MESSAGE = '잠시 후 다시 시도해 주세요.'

/**
 * JSON을 요청하고, 실패하면 ApiError를 던진다.
 * 400번대 오류는 서버가 보낸 detail 문구를 그대로 쓰고, 그 밖의 오류는 일반 문구로 바꾼다.
 */
export async function getJson<T>(url: string, signal?: AbortSignal): Promise<T> {
  let response: Response
  try {
    response = await fetch(url, { headers: { Accept: 'application/json' }, signal })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error
    }
    throw new ApiError(0, FALLBACK_MESSAGE)
  }

  if (response.ok) {
    return (await response.json()) as T
  }

  let detail: string | undefined
  try {
    const body = (await response.json()) as { detail?: unknown }
    detail = typeof body.detail === 'string' ? body.detail : undefined
  } catch {
    detail = undefined
  }
  const isClientError = response.status >= 400 && response.status < 500
  throw new ApiError(response.status, isClientError && detail ? detail : FALLBACK_MESSAGE)
}
