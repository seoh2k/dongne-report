import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import { AppRoutes } from '../App'
import type { ComplexDetail, ComplexPoint, SchoolReport, TransitReport } from '../api/complexes'
import type { ComplexPin, MapFactory, MapMarker, MapView } from '../map/mapView'

const points: ComplexPoint[] = [
  { id: 24, name: '래미안하이어스', lat: 37.3693, lng: 126.9369 },
  { id: 43, name: '대원칸타빌', lat: 37.343, lng: 126.951 },
]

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

/** 주소별 가짜 응답. 리포트 패널의 실거래 요청은 여기서 다루지 않아 500으로 둔다 */
function mockApi(routes: Record<string, () => Response>) {
  const defaults: Record<string, () => Response> = {
    '/api/complexes/locations': () => json(200, points),
    '/api/complexes/24': () => json(200, detail),
    '/api/complexes/24/schools': () => json(200, schools),
    '/api/complexes/24/transit': () => json(200, transit),
    ...routes,
  }
  vi.stubGlobal('fetch', vi.fn((url: string) => Promise.resolve(defaults[url]?.() ?? json(500, {}))))
}

/** 카카오맵 대신 마지막으로 받은 점, 마커, 범위를 기억하는 가짜 지도 */
function fakeMap() {
  const state = {
    pins: [] as ComplexPin[],
    onPin: (() => {}) as (id: number) => void,
    selected: null as number | null,
    markers: [] as MapMarker[],
    onMarker: (() => {}) as (id: string) => void,
    fitted: [] as { lat: number; lng: number }[][],
    created: 0,
  }
  const view: MapView = {
    setComplexes(pins, onSelect) {
      state.pins = pins
      state.onPin = onSelect
    },
    setSelectedComplex(id) {
      state.selected = id
    },
    setMarkers(markers, onSelect) {
      state.markers = markers
      state.onMarker = onSelect
    },
    fitTo(pts) {
      state.fitted.push(pts)
    },
    relayout() {},
    destroy() {},
  }
  const factory: MapFactory = () => {
    state.created += 1
    return Promise.resolve(view)
  }
  return { state, factory }
}

/** 지금 주소를 화면에 적어 둬서 테스트가 이동을 확인할 수 있게 한다 */
function CurrentPath() {
  return <span data-testid="path">{useLocation().pathname}</span>
}

function renderApp(factory: MapFactory, path = '/') {
  render(
    <MemoryRouter initialEntries={[path]}>
      <AppRoutes mapFactory={factory} />
      <CurrentPath />
    </MemoryRouter>,
  )
}

const kinds = (markers: MapMarker[]) => markers.map((marker) => marker.kind)

describe('MapShell', () => {
  it('첫 화면은 모든 단지를 점으로 찍고 범위를 맞춘다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()

    renderApp(factory)

    await vi.waitFor(() => expect(state.pins).toHaveLength(2))
    expect(state.fitted).toEqual([state.pins])
    expect(state.markers).toEqual([])
    expect(screen.getByRole('heading', { name: '동네 리포트' })).toBeInTheDocument()
    expect(screen.getByLabelText('단지명이나 주소')).toBeInTheDocument()
  })

  it('점을 누르면 그 단지 리포트로 가고, 주변 학교와 역을 표시한다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory)
    await vi.waitFor(() => expect(state.pins).toHaveLength(2))

    act(() => state.onPin(24))

    expect(screen.getByTestId('path')).toHaveTextContent('/report/24')
    await vi.waitFor(() => expect(kinds(state.markers)).toEqual(['complex', 'school', 'school', 'station']))
    expect(state.selected).toBe(24)
    expect(await screen.findByRole('heading', { name: '래미안하이어스' })).toBeInTheDocument()
    expect(state.created).toBe(1)
  })

  it('리포트 주소로 바로 열어도 지도와 주변 표시가 함께 나온다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()

    renderApp(factory, '/report/24')

    await vi.waitFor(() => expect(state.markers).toHaveLength(4))
    expect(state.fitted.at(-1)).toEqual(state.markers)
    expect(screen.getByRole('button', { name: '버스' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('버튼으로 시설 표시를 켜고 끈다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory, '/report/24')
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    await userEvent.click(screen.getByRole('button', { name: '버스' }))
    expect(kinds(state.markers).filter((kind) => kind === 'bus')).toHaveLength(2)

    await userEvent.click(screen.getByRole('button', { name: '학교' }))
    expect(kinds(state.markers)).not.toContain('school')
  })

  it('표시를 누르면 지도 위 칸에 이름과 직선거리를 보여준다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory, '/report/24')
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    const school = state.markers.find((marker) => marker.label === '산본초등학교')
    act(() => state.onMarker(school!.id))

    expect(screen.getByText('초등학교 · 약 300m (직선거리)')).toBeInTheDocument()
  })

  it('처음으로 돌아가면 주변 표시를 지우고 모든 단지를 다시 보여준다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory, '/report/24')
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    await userEvent.click(await screen.findByRole('link', { name: '← 처음으로' }))

    expect(screen.getByTestId('path')).toHaveTextContent(/^\/$/)
    expect(state.markers).toEqual([])
    expect(state.selected).toBeNull()
    expect(state.fitted.at(-1)).toEqual(state.pins)
  })

  it('지도를 불러오지 못해도 검색과 리포트는 쓸 수 있다', async () => {
    mockApi({})
    renderApp(() => Promise.reject(new Error('SDK 실패')), '/report/24')

    expect(await screen.findByText('지도를 불러오지 못했어요')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: '래미안하이어스' })).toBeInTheDocument()
    expect(screen.getByLabelText('단지명이나 주소')).toBeInTheDocument()
  })

  it('단지 좌표가 없으면 주변 표시 없이 안내한다', async () => {
    mockApi({ '/api/complexes/24': () => json(200, { ...detail, location: null }) })
    const { state, factory } = fakeMap()

    renderApp(factory, '/report/24')

    expect(await screen.findByText('단지 위치를 아직 확인하지 못해 지도에 표시하지 못했어요')).toBeInTheDocument()
    expect(state.markers).toEqual([])
  })

  it('학교 정보만 실패하면 학교 없이 표시한다', async () => {
    mockApi({ '/api/complexes/24/schools': () => json(500, {}) })
    const { state, factory } = fakeMap()

    renderApp(factory, '/report/24')

    expect(await screen.findByText('학교 정보를 불러오지 못해 학교는 표시하지 않았어요')).toBeInTheDocument()
    await vi.waitFor(() => expect(kinds(state.markers)).toEqual(['complex', 'station']))
  })

  it('예전 지도 주소로 열면 리포트 주소로 바꾼다', async () => {
    mockApi({})
    const { factory } = fakeMap()

    renderApp(factory, '/report/24/map')

    expect(screen.getByTestId('path')).toHaveTextContent('/report/24')
    expect(screen.getByTestId('path')).not.toHaveTextContent('/map')
  })

  it('휴대폰에서 아래 카드 손잡이를 누르면 펴지고 다시 누르면 접힌다', async () => {
    mockApi({})
    const { factory } = fakeMap()
    renderApp(factory, '/report/24')

    const handle = await screen.findByRole('button', { name: '리포트 전체 보기' })
    expect(handle).toHaveAttribute('aria-expanded', 'false')

    await userEvent.click(handle)
    expect(screen.getByRole('button', { name: '리포트 접기' })).toHaveAttribute('aria-expanded', 'true')

    await userEvent.click(screen.getByRole('button', { name: '리포트 접기' }))
    expect(screen.getByRole('button', { name: '리포트 전체 보기' })).toBeInTheDocument()
  })
})
