import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import { AppRoutes } from '../App'
import type { ComplexDetail, ComplexMapItems, SchoolReport, TransitReport } from '../api/complexes'
import type { ClusterPin, ComplexPin, MapFactory, MapMarker, MapView, MapViewport } from '../map/mapView'

const mapItems: ComplexMapItems = {
  complexes: [
    { id: 24, name: '래미안하이어스', lat: 37.3693, lng: 126.9369 },
    { id: 43, name: '대원칸타빌', lat: 37.343, lng: 126.951 },
  ],
  clusters: [{ count: 128, lat: 37.5, lng: 127.03 }],
}

/** 지도가 알려줄 범위: 군포시 부근 */
const GUNPO_VIEW: MapViewport = { bounds: { swLat: 37.3, swLng: 126.88, neLat: 37.4, neLng: 127.0 }, level: 6 }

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
    '/api/complexes/locations': () => json(200, mapItems),
    '/api/complexes/24': () => json(200, detail),
    '/api/complexes/24/schools': () => json(200, schools),
    '/api/complexes/24/transit': () => json(200, transit),
    ...routes,
  }
  // 지도 범위 조회는 주소 뒤에 범위가 붙으므로 ? 앞까지로 찾는다.
  const fetchMock = vi.fn((url: string) => Promise.resolve(defaults[url.split('?')[0]]?.() ?? json(500, {})))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

/** 카카오맵 대신 마지막으로 받은 점, 마커, 범위를 기억하는 가짜 지도 */
function fakeMap() {
  const state = {
    pins: [] as ComplexPin[],
    onPin: (() => {}) as (id: number) => void,
    clusters: [] as ClusterPin[],
    onCluster: (() => {}) as (cluster: ClusterPin) => void,
    zoomedAt: [] as { lat: number; lng: number }[],
    idle: null as ((viewport: MapViewport) => void) | null,
    selected: null as number | null,
    markers: [] as MapMarker[],
    onMarker: (() => {}) as (id: string) => void,
    fitted: [] as { lat: number; lng: number }[][],
    created: 0,
  }
  const view: MapView = {
    onIdle(listener) {
      state.idle = listener
      // 실제 지도처럼 만들어지자마자 한 번 알려준다.
      listener(GUNPO_VIEW)
    },
    setClusters(clusters, onSelect) {
      state.clusters = clusters
      state.onCluster = onSelect
    },
    zoomInAt(point) {
      state.zoomedAt.push(point)
    },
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
  it('첫 화면은 수도권 본토와 강화도·영종도까지 맞추고, 보이는 범위의 단지와 묶음 숫자를 그린다', async () => {
    const fetchMock = mockApi({})
    const { state, factory } = fakeMap()

    renderApp(factory)

    await vi.waitFor(() => expect(state.pins).toHaveLength(2))
    expect(state.clusters).toEqual([{ count: 128, lat: 37.5, lng: 127.03 }])
    expect(state.fitted[0]).toEqual([
      { lat: 36.89, lng: 126.1 },
      { lat: 38.3, lng: 127.86 },
    ])
    const url = fetchMock.mock.calls.map((call) => String(call[0])).find((u) => u.includes('locations'))!
    expect(url).toContain('swLat=37.3')
    expect(url).toContain('neLng=127')
    expect(state.markers).toEqual([])
    expect(screen.getByRole('heading', { name: '우리 동네 아파트, 한 장으로 살펴봐요' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '동네 리포트 처음으로' })).toHaveAttribute('href', '/')
  })

  it('묶음 숫자를 누르면 그 자리를 확대한다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory)
    await vi.waitFor(() => expect(state.clusters).toHaveLength(1))

    act(() => state.onCluster(state.clusters[0]))

    expect(state.zoomedAt).toEqual([{ count: 128, lat: 37.5, lng: 127.03 }])
  })

  it('지도를 움직이면 새 범위의 단지를 다시 받는다', async () => {
    const fetchMock = mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory)
    await vi.waitFor(() => expect(state.pins).toHaveLength(2))
    const before = fetchMock.mock.calls.filter((call) => String(call[0]).includes('locations')).length

    act(() => state.idle!({ bounds: { swLat: 37.45, swLng: 127.0, neLat: 37.55, neLng: 127.1 }, level: 6 }))

    await vi.waitFor(() =>
      expect(fetchMock.mock.calls.filter((call) => String(call[0]).includes('locations')).length).toBe(before + 1),
    )
    expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('swLat=37.45')
  })

  it('서비스 지역 밖으로 넓게 축소하면 범위를 서울·경기 안으로 잘라서 묻는다', async () => {
    const fetchMock = mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory)
    await vi.waitFor(() => expect(state.idle).not.toBeNull())

    act(() => state.idle!({ bounds: { swLat: 33, swLng: 124, neLat: 39, neLng: 131 }, level: 13 }))

    await vi.waitFor(() => expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('swLat=36.89'))
    expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('neLng=127.86')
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

  it('처음으로 돌아가면 주변 표시를 지우고 고른 단지를 해제한다', async () => {
    mockApi({})
    const { state, factory } = fakeMap()
    renderApp(factory, '/report/24')
    await vi.waitFor(() => expect(state.markers).toHaveLength(4))

    await userEvent.click(await screen.findByRole('link', { name: '← 처음으로' }))

    expect(screen.getByTestId('path')).toHaveTextContent(/^\/$/)
    expect(state.markers).toEqual([])
    expect(state.selected).toBeNull()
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

  it('첫 화면에도 아래 카드 손잡이가 있어 안내를 펴고 접을 수 있다', async () => {
    mockApi({})
    const { factory } = fakeMap()
    renderApp(factory, '/')

    const handle = await screen.findByRole('button', { name: '안내 전체 보기' })
    expect(handle).toHaveAttribute('aria-expanded', 'false')

    await userEvent.click(handle)
    expect(screen.getByRole('button', { name: '안내 접기' })).toHaveAttribute('aria-expanded', 'true')
  })
})
