import { useEffect, useMemo, useRef, useState, type PointerEvent } from 'react'
import { Outlet, useMatch, useNavigate } from 'react-router'

import {
  getComplex,
  getComplexPoints,
  getSchools,
  getTransit,
  type ComplexDetail,
  type ComplexPoint,
  type SchoolReport,
  type TransitReport,
} from '../api/complexes'
import { useMediaQuery } from '../hooks/useMediaQuery'
import { createKakaoMap } from '../map/kakaoMap'
import type { MapFactory, MapPadding, MapView } from '../map/mapView'
import { DEFAULT_LAYERS, buildMarkers, type Layer } from './map/mapMarkers'
import { SearchBox } from './SearchBox'

/** 처음 지도 중심: 군포시청 부근. 단지 점을 받으면 범위를 다시 맞춘다 */
const GUNPO_CENTER = { lat: 37.3617, lng: 126.9352 }
export const MOBILE_QUERY = '(max-width: 767px)'

/** 휴대폰 아래 카드가 접혀 있을 때 보이는 높이(px). CSS의 --sheet-peek과 같아야 한다 */
const SHEET_PEEK = 220
const MOBILE_PADDING: MapPadding = { top: 80, right: 24, bottom: SHEET_PEEK + 24, left: 24 }
const DESKTOP_PADDING: MapPadding = { top: 60, right: 40, bottom: 40, left: 40 }
/** 이만큼 넘게 끌면 카드를 펴거나 접는다(px) */
const DRAG_THRESHOLD = 30

const LAYER_BUTTONS: { key: Layer; label: string }[] = [
  { key: 'school', label: '학교' },
  { key: 'station', label: '지하철' },
  { key: 'bus', label: '버스' },
]

/** 고른 단지의 지도용 자료. undefined는 불러오는 중, null은 실패 */
interface SelectedData {
  id: number
  detail?: ComplexDetail | null
  schools?: SchoolReport | null
  transit?: TransitReport | null
}

/**
 * 지도가 계속 떠 있는 바깥 틀(결정 008).
 * PC는 왼쪽 패널(검색 + 안내 또는 리포트)과 오른쪽 지도, 휴대폰은 지도 위 검색창과 아래서 올라오는 카드다.
 * 지도는 한 번만 만들고, 주소(/, /report/:id)가 바뀌면 그 위의 표시만 바꾼다.
 * mapFactory는 테스트에서 가짜 지도로 바꾸려고 받는다.
 */
