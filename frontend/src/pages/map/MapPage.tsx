import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'

import {
  getComplex,
  getSchools,
  getTransit,
  type ComplexDetail,
  type SchoolReport,
  type TransitReport,
} from '../../api/complexes'
import { ApiError } from '../../api/http'
import { createKakaoMap } from '../../map/kakaoMap'
import type { MapFactory, MapView } from '../../map/mapView'
import { NotFoundPage } from '../NotFoundPage'
import { DEFAULT_LAYERS, buildMarkers, type Layer } from './mapMarkers'

type Located = ComplexDetail & { location: { lat: number; lng: number } }

/** 단지 정보 응답 상태. 지도는 단지 좌표가 있어야 그릴 수 있다 */
type DetailState =
  | { status: 'loading' }
  | { status: 'notFound' }
  | { status: 'failed' }
  | { status: 'noLocation'; detail: ComplexDetail }
  | { status: 'ready'; detail: Located }

/** 학교와 교통은 실패해도 지도는 보여준다. undefined는 아직 불러오는 중 */
type Optional<T> = T | null | undefined

const LAYER_BUTTONS: { key: Layer; label: string }[] = [
  { key: 'school', label: '학교' },
  { key: 'station', label: '지하철' },
  { key: 'bus', label: '버스' },
]

/**
 * 단지 주변 지도. 단지, 리포트에 나온 학교와 지하철역, 버스정류장을 표시한다.
 * mapFactory는 테스트에서 가짜 지도로 바꾸려고 받는다. 기본은 카카오맵이다.
 */
export function MapPage({ mapFactory = createKakaoMap }: { mapFactory?: MapFactory }) {
  const params = useParams()
  const id = params.id && /^\d+$/.test(params.id) ? Number(params.id) : null
  if (id === null || !Number.isSafeInteger(id) || id <= 0) {
    return <NotFoundPage />
  }
  return <ComplexMap key={id} id={id} mapFactory={mapFactory} />
}

function ComplexMap({ id, mapFactory }: { id: number; mapFactory: MapFactory }) {
  const [detailState, setDetailState] = useState<DetailState>({ status: 'loading' })
  const [schools, setSchools] = useState<Optional<SchoolReport>>(undefined)
  const [transit, setTransit] = useState<Optional<TransitReport>>(undefined)

  useEffect(() => {
    const controller = new AbortController()
    getComplex(id, controller.signal)
      .then((detail) => {
        if (detail.location) {
          setDetailState({ status: 'ready', detail: { ...detail, location: detail.location } })
        } else {
          setDetailState({ status: 'noLocation', detail })
        }
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }
        setDetailState(error instanceof ApiError && error.status === 404 ? { status: 'notFound' } : { status: 'failed' })
      })
    getSchools(id, controller.signal)
      .then(setSchools)
      .catch(() => {
        if (!controller.signal.aborted) {
          setSchools(null)
        }
      })
    getTransit(id, controller.signal)
      .then(setTransit)
      .catch(() => {
        if (!controller.signal.aborted) {
          setTransit(null)
        }
      })
    return () => controller.abort()
  }, [id])

  const name = 'detail' in detailState ? detailState.detail.name : null

  return (
    <main className="page">
      <Link to={`/report/${id}`} className="back-link">
        ← {name ?? '리포트'}
      </Link>
      <h1 className="map-title">{name ? `${name} 주변 지도` : '주변 지도'}</h1>

      {detailState.status === 'loading' && <p className="muted">불러오는 중…</p>}
      {detailState.status === 'notFound' && <p className="muted">단지를 찾을 수 없어요.</p>}
      {detailState.status === 'failed' && <p className="error">지도를 불러오지 못했어요</p>}
      {detailState.status === 'noLocation' && (
        <p className="muted">단지 위치를 아직 확인하지 못해 지도를 보여줄 수 없어요</p>
      )}
      {detailState.status === 'ready' && (
        <MapBody detail={detailState.detail} schools={schools} transit={transit} mapFactory={mapFactory} />
      )}
    </main>
  )
}

function MapBody({
  detail,
  schools,
  transit,
  mapFactory,
}: {
  detail: Located
  schools: Optional<SchoolReport>
  transit: Optional<TransitReport>
  mapFactory: MapFactory
}) {
  const containerRef = useRef<HTMLDivElement>(null)
  const [view, setView] = useState<MapView | null>(null)
  const [mapFailed, setMapFailed] = useState(false)
  const [layers, setLayers] = useState(DEFAULT_LAYERS)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const fitted = useRef(false)

  const { lat, lng } = detail.location

  // 지도는 한 번만 만든다. 다른 단지로 가면 상위에서 key가 바뀌어 새로 만든다.
  useEffect(() => {
    const container = containerRef.current
    if (!container) {
      return
    }
    let cancelled = false
    let created: MapView | null = null
    mapFactory(container, { lat, lng })
      .then((mapView) => {
        if (cancelled) {
          mapView.destroy()
          return
        }
        created = mapView
        setView(mapView)
      })
      .catch(() => {
        if (!cancelled) {
          setMapFailed(true)
        }
      })
    return () => {
      cancelled = true
      created?.destroy()
    }
  }, [mapFactory, lat, lng])

  const markerSet = useMemo(
    () => buildMarkers(detail, schools ?? null, transit ?? null, layers),
    [detail, schools, transit, layers],
  )

  useEffect(() => {
    view?.setMarkers(markerSet.markers, setSelectedId)
  }, [view, markerSet])

  // 학교와 교통을 모두 받으면, 처음 켜진 표시가 한 화면에 들어오게 범위를 한 번 맞춘다.
  useEffect(() => {
    if (!view || fitted.current || schools === undefined || transit === undefined) {
      return
    }
    fitted.current = true
    view.fitTo(markerSet.markers)
  }, [view, schools, transit, markerSet])

  const selected = selectedId ? markerSet.info[selectedId] : undefined

  function toggle(layer: Layer) {
    setLayers((current) => ({ ...current, [layer]: !current[layer] }))
    setSelectedId(null)
  }

  const notices = [
    schools === null ? '학교 정보를 불러오지 못해 학교는 표시하지 않았어요' : null,
    transit === null ? '교통 정보를 불러오지 못해 지하철과 버스는 표시하지 않았어요' : null,
  ].filter((text): text is string => text !== null)

  return (
    <>
      {mapFailed ? (
        <p className="error map-error">지도를 불러오지 못했어요</p>
      ) : (
        <div ref={containerRef} className="map-canvas" role="region" aria-label={`${detail.name} 주변 지도`} />
      )}

      <div className="map-layers" role="group" aria-label="표시할 시설">
        {LAYER_BUTTONS.map(({ key, label }) => (
          <button
            key={key}
            type="button"
            className="map-layer"
            aria-pressed={layers[key]}
            onClick={() => toggle(key)}
          >
            {label}
          </button>
        ))}
      </div>

      <div className="map-info" aria-live="polite">
        {selected ? (
          <>
            <strong>{selected.title}</strong>
            <span className="muted">{selected.detail}</span>
          </>
        ) : (
          <span className="muted">표시를 누르면 이름과 거리를 보여줘요</span>
        )}
      </div>

      <p className="muted map-legend">★ 단지 · 초/중/고 학교 · 역 지하철역 · 버 버스정류장 · 거리는 직선거리예요</p>
      {notices.map((notice) => (
        <p key={notice} className="muted map-notice">
          {notice}
        </p>
      ))}
    </>
  )
}
