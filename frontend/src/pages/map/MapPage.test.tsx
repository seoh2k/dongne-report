import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import type { ComplexDetail, SchoolReport, TransitReport } from '../../api/complexes'
import type { MapFactory, MapMarker, MapView } from '../../map/mapView'
import { MapPage } from './MapPage'

const detail: ComplexDetail = {
  id: 24,
  name: '래미안하이어스',
  roadAddress: '경기도 군포시 금산로 91',
  buildYear: 2010,
  householdCount: null,
  location: { lat: 37.3693, lng: 126.9369 },
}

const schools: SchoolReport = {
  located: true,
  elementary: [{ name: '산본초등학교', distanceM: 312, lat: 37.37, lng: 126.93 }],
  middle: [],
  high: [{ name: '산본고등학교', distanceM: 720, lat: 37.372, lng: 126.935 }],
  baseDate: '2026-03-20',
}

const transit: TransitReport = {
  located: true,
  stations: [{ name: '산본역', lines: ['4호선'], distanceM: 704, lat: 37.358, lng: 126.933 }],
  bus: {
    countWithin500m: 2,
    nearestDistanceM: 88,
    stops: [
      { name: '가 정류장', distanceM: 88, lat: 37.369, lng: 126.937 },
      { name: '나 정류장', distanceM: 240, lat: 37.368, lng: 126.938 },
    ],
  },
  stationBaseDate: '2024-12-31',
  busBaseDate: '2026-11-02',
}

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}

function mockApi(routes: Record<string, () => Response>) {
  const defaults: Record<string, () => Response> = {
    '/api/complexes/24': () => json(200, detail),
    '/api/complexes/24/schools': () => json(200, schools),
    '/api/complexes/24/transit': () => json(200, transit),
    ...routes,
  }
  vi.stubGlobal('fetch', vi.fn((url: string) => Promise.resolve(defaults[url]?.() ?? json(500, {}))))
}

/** 카카오맵 대신 마지막으로 받은 마커와 범위를 기억하는 가짜 지도 */
function fakeMap() {
  const state = {
    markers: [] as MapMarker[],
    onSelect: (() => {}) as (id: string) => void,
    fitted: [] as { lat: number; lng: number }[][],
    center: null as { lat: number; lng: number } | null,
  }
  const view: MapView = {
    setMarkers(markers, onSelect) {
      state.markers = markers
      state.onSelect = onSelect
    },
    fitTo(points) {
      state.fitted.push(points)
    },
    destroy() {},
  }
  const factory: MapFactory = (_container, center) => {
    state.center = center
    return Promise.resolve(view)
  }
  return { state, factory }
}

function renderMap(factory: MapFactory, path = '/report/24/map') {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/report/:id/map" element={<MapPage mapFactory={factory} />} />
      </Routes>
    </MemoryRouter>,
  )
}

const kinds = (markers: MapMarker[]) => markers.map((marker) => marker.kind)

describe('MapPage', () => {
  it('단지, 학교, 지하철역을 표시하고 버스는 처음에 끈다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()

    renderMap(factory)

    expect(await screen.findByRole('heading', { name: '래미안하이어스 주변 지도' })).toBeInTheDocument()
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))
    expect(kinds(state.markers)).toEqual(['complex', 'school', 'school', 'station'])
    expect(state.center).toEqual({ lat: 37.3693, lng: 126.9369 })
    expect(state.fitted).toHaveLength(1)
    expect(screen.getByRole('button', { name: '버스' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('버튼으로 표시를 켜고 끈다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderMap(factory)
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    await userEvent.click(screen.getByRole('button', { name: '버스' }))
    expect(kinds(state.markers).filter((kind) => kind === 'bus')).toHaveLength(2)

    await userEvent.click(screen.getByRole('button', { name: '학교' }))
    expect(kinds(state.markers)).not.toContain('school')
    expect(screen.getByRole('button', { name: '학교' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('표시를 누르면 아래 칸에 이름과 직선거리를 보여준다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderMap(factory)
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    const school = state.markers.find((marker) => marker.label === '산본초등학교')
    act(() => state.onSelect(school!.id))

    expect(screen.getByText('산본초등학교')).toBeInTheDocument()
    expect(screen.getByText('초등학교 · 약 300m (직선거리)')).toBeInTheDocument()
  })

  it('지도를 불러오지 못하면 안내하고 뒤로 가기는 남긴다', async () => {
    mockApi({})
    renderMap(() => Promise.reject(new Error('SDK 실패')))

    expect(await screen.findByText('지도를 불러오지 못했어요')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '← 래미안하이어스' })).toHaveAttribute('href', '/report/24')
  })

  it('단지 좌표가 없으면 지도를 만들지 않는다', async () => {
    mockApi({ '/api/complexes/24': () => json(200, { ...detail, location: null }) })
    const factory = vi.fn<MapFactory>()

    renderMap(factory)

    expect(await screen.findByText('단지 위치를 아직 확인하지 못해 지도를 보여줄 수 없어요')).toBeInTheDocument()
    expect(factory).not.toHaveBeenCalled()
  })

  it('학교 정보만 실패하면 학교 없이 지도를 보여준다', async () => {
    mockApi({ '/api/complexes/24/schools': () => json(500, {}) })
    const { state, factory } = fakeMap()

    renderMap(factory)

    expect(await screen.findByText('학교 정보를 불러오지 못해 학교는 표시하지 않았어요')).toBeInTheDocument()
    await vi.waitFor(() => expect(kinds(state.markers)).toEqual(['complex', 'station']))
  })
})
