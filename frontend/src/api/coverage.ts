import { getJson } from './http'

/** 지금 리포트를 볼 수 있는 지역(결정 010) */
export interface Coverage {
  /** 안내에 넣을 짧은 이름. 예: "군포시", "서울, 경기", "수도권". 수집한 지역이 없으면 null */
  label: string | null
  /** 수집한 시군구의 주소 이름. 예: ["경기도 군포시"] */
  regions: string[]
}

export function getCoverage(signal?: AbortSignal) {
  return getJson<Coverage>('/api/coverage', signal)
}
