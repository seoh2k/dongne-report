import { useEffect, useState } from 'react'

import { getCoverage } from '../api/coverage'

/**
 * 지원 지역 안내 문구. 예: "현재 군포시 아파트만 지원해요".
 * 수집한 지역이 바뀌면 서버가 알려 주므로 화면 코드를 고치지 않아도 된다(결정 010).
 * 한 번 받은 값은 화면을 오가도 다시 묻지 않는다. 아직 모르거나 실패하면 null이고, 그때는 안내를 숨긴다.
 */
let cached: Promise<string | null> | null = null

function loadNotice(): Promise<string | null> {
  if (!cached) {
    cached = getCoverage()
      .then((coverage) => (coverage.label ? `현재 ${coverage.label} 아파트만 지원해요` : null))
      .catch(() => {
        // 실패하면 다음 화면에서 다시 묻는다.
        cached = null
        return null
      })
  }
  return cached
}

export function useCoverageNotice(): string | null {
  const [notice, setNotice] = useState<string | null>(null)
  useEffect(() => {
    let active = true
    void loadNotice().then((text) => {
      if (active) {
        setNotice(text)
      }
    })
    return () => {
      active = false
    }
  }, [])
  return notice
}

/** 테스트마다 서버 응답을 다시 받게 기억한 값을 비운다 */
export function resetCoverageCache() {
  cached = null
}
