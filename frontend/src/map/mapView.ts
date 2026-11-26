/**
 * 지도 그리기를 감싼 인터페이스. 화면 코드는 카카오맵을 직접 부르지 않고 이것만 쓴다.
 * 테스트에서는 가짜 구현으로 바꾸고, 지도 제공처를 바꿀 때도 이 파일 아래만 고친다.
 */

export type MarkerKind = 'complex' | 'school' | 'station' | 'bus'

export interface MapMarker {
  id: string
  kind: MarkerKind
  /** 지도 위에 짧게 보여줄 글자. 예: 초, 중, 고 */
  symbol: string
  label: string
  lat: number
  lng: number
}

export interface MapView {
  /** 마커를 모두 지우고 새로 그린다. 마커를 누르면 onSelect가 불린다 */
  setMarkers(markers: MapMarker[], onSelect: (id: string) => void): void
  /** 점들이 모두 보이도록 범위를 맞춘다 */
  fitTo(points: { lat: number; lng: number }[]): void
  destroy(): void
}

/** 지도 영역 요소와 처음 중심을 받아 지도를 만든다. 실패하면 거부되는 Promise를 돌려준다 */
export type MapFactory = (container: HTMLElement, center: { lat: number; lng: number }) => Promise<MapView>