export function MapShell({ mapFactory = createKakaoMap }: { mapFactory?: MapFactory }) {
  const match = useMatch('/report/:id')
  const selectedId = parseId(match?.params.id)
  const navigate = useNavigate()
  const isMobile = useMediaQuery(MOBILE_QUERY)

  const containerRef = useRef<HTMLDivElement>(null)
  const [view, setView] = useState<MapView | null>(null)
  const [mapFailed, setMapFailed] = useState(false)
  const [pins, setPins] = useState<ComplexPoint[]>([])
  const [selected, setSelected] = useState<SelectedData | null>(null)
  const [layers, setLayers] = useState(DEFAULT_LAYERS)
  const [markerInfo, setMarkerInfo] = useState<{ forId: number; markerId: string } | null>(null)
  const [sheet, setSheet] = useState<{ forId: number | null; full: boolean }>({ forId: null, full: false })
  const fittedKey = useRef<string | null>(null)
  const dragStartY = useRef<number | null>(null)
  const dragged = useRef(false)

  // 지도는 한 번만 만든다.
  useEffect(() => {
    const container = containerRef.current
    if (!container) {
      return
    }
    let cancelled = false
    let created: MapView | null = null
    mapFactory(container, GUNPO_CENTER)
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
  }, [mapFactory])

  // 지도 영역 크기가 바뀌면(창 크기, 화면 회전) 지도를 다시 맞춘다.
  useEffect(() => {
    const container = containerRef.current
    if (!view || !container || typeof ResizeObserver === 'undefined') {
      return
    }
    const observer = new ResizeObserver(() => view.relayout())
    observer.observe(container)
    return () => observer.disconnect()
  }, [view])

  // 첫 화면 지도에 찍을 모든 단지. 실패하면 점 없이 지도만 보여준다.
  useEffect(() => {
    const controller = new AbortController()
    getComplexPoints(controller.signal)
      .then(setPins)
      .catch(() => {})
    return () => controller.abort()
  }, [])

  // 고른 단지의 위치, 학교, 교통. 리포트 패널도 같은 API를 따로 부른다(항목별 실패 처리를 유지하려고).
  useEffect(() => {
    if (selectedId === null) {
      return
    }
    const id = selectedId
    const controller = new AbortController()
    const update = (patch: Partial<SelectedData>) =>
      setSelected((current) => ({ ...(current?.id === id ? current : { id }), ...patch }))
    const fail = (key: 'detail' | 'schools' | 'transit') => () => {
      if (!controller.signal.aborted) {
        update({ [key]: null })
      }
    }
    getComplex(id, controller.signal).then((detail) => update({ detail })).catch(fail('detail'))
    getSchools(id, controller.signal).then((schools) => update({ schools })).catch(fail('schools'))
    getTransit(id, controller.signal).then((transit) => update({ transit })).catch(fail('transit'))
    return () => controller.abort()
  }, [selectedId])

  const current = selected && selected.id === selectedId ? selected : null
  const currentDetail = current?.detail
  // 단지 정보가 바뀔 때만 새로 만든다. 매번 새 객체면 마커를 렌더링마다 다시 그리게 된다.
  const located = useMemo(
    () => (currentDetail?.location ? { ...currentDetail, location: currentDetail.location } : null),
    [currentDetail],
  )
  const sheetFull = sheet.forId === selectedId && sheet.full

  const markerSet = useMemo(
    () => (located ? buildMarkers(located, current?.schools ?? null, current?.transit ?? null, layers) : null),
    [located, current?.schools, current?.transit, layers],
  )

  useEffect(() => {
    view?.setComplexes(
      pins.map((pin) => ({ id: pin.id, name: pin.name, lat: pin.lat, lng: pin.lng })),
      (id) => navigate(`/report/${id}`),
    )
  }, [view, pins, navigate])

  useEffect(() => {
    view?.setSelectedComplex(selectedId)
  }, [view, selectedId])

  useEffect(() => {
    if (!view) {
      return
    }
    const forId = selectedId ?? -1
    view.setMarkers(markerSet?.markers ?? [], (markerId) => setMarkerInfo({ forId, markerId }))
  }, [view, markerSet, selectedId])

  // 범위는 화면마다 한 번만 맞춘다. 사용자가 지도를 움직인 뒤에 다시 당기지 않기 위해서다.
  useEffect(() => {
    if (!view) {
      return
    }
    const padding = isMobile ? MOBILE_PADDING : DESKTOP_PADDING
    if (selectedId === null) {
      if (pins.length > 0 && fittedKey.current !== 'home') {
        fittedKey.current = 'home'
        view.fitTo(pins, padding)
      }
      return
    }
    const key = `report-${selectedId}`
    const ready = markerSet && current?.schools !== undefined && current?.transit !== undefined
    if (ready && fittedKey.current !== key) {
      fittedKey.current = key
      view.fitTo(markerSet.markers, padding)
    }
  }, [view, pins, selectedId, markerSet, current?.schools, current?.transit, isMobile])

  const info = markerInfo && markerInfo.forId === selectedId && markerSet ? markerSet.info[markerInfo.markerId] : undefined

  function toggleLayer(layer: Layer) {
    setLayers((value) => ({ ...value, [layer]: !value[layer] }))
    setMarkerInfo(null)
  }

  function setSheetFull(full: boolean) {
    setSheet({ forId: selectedId, full })
  }

  function onHandlePointerDown(event: PointerEvent<HTMLButtonElement>) {
    dragStartY.current = event.clientY
    dragged.current = false
  }

  function onHandlePointerUp(event: PointerEvent<HTMLButtonElement>) {
    if (dragStartY.current === null) {
      return
    }
    const dy = event.clientY - dragStartY.current
    dragStartY.current = null
    if (Math.abs(dy) > DRAG_THRESHOLD) {
      dragged.current = true
      setSheetFull(dy < 0)
    }
  }

  function onHandleClick() {
    // 끌어서 이미 바꿨으면 뒤따라오는 클릭은 무시한다.
    if (dragged.current) {
      dragged.current = false
      return
    }
    setSheetFull(!sheetFull)
  }

  const notices = current
    ? [
        current.detail === null ? '단지 정보를 불러오지 못해 지도에 표시하지 못했어요' : null,
        current.detail && !current.detail.location ? '단지 위치를 아직 확인하지 못해 지도에 표시하지 못했어요' : null,
        current.schools === null ? '학교 정보를 불러오지 못해 학교는 표시하지 않았어요' : null,
        current.transit === null ? '교통 정보를 불러오지 못해 지하철과 버스는 표시하지 않았어요' : null,
      ].filter((text): text is string => text !== null)
    : []

  return (
    <div className={`shell${selectedId !== null ? ' has-selection' : ''}`}>
      <aside className="panel">
        <div className="panel-search">
          <SearchBox />
        </div>
        <div className={`panel-body${sheetFull ? ' sheet-full' : ''}`}>
          {selectedId !== null && (
            <button
              type="button"
              className="sheet-handle"
              aria-expanded={sheetFull}
              aria-label={sheetFull ? '리포트 접기' : '리포트 전체 보기'}
              onPointerDown={onHandlePointerDown}
              onPointerUp={onHandlePointerUp}
              onClick={onHandleClick}
            >
              <span className="sheet-grip" aria-hidden="true" />
            </button>
          )}
          <Outlet />
        </div>
      </aside>

      <section className="map-area">
        {mapFailed ? (
          <p className="error map-error">지도를 불러오지 못했어요</p>
        ) : (
          <div ref={containerRef} className="map-canvas" role="region" aria-label="단지 지도" />
        )}

        {selectedId !== null && (
          <div className="map-controls">
            {located && (
              <div className="map-layers" role="group" aria-label="표시할 시설">
                {LAYER_BUTTONS.map(({ key, label }) => (
                  <button
                    key={key}
                    type="button"
                    className="map-layer"
                    aria-pressed={layers[key]}
                    onClick={() => toggleLayer(key)}
                  >
                    {label}
                  </button>
                ))}
              </div>
            )}
            <div className="map-info" aria-live="polite">
              {info ? (
                <>
                  <strong>{info.title}</strong>
                  <span className="muted">{info.detail}</span>
                </>
              ) : (
                // 휴대폰은 화면이 좁아 안내 문구를 빼고, 표시를 눌렀을 때만 칸을 띄운다.
                located && !isMobile && <span className="muted">표시를 누르면 이름과 거리를 보여줘요</span>
              )}
            </div>
            {notices.map((notice) => (
              <p key={notice} className="muted map-notice">
                {notice}
              </p>
            ))}
          </div>
        )}

        <p className="muted map-legend">
          {selectedId === null
            ? '점을 누르면 단지 리포트를 보여줘요'
            : '★ 단지 · 초/중/고 학교 · 역 지하철역 · 버 버스정류장 · 거리는 직선거리예요'}
        </p>
      </section>
    </div>
  )
}

/** 주소의 단지 ID가 양의 정수가 아니면 null */
function parseId(raw: string | undefined): number | null {
  if (!raw || !/^\d+$/.test(raw)) {
    return null
  }
  const id = Number(raw)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}
