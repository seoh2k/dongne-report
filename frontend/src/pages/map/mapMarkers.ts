import type { ComplexDetail, SchoolReport, TransitReport } from '../../api/complexes'
import type { MapMarker } from '../../map/mapView'
import { formatDistance } from '../report/format'

export type Layer = 'school' | 'station' | 'bus'

/** 결정: 처음에는 학교와 지하철만 켜고, 정류장이 많은 버스는 끈다 */
export const DEFAULT_LAYERS: Record<Layer, boolean> = { school: true, station: true, bus: false }

/** 마커를 누르면 지도 아래 칸에 보여줄 내용 */
export interface MarkerInfo {
  title: string
  detail: string
}

export interface MarkerSet {
  markers: MapMarker[]
  info: Record<string, MarkerInfo>
}

const SCHOOL_LEVELS = [
  { key: 'elementary', symbol: '초', name: '초등학교' },
  { key: 'middle', symbol: '중', name: '중학교' },
  { key: 'high', symbol: '고', name: '고등학교' },
] as const

/**
 * 리포트의 학교, 교통 응답으로 지도 마커를 만든다. 지도 전용 API를 따로 두지 않는다(시스템 설계).
 * 단지 마커는 켜고 끌 수 없다.
 */
export function buildMarkers(
  complex: ComplexDetail & { location: { lat: number; lng: number } },
  schools: SchoolReport | null,
  transit: TransitReport | null,
  layers: Record<Layer, boolean>,
): MarkerSet {
  const markers: MapMarker[] = []
  const info: Record<string, MarkerInfo> = {}

  function add(marker: MapMarker, detail: string) {
    markers.push(marker)
    info[marker.id] = { title: marker.label, detail }
  }

  add(
    { id: 'complex', kind: 'complex', symbol: '★', label: complex.name, ...complex.location },
    complex.roadAddress,
  )

  if (schools && layers.school) {
    for (const level of SCHOOL_LEVELS) {
      schools[level.key].forEach((school, index) => {
        add(
          {
            id: `school-${level.key}-${index}`,
            kind: 'school',
            symbol: level.symbol,
            label: school.name,
            lat: school.lat,
            lng: school.lng,
          },
          `${level.name} · ${formatDistance(school.distanceM)} (직선거리)`,
        )
      })
    }
  }

  if (transit && layers.station) {
    transit.stations.forEach((station, index) => {
      add(
        { id: `station-${index}`, kind: 'station', symbol: '역', label: station.name, lat: station.lat, lng: station.lng },
        `${station.lines.join(' · ')} · ${formatDistance(station.distanceM)} (직선거리)`,
      )
    })
  }

  if (transit && layers.bus) {
    transit.bus.stops.forEach((stop, index) => {
      add(
        { id: `bus-${index}`, kind: 'bus', symbol: '버', label: stop.name, lat: stop.lat, lng: stop.lng },
        `버스정류장 · ${formatDistance(stop.distanceM)} (직선거리)`,
      )
    })
  }

  return { markers, info }
}
