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

/** 첫 화면에 찍는 단지 점 */
export interface ComplexPin {
  id: number
  name: string
  lat: number
  lng: number
}

/** 축소했을 때 가까운 단지를 묶은 숫자 */
export interface ClusterPin {
  count: number
  lat: number
  lng: number
}

/** 지도에 보이는 범위와 확대 단계(카카오맵 기준, 숫자가 작을수록 확대) */
export interface MapViewport {
  bounds: { swLat: number; swLng: number; neLat: number; neLng: number }
  level: number
}

/** 범위를 맞출 때 가장자리에서 비울 픽셀. 휴대폰에서는 검색창과 아래 카드에 가리지 않게 넓힌다 */
export interface MapPadding {
  top: number
  right: number
  bottom: number
  left: number
}

export interface MapView {
  /** 모든 단지 점을 그린다. 점을 누르면 onSelect가 단지 id로 불린다 */
  setComplexes(pins: ComplexPin[], onSelect: (id: number) => void): void
  /** 단지 묶음 숫자를 그린다. 숫자를 누르면 onSelect가 불린다 */
  setClusters(clusters: ClusterPin[], onSelect: (cluster: ClusterPin) => void): void
  /** 그 자리를 중심으로 확대한다. 묶음 숫자를 눌렀을 때 쓴다 */
  zoomInAt(point: { lat: number; lng: number }): void
  /** 지도 이동이나 확대가 끝날 때마다 보이는 범위를 알려준다. 처음 만들어졌을 때도 한 번 알려준다 */
  onIdle(listener: (viewport: MapViewport) => void): void
  /** 고른 단지의 점은 감춘다. 그 자리에는 ★ 마커가 그려진다. null이면 모두 보인다 */
  setSelectedComplex(id: number | null): void
  /** 고른 단지 주변 마커(★, 학교, 역, 버스)를 모두 지우고 새로 그린다 */
  setMarkers(markers: MapMarker[], onSelect: (id: string) => void): void
  /** 점들이 모두 보이도록 범위를 맞춘다 */
  fitTo(points: { lat: number; lng: number }[], padding?: MapPadding): void
  /** 지도 영역의 크기가 바뀌었을 때 다시 맞춘다 */
  relayout(): void
  destroy(): void
}

/** 지도 영역 요소와 처음 중심을 받아 지도를 만든다. 실패하면 거부되는 Promise를 돌려준다 */
export type MapFactory = (container: HTMLElement, center: { lat: number; lng: number }) => Promise<MapView>
