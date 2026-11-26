import type { MapFactory, MapMarker, MapView } from './mapView'

/*
 * 카카오맵 JavaScript SDK를 감싼다. SDK는 지도 화면에 들어올 때만 불러온다(화면 설계: 리포트 첫 화면을 가볍게).
 * SDK의 타입 정의 패키지를 쓰지 않고, 여기서 쓰는 기능만 최소한으로 적었다.
 * 주의: 이 파일은 실제 카카오 서버 없이는 확인할 수 없어 자동 테스트가 없다. 화면 테스트는 가짜 MapView로 한다.
 */

interface KakaoLatLng {
  getLat(): number
}

interface KakaoMaps {
  load(callback: () => void): void
  LatLng: new (lat: number, lng: number) => KakaoLatLng
  LatLngBounds: new () => { extend(latLng: KakaoLatLng): void }
  Map: new (container: HTMLElement, options: { center: KakaoLatLng; level: number }) => {
    setBounds(bounds: unknown, paddingTop?: number, paddingRight?: number, paddingBottom?: number, paddingLeft?: number): void
    setCenter(latLng: KakaoLatLng): void
    relayout(): void
  }
  CustomOverlay: new (options: {
    position: KakaoLatLng
    content: HTMLElement
    yAnchor?: number
    zIndex?: number
    clickable?: boolean
  }) => { setMap(map: unknown): void }
}

declare global {
  interface Window {
    kakao?: { maps: KakaoMaps }
  }
}

const SDK_URL = 'https://dapi.kakao.com/v2/maps/sdk.js'
/** 단지 주변 2km 안팎이 한 화면에 들어오는 확대 단계. 점이 하나뿐일 때 쓴다 */
const DEFAULT_LEVEL = 5

let sdkPromise: Promise<KakaoMaps> | null = null

/** SDK 스크립트를 한 번만 넣는다. autoload=false로 넣고 kakao.maps.load로 준비를 기다린다 */
function loadSdk(appKey: string): Promise<KakaoMaps> {
  if (sdkPromise) {
    return sdkPromise
  }
  sdkPromise = new Promise<KakaoMaps>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `${SDK_URL}?appkey=${encodeURIComponent(appKey)}&autoload=false`
    script.async = true
    script.onload = () => {
      const maps = window.kakao?.maps
      if (!maps) {
        reject(new Error('카카오맵 SDK를 읽지 못함'))
        return
      }
      maps.load(() => resolve(maps))
    }
    script.onerror = () => reject(new Error('카카오맵 SDK를 불러오지 못함'))
    document.head.appendChild(script)
  }).catch((error: unknown) => {
    // 실패하면 다음에 다시 시도할 수 있게 비운다.
    sdkPromise = null
    throw error
  })
  return sdkPromise
}

export const createKakaoMap: MapFactory = async (container, center) => {
  const appKey = import.meta.env.VITE_KAKAO_JS_KEY
  if (!appKey) {
    throw new Error('카카오맵 키가 없음 (.env의 VITE_KAKAO_JS_KEY)')
  }
  const maps = await loadSdk(appKey)
  const map = new maps.Map(container, { center: new maps.LatLng(center.lat, center.lng), level: DEFAULT_LEVEL })
  let overlays: { setMap(map: unknown): void }[] = []

  const view: MapView = {
    setMarkers(markers: MapMarker[], onSelect: (id: string) => void) {
      overlays.forEach((overlay) => overlay.setMap(null))
      overlays = markers.map((marker) => {
        const overlay = new maps.CustomOverlay({
          position: new maps.LatLng(marker.lat, marker.lng),
          content: markerElement(marker, onSelect),
          yAnchor: 0.5,
          // 단지 표시가 다른 마커에 가려지지 않게 맨 위에 둔다.
          zIndex: marker.kind === 'complex' ? 10 : 1,
          clickable: true,
        })
        overlay.setMap(map)
        return overlay
      })
    },
    fitTo(points) {
      if (points.length <= 1) {
        if (points.length === 1) {
          map.setCenter(new maps.LatLng(points[0].lat, points[0].lng))
        }
        return
      }
      const bounds = new maps.LatLngBounds()
      points.forEach((point) => bounds.extend(new maps.LatLng(point.lat, point.lng)))
      map.setBounds(bounds, 40, 40, 40, 40)
    },
    destroy() {
      overlays.forEach((overlay) => overlay.setMap(null))
      overlays = []
    },
  }
  return view
}

/** 마커는 HTML 버튼으로 만든다. 모양은 CSS(.map-marker)가 정하고, 키보드로도 누를 수 있다 */
function markerElement(marker: MapMarker, onSelect: (id: string) => void): HTMLElement {
  const button = document.createElement('button')
  button.type = 'button'
  button.className = `map-marker map-marker-${marker.kind}`
  button.textContent = marker.symbol
  button.title = marker.label
  button.setAttribute('aria-label', marker.label)
  button.addEventListener('click', (event) => {
    event.stopPropagation()
    onSelect(marker.id)
  })
  return button
}
