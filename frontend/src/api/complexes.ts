import { getJson } from './http'

export interface ComplexSearchResult {
  id: number
  name: string
  /** 짧은 시군구 이름. 예: "송파구", "수원시". 모르는 지역이면 null */
  regionName: string | null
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
  /** 공동주택관리정보시스템(K-apt) 단지 정보. 연결되지 않은 단지는 null이다(결정 011) */
  info: ComplexInfo | null
  location: { lat: number; lng: number } | null
}

/** 값이 없으면 각 항목이 null이다. 날짜는 "2026-12-02" 형식이다 */
export interface ComplexInfo {
  householdCount: number | null
  buildingCount: number | null
  topFloor: number | null
  approvalDate: string | null
  heating: string | null
  hallType: string | null
  /** 지상과 지하 주차대수의 합 */
  parkingCount: number | null
  /** 정보를 받은 날 */
  baseDate: string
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

/** 지도에 찍을 단지 하나. id는 단지 묶음 id다 */
export interface ComplexPoint {
  id: number
  name: string
  lat: number
  lng: number
}

/** 지도에 보이는 범위. 남서쪽과 북동쪽 꼭짓점 */
export interface MapBounds {
  swLat: number
  swLng: number
  neLat: number
  neLng: number
}

/** 지도를 축소했을 때 가까운 단지를 묶은 숫자 하나 */
export interface ComplexCluster {
  count: number
  lat: number
  lng: number
}

/** 지도 범위 조회 결과. 범위 안 단지가 많으면 clusters로 묶여 온다(결정 009) */
export interface ComplexMapItems {
  complexes: ComplexPoint[]
  clusters: ComplexCluster[]
}

export function getMapItems(bounds: MapBounds, signal?: AbortSignal) {
  const params = new URLSearchParams({
    swLat: String(bounds.swLat),
    swLng: String(bounds.swLng),
    neLat: String(bounds.neLat),
    neLng: String(bounds.neLng),
  })
  return getJson<ComplexMapItems>(`/api/complexes/locations?${params}`, signal)
}

/** 첫 화면의 "최근 3개월 거래가 많은 단지" 한 줄 */
export interface PopularComplex {
  id: number
  name: string
  dongName: string
  roadAddress: string | null
  buildYear: number | null
  tradeCount: number
}

export function getPopularComplexes(signal?: AbortSignal) {
  return getJson<PopularComplex[]>('/api/complexes/popular?limit=5', signal)
}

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

export interface NearbySchool {
  name: string
  /** 단지 대표 좌표에서 잰 직선거리(미터) */
  distanceM: number
  lat: number
  lng: number
}

/** 리포트의 가까운 학교 항목. 배정 학교가 아니다. */
export interface SchoolReport {
  /** 단지 좌표가 없으면 false이고 목록은 모두 비어 있다 */
  located: boolean
  elementary: NearbySchool[]
  middle: NearbySchool[]
  high: NearbySchool[]
  /** 학교 자료 기준일. 학교 자료를 아직 넣지 않았으면 null */
  baseDate: string | null
}

export function getSchools(id: number, signal?: AbortSignal) {
  return getJson<SchoolReport>(`/api/complexes/${id}/schools`, signal)
}

export interface NearbyStation {
  name: string
  /** 같은 역에 서는 노선. 가까운 줄 순서 */
  lines: string[]
  distanceM: number
  lat: number
  lng: number
}

export interface BusStop {
  name: string
  distanceM: number
  lat: number
  lng: number
}

/** 리포트의 교통 항목. 거리는 모두 직선거리 */
export interface TransitReport {
  /** 단지 좌표가 없으면 false이고 목록은 모두 비어 있다 */
  located: boolean
  /** 2km 안에서 가까운 역 두 곳까지 */
  stations: NearbyStation[]
  bus: {
    countWithin500m: number
    nearestDistanceM: number | null
    stops: BusStop[]
  }
  /** 역 자료 기준일. 역 자료를 아직 넣지 않았으면 null */
  stationBaseDate: string | null
  /** 버스정류장을 마지막으로 받은 날. 아직 받지 않았으면 null */
  busBaseDate: string | null
}

export function getTransit(id: number, signal?: AbortSignal) {
  return getJson<TransitReport>(`/api/complexes/${id}/transit`, signal)
}

/** 생활시설 한 곳. 거리는 직선거리 */
export interface AmenityPlace {
  name: string
  /** 공원만: 공원구분(예: 근린공원). 병·의원, 약국, 편의점은 null */
  detail: string | null
  /** 공원만: 면적(제곱미터). 모르면 null */
  areaM2: number | null
  distanceM: number
  lat: number
  lng: number
}

/** 병·의원 중 따로 세는 진료과. 상가정보는 내과와 소아과를 한 분류로 묶어 둔다 */
export type SpecialtyKey = 'INTERNAL_PEDIATRIC' | 'ENT' | 'DENTAL'

export interface AmenityCategory {
  countWithin500m: number
  /** 1km 안에서 가장 가까운 곳. 없으면 null */
  nearest: AmenityPlace | null
  /** 병·의원만: 500m 안 진료과별 개수 */
  specialties: { key: SpecialtyKey; count: number }[]
}

/** 리포트의 주변 생활시설 항목(결정 012) */
export interface AmenityReport {
  /** 단지 좌표가 없으면 false이고 모든 항목이 비어 있다 */
  located: boolean
  clinic: AmenityCategory
  pharmacy: AmenityCategory
  convenience: AmenityCategory
  park: AmenityCategory
  /** 상가정보 기준일. 아직 넣지 않았으면 null */
  storeBaseDate: string | null
  /** 공원 자료 기준일. 아직 넣지 않았으면 null */
  parkBaseDate: string | null
}

export function getAmenities(id: number, signal?: AbortSignal) {
  return getJson<AmenityReport>(`/api/complexes/${id}/amenities`, signal)
}
