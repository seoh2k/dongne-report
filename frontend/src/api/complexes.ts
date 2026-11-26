import { getJson } from './http'

export interface ComplexSearchResult {
  id: number
  name: string
  dongName: string
  roadAddress: string | null
  buildYear: number | null
}

/** 리포트 맨 위의 단지 기본 정보. 값이 없으면 null이고, 화면은 그 칸을 숨긴다. */
export interface ComplexDetail {
  id: number
  name: string
  roadAddress: string
  buildYear: number | null
  householdCount: number | null
  location: { lat: number; lng: number } | null
}

export interface AreaGroupCount {
  areaGroup: number
  count: number
}

export interface Trade {
  /** YYYY-MM-DD */
  dealDate: string
  amountManwon: number
  exclusiveArea: number
  floor: number | null
}

/** 리포트의 실거래 항목. 해제된 거래는 서버에서 이미 뺐다. */
export interface TradeReport {
  /** 이 지역을 아직 수집하지 않았으면 null */
  period: { from: string; to: string } | null
  areaGroups: AreaGroupCount[]
  selectedAreaGroup: number | null
  priceRange: { minManwon: number; maxManwon: number } | null
  trades: Trade[]
  baseDate: string | null
}

export const SEARCH_LIMIT = 10

export function searchComplexes(query: string, signal?: AbortSignal) {
  const params = new URLSearchParams({ query, limit: String(SEARCH_LIMIT) })
  return getJson<ComplexSearchResult[]>(`/api/complexes?${params}`, signal)
}

export function getComplex(id: number, signal?: AbortSignal) {
  return getJson<ComplexDetail>(`/api/complexes/${id}`, signal)
}

/** areaGroup을 빼면 서버가 거래가 가장 많은 면적을 고른다. */
export function getTrades(id: number, areaGroup: number | null, signal?: AbortSignal) {
  const query = areaGroup === null ? '' : `?${new URLSearchParams({ areaGroup: String(areaGroup) })}`
  return getJson<TradeReport>(`/api/complexes/${id}/trades${query}`, signal)
}
