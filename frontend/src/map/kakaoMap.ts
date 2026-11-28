import type { ClusterPin, ComplexPin, MapFactory, MapMarker, MapPadding, MapView, MapViewport } from './mapView'

/*
 * 카카오맵 JavaScript SDK를 감싼다. 지도는 화면 오른쪽(휴대폰은 화면 전체)에 계속 떠 있다(결정 008).
 * SDK의 타입 정의 패키지를 쓰지 않고, 여기서 쓰는 기능만 최소한으로 적었다.
 * 주의: 이 파일은 실제 카카오 서버 없이는 확인할 수 없어 자동 테스트가 없다. 화면 테스트는 가짜 MapView로 한다.
 */

interface KakaoLatLng {
  getLat(): number
  getLng(): number
}

interface KakaoBounds {
  getSouthWest(): KakaoLatLng
  getNorthEast(): KakaoLatLng
}

interface KakaoMaps {
  load(callback: () => void): void
  LatLng: new (lat: number, lng: number) => KakaoLatLng
  LatLngBounds: new () => { extend(latLng: KakaoLatLng): void }
  Map: new (container: HTMLElement, options: { center: KakaoLatLng; level: number }) => {
    setBounds(bounds: unknown, paddingTop?: number, paddingRight?: number, paddingBottom?: number, paddingLeft?: number): void
    setCenter(latLng: KakaoLatLng): void
    setLevel(level: number, options?: { anchor?: KakaoLatLng }): void
    getLevel(): number
    getBounds(): KakaoBounds
    relayout(): void
  }
  event: {
    addListener(target: unknown, type: string, handler: () => void): void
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
const NO_PADDING: MapPadding = { top: 40, right: 40, bottom: 40, left: 40 }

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
  let pins = new Map<number, { overlay: { setMap(map: unknown): void }; element: HTMLElement }>()
  let clusterOverlays: { setMap(map: unknown): void }[] = []
  // 단지 핀은 지도를 움직일 때마다 다시 그리므로, 고른 단지를 기억해 뒀다가 새 핀에도 적용한다.
  let selectedId: number | null = null

  function viewport(): MapViewport {
    const bounds = map.getBounds()
    const sw = bounds.getSouthWest()
    const ne = bounds.getNorthEast()
    return {
      bounds: { swLat: sw.getLat(), swLng: sw.getLng(), neLat: ne.getLat(), neLng: ne.getLng() },
      level: map.getLevel(),
    }
  }

  const view: MapView = {
    onIdle(listener: (value: MapViewport) => void) {
      maps.event.addListener(map, 'idle', () => listener(viewport()))
      listener(viewport())
    },
    setClusters(clusters: ClusterPin[], onSelect: (cluster: ClusterPin) => void) {
      clusterOverlays.forEach((overlay) => overlay.setMap(null))
      clusterOverlays = clusters.map((cluster) => {
        const overlay = new maps.CustomOverlay({
          position: new maps.LatLng(cluster.lat, cluster.lng),
          content: clusterElement(cluster, onSelect),
          yAnchor: 0.5,
          zIndex: 0,
          clickable: true,
        })
        overlay.setMap(map)
        return overlay
      })
    },
    zoomInAt(point: { lat: number; lng: number }) {
      const target = new maps.LatLng(point.lat, point.lng)
      const level = map.getLevel()
      if (level <= 2) {
        map.setCenter(target)
        return
      }
      map.setLevel(Math.max(1, level - 2), { anchor: target })
    },
    setComplexes(points: ComplexPin[], onSelect: (id: number) => void) {
      pins.forEach(({ overlay }) => overlay.setMap(null))
      pins = new Map(
        points.map((pin) => {
          const element = pinElement(pin, onSelect)
          const overlay = new maps.CustomOverlay({
            position: new maps.LatLng(pin.lat, pin.lng),
            content: element,
            // 물방울 모양 핀이라 아래 꼭짓점이 좌표를 가리키게 한다.
            yAnchor: 1,
            zIndex: 0,
            clickable: true,
          })
          overlay.setMap(map)
          return [pin.id, { overlay, element }]
        }),
      )
      view.setSelectedComplex(selectedId)
    },
    setSelectedComplex(id: number | null) {
      selectedId = id
      pins.forEach(({ element }, pinId) => element.classList.toggle('map-pin-hidden', pinId === id))
    },
    setMarkers(markers: MapMarker[], onSelect: (id: string) => void) {
      overlays.forEach((overlay) => overlay.setMap(null))
      overlays = markers.map((marker) => {
        const overlay = new maps.CustomOverlay({
          position: new maps.LatLng(marker.lat, marker.lng),
          content: markerElement(marker, onSelect),
          // 고른 단지는 단지 핀과 같은 물방울 모양이라 아래 꼭짓점을 좌표에 맞춘다.
          yAnchor: marker.kind === 'complex' ? 1 : 0.5,
          // 단지 표시가 다른 마커에 가려지지 않게 맨 위에 둔다.
          zIndex: marker.kind === 'complex' ? 10 : 1,
          clickable: true,
        })
        overlay.setMap(map)
        return overlay
      })
    },
    fitTo(points, padding = NO_PADDING) {
      if (points.length === 0) {
        return
      }
      if (points.length === 1) {
        map.setLevel(DEFAULT_LEVEL)
        map.setCenter(new maps.LatLng(points[0].lat, points[0].lng))
        return
      }
      const bounds = new maps.LatLngBounds()
      points.forEach((point) => bounds.extend(new maps.LatLng(point.lat, point.lng)))
      map.setBounds(bounds, padding.top, padding.right, padding.bottom, padding.left)
    },
    relayout() {
      map.relayout()
    },
    destroy() {
      overlays.forEach((overlay) => overlay.setMap(null))
      pins.forEach(({ overlay }) => overlay.setMap(null))
      clusterOverlays.forEach((overlay) => overlay.setMap(null))
      overlays = []
      pins = new Map()
      clusterOverlays = []
    },
  }
  return view
}

/** 마커는 HTML 버튼으로 만든다. 모양은 CSS(.map-marker)가 정하고, 키보드로도 누를 수 있다 */
function markerElement(marker: MapMarker, onSelect: (id: string) => void): HTMLElement {
  const button = document.createElement('button')
  button.type = 'button'
  button.className = `map-marker map-marker-${marker.kind}`
  // 글자를 따로 감싸서, 물방울 모양처럼 버튼을 돌려도 글자는 똑바로 세울 수 있게 한다.
  const symbol = document.createElement('span')
  symbol.className = 'map-marker-symbol'
  symbol.textContent = marker.symbol
  button.appendChild(symbol)
  button.title = marker.label
  button.setAttribute('aria-label', marker.label)
  button.addEventListener('click', (event) => {
    event.stopPropagation()
    onSelect(marker.id)
  })
  return button
}

/** 핀 안에 넣는 아파트 아이콘. 고정된 SVG 문자열이라 사용자 입력이 섞이지 않는다 */
const APARTMENT_ICON =
  '<svg viewBox="0 0 16 16" aria-hidden="true" focusable="false">' +
  '<path d="M3 15V2.5A1.5 1.5 0 0 1 4.5 1h7A1.5 1.5 0 0 1 13 2.5V15h-3.2v-3H6.2v3z"/>' +
  '<path fill="var(--pin-window)" d="M5.2 3.5h1.6v1.6H5.2zm4 0h1.6v1.6H9.2zm-4 3h1.6v1.6H5.2zm4 0h1.6v1.6H9.2z"/>' +
  '</svg>'

/** 첫 화면의 단지 핀. 이름은 누르기 전에는 툴팁과 화면 낭독기로만 알려준다 */
function pinElement(pin: ComplexPin, onSelect: (id: number) => void): HTMLElement {
  const button = document.createElement('button')
  button.type = 'button'
  button.className = 'map-pin'
  button.innerHTML = APARTMENT_ICON
  button.title = pin.name
  button.setAttribute('aria-label', pin.name)
  button.addEventListener('click', (event) => {
    event.stopPropagation()
    onSelect(pin.id)
  })
  return button
}

/** 단지 묶음 숫자. 많을수록 조금 크게 그린다 */
function clusterElement(cluster: ClusterPin, onSelect: (cluster: ClusterPin) => void): HTMLElement {
  const button = document.createElement('button')
  button.type = 'button'
  const size = cluster.count >= 1000 ? 'lg' : cluster.count >= 100 ? 'md' : 'sm'
  button.className = `map-cluster map-cluster-${size}`
  button.textContent = cluster.count.toLocaleString('ko-KR')
  button.setAttribute('aria-label', `단지 ${cluster.count}곳, 눌러서 확대`)
  button.addEventListener('click', (event) => {
    event.stopPropagation()
    onSelect(cluster)
  })
  return button
}
