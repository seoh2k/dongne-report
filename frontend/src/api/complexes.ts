import { getJson } from './http'

export interface ComplexSearchResult {
  id: number
  name: string
  dongName: string
  roadAddress: string | null
  buildYear: number | null
}

export const SEARCH_LIMIT = 10

export function searchComplexes(query: string, signal?: AbortSignal) {
  const params = new URLSearchParams({ query, limit: String(SEARCH_LIMIT) })
  return getJson<ComplexSearchResult[]>(`/api/complexes?${params}`, signal)
}
