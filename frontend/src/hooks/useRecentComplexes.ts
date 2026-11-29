import { useCallback, useState } from 'react'

/** 최근 본 단지 한 곳. 이 브라우저에만 저장하고 서버로 보내지 않는다 */
export interface RecentComplex {
  id: number
  name: string
  address: string
}

const STORAGE_KEY = 'dongne.recentComplexes'
export const RECENT_LIMIT = 5

/** 저장소를 못 쓰는 환경(사생활 보호 모드 등)에서도 화면이 깨지지 않게 실패는 조용히 넘긴다 */
export function readRecent(): RecentComplex[] {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : []
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed
      .filter(
        (item): item is RecentComplex =>
          typeof item?.id === 'number' && typeof item?.name === 'string' && typeof item?.address === 'string',
      )
      .slice(0, RECENT_LIMIT)
  } catch {
    return []
  }
}

/** 맨 앞에 넣고, 같은 단지는 한 번만 남긴다 */
export function rememberRecent(complex: RecentComplex) {
  try {
    const next = [complex, ...readRecent().filter((item) => item.id !== complex.id)].slice(0, RECENT_LIMIT)
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(next))
  } catch {
    // 저장하지 못해도 리포트는 그대로 보여준다.
  }
}

export function useRecentComplexes() {
  const [items, setItems] = useState<RecentComplex[]>(readRecent)
  const clear = useCallback(() => {
    try {
      window.localStorage.removeItem(STORAGE_KEY)
    } catch {
      // 지우지 못해도 화면에서는 비운다.
    }
    setItems([])
  }, [])
  return { items, clear }
}
