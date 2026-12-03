import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import type {
  AmenityReport,
  ComplexDetail,
  SchoolReport,
  Trade,
  TradeReport,
  TransitReport,
} from '../api/complexes'
import { ReportPage } from './ReportPage'

const detail: ComplexDetail = {
  id: 24,
  name: '래미안하이어스',
  roadAddress: '경기도 군포시 금산로 91',
  buildYear: 2010,
  info: null,
  location: null,
}

function trade(dealDate: string, amountManwon: number, floor: number | null = 10): Trade {
  return { dealDate, amountManwon, exclusiveArea: 84.97, floor }
}

function report(overrides: Partial<TradeReport> = {}): TradeReport {
  return {
    period: { from: '2023-12-01', to: '2026-11-22' },
    areaGroups: [
      { areaGroup: 84, count: 3 },
      { areaGroup: 59, count: 1 },
    ],
    selectedAreaGroup: 84,
    priceRange: { minManwon: 92000, maxManwon: 111000 },
    trades: [trade('2026-09-29', 111000, 20), trade('2026-08-14', 107000, 7), trade('2025-01-02', 92000, null)],
    baseDate: '2026-11-22',
    ...overrides,
  }
}

function schools(overrides: Partial<SchoolReport> = {}): SchoolReport {
  return {
    located: true,
    elementary: [
      { name: '산본초등학교', distanceM: 312, lat: 37.37, lng: 126.93 },
      { name: '양정초등학교', distanceM: 640, lat: 37.37, lng: 126.93 },
    ],
    middle: [{ name: '산본중학교', distanceM: 1180, lat: 37.37, lng: 126.93 }],
    high: [],
    baseDate: '2026-03-20',
    ...overrides,
  }
}

function transit(overrides: Partial<TransitReport> = {}): TransitReport {
  return {
    located: true,
    stations: [
      { name: '산본역', lines: ['4호선'], distanceM: 704, lat: 37.358, lng: 126.933 },
      { name: '금정역', lines: ['1호선', '4호선'], distanceM: 1833, lat: 37.372, lng: 126.943 },
    ],
    bus: { countWithin500m: 22, nearestDistanceM: 88, stops: [] },
    stationBaseDate: '2024-12-31',
    busBaseDate: '2026-11-02',
    ...overrides,
  }
}

function amenities(overrides: Partial<AmenityReport> = {}): AmenityReport {
  const none = { countWithin500m: 0, nearest: null, specialties: [] }
  return {
    located: true,
    clinic: {
      countWithin500m: 12,
      nearest: { name: '튼튼내과의원', detail: null, areaM2: null, distanceM: 140, lat: 37.36, lng: 126.93 },
      specialties: [
        { key: 'INTERNAL_PEDIATRIC', count: 4 },
        { key: 'ENT', count: 1 },
        { key: 'DENTAL', count: 3 },
      ],
    },
    pharmacy: {
      countWithin500m: 0,
      nearest: { name: '온누리약국', detail: null, areaM2: null, distanceM: 720, lat: 37.36, lng: 126.93 },
      specialties: [],
    },
    convenience: none,
    park: {
      countWithin500m: 2,
      nearest: { name: '산본중앙공원', detail: '근린공원', areaM2: 12500, distanceM: 260, lat: 37.36, lng: 126.93 },
      specialties: [],
    },
    storeBaseDate: '2026-09-30',
    parkBaseDate: '2026-03-13',
    ...overrides,
  }
}

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}

/** 주소에 따라 다른 응답을 준다. 응답은 함수로 받아 요청마다 새 Response를 만든다. */
function mockApi(routes: Record<string, () => Response>) {
  // 학교 응답을 따로 정하지 않은 테스트는 학교가 없는 정상 응답을 받는다.
  const withDefaults: Record<string, () => Response> = {
    '/api/complexes/24/schools': () => json(200, schools({ elementary: [], middle: [], high: [] })),
    '/api/complexes/24/transit': () => json(200, transit()),
    '/api/complexes/24/amenities': () => json(200, amenities()),
    ...routes,
  }
  const fetchMock = vi.fn((url: string) => {
    const handler = withDefaults[url]
    return Promise.resolve(handler ? handler() : json(500, { detail: 'no route' }))
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/report/:id" element={<ReportPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('ReportPage', () => {
  it('단지 정보와 가장 거래가 많은 면적의 거래를 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    expect(await screen.findByRole('heading', { name: '래미안하이어스' })).toBeInTheDocument()
    expect(screen.getByText('경기도 군포시 금산로 91')).toBeInTheDocument()
    expect(screen.getByText('2010년 준공')).toBeInTheDocument()
    expect(screen.queryByText(/세대/)).not.toBeInTheDocument()

    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /84㎡/ })).toHaveAttribute('aria-selected', 'true')
    const rows = within(screen.getByRole('table')).getAllByRole('row')
    expect(rows).toHaveLength(4)
    expect(within(rows[1]).getByText('2026.09.29')).toBeInTheDocument()
    expect(within(rows[1]).getByText('11억 1천')).toBeInTheDocument()
    expect(within(rows[1]).getByText('84.97㎡')).toBeInTheDocument()
    expect(within(rows[1]).getByText('20층')).toBeInTheDocument()
    expect(screen.getByText('국토교통부 실거래가 · 2026.11.22 기준')).toBeInTheDocument()
  })

  it('거래가 2건 이상이면 가격 추이 차트를 그리고, 점마다 거래 하나다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    const chart = await screen.findByRole('img', { name: /84㎡ 가격 추이 차트/ })
    expect(chart.querySelectorAll('circle')).toHaveLength(3)
  })

  it('거래가 1건이면 차트 없이 목록만 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () =>
        json(200, report({ priceRange: { minManwon: 92000, maxManwon: 92000 }, trades: [trade('2025-01-02', 92000)] })),
    })

    renderAt('/report/24')

    expect(await screen.findByText('2025.01.02')).toBeInTheDocument()
    expect(screen.queryByRole('img', { name: /가격 추이 차트/ })).not.toBeInTheDocument()
  })

  it('면적 탭을 누르면 그 면적의 거래를 불러온다', async () => {
    const fetchMock = mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/trades?areaGroup=59': () =>
        json(200, report({
          selectedAreaGroup: 59,
          priceRange: { minManwon: 65000, maxManwon: 65000 },
          trades: [{ dealDate: '2026-03-01', amountManwon: 65000, exclusiveArea: 59.94, floor: 3 }],
        })),
    })

    renderAt('/report/24')
    await userEvent.click(await screen.findByRole('tab', { name: /59㎡/ }))

    expect(await screen.findByText('59.94㎡')).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /59㎡/ })).toHaveAttribute('aria-selected', 'true')
    expect(fetchMock).toHaveBeenCalledWith('/api/complexes/24/trades?areaGroup=59', expect.anything())
  })

  it('거래가 10건을 넘으면 거래 더 보기로 펼친다', async () => {
    const trades = Array.from({ length: 12 }, (_, i) => trade(`2026-01-${String(i + 1).padStart(2, '0')}`, 90000 + i))
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report({ trades })),
    })

    renderAt('/report/24')
    await userEvent.click(await screen.findByRole('button', { name: '거래 더 보기 (2건)' }))

    expect(within(screen.getByRole('table')).getAllByRole('row')).toHaveLength(13)
    expect(screen.queryByRole('button', { name: /거래 더 보기/ })).not.toBeInTheDocument()
  })

  it('거래가 하나도 없으면 안내 문구를 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () =>
        json(200, report({ areaGroups: [], selectedAreaGroup: null, priceRange: null, trades: [] })),
    })

    renderAt('/report/24')

    expect(await screen.findByText('최근 3년 거래 기록이 없어요')).toBeInTheDocument()
  })

  it('실거래가만 실패하면 단지 정보는 보여주고 다시 시도할 수 있다', async () => {
    let tradeCalls = 0
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => {
        tradeCalls += 1
        return tradeCalls === 1 ? json(500, { detail: '잠시 후 다시 시도해 주세요.' }) : json(200, report())
      },
    })

    renderAt('/report/24')

    expect(await screen.findByText('실거래가를 불러오지 못했어요')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '래미안하이어스' })).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
  })

  it('단지 정보만 실패하면 그 칸을 숨기고 실거래가는 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(500, { detail: '잠시 후 다시 시도해 주세요.' }),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: '래미안하이어스' })).not.toBeInTheDocument()
  })

  it('없는 단지면 찾을 수 없다고 알려준다', async () => {
    mockApi({
      '/api/complexes/999': () => json(404, { detail: '단지를 찾을 수 없어요.' }),
      '/api/complexes/999/trades': () => json(404, { detail: '단지를 찾을 수 없어요.' }),
    })

    renderAt('/report/999')

    expect(await screen.findByRole('heading', { name: '단지를 찾을 수 없어요' })).toBeInTheDocument()
  })

  it('가까운 학교를 학교급별로 직선거리와 함께 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/schools': () => json(200, schools()),
    })

    renderAt('/report/24')

    const section = (await screen.findByText('산본초등학교')).closest('section') as HTMLElement
    expect(within(section).getByText('약 300m')).toBeInTheDocument()
    expect(within(section).getByText('약 650m')).toBeInTheDocument()
    expect(within(section).getByText('약 1.2km')).toBeInTheDocument()
    expect(within(section).getByText('2km 안에 없음')).toBeInTheDocument()
    expect(within(section).getByText('ⓘ 배정 학교와 다를 수 있어요')).toBeInTheDocument()
    expect(within(section).getByText('학교 위치 · 2026.03.20 기준')).toBeInTheDocument()
  })

  it.each([
    [schools({ elementary: [], middle: [], high: [] }), '2km 안에 학교 기록이 없어요'],
    [schools({ located: false, elementary: [], middle: [] }), '단지 위치를 아직 확인하지 못해 거리를 계산할 수 없어요'],
    [schools({ baseDate: null, elementary: [], middle: [] }), '학교 자료를 아직 준비하지 못했어요'],
  ])('학교 목록이 없으면 이유에 맞는 안내를 보여준다 (%#)', async (body, message) => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/schools': () => json(200, body),
    })

    renderAt('/report/24')

    expect(await screen.findByText(message)).toBeInTheDocument()
  })

  it('학교만 실패하면 실거래가는 그대로 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/schools': () => json(500, { detail: '잠시 후 다시 시도해 주세요.' }),
    })

    renderAt('/report/24')

    expect(await screen.findByText('학교 정보를 불러오지 못했어요')).toBeInTheDocument()
    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
  })

  it('지하철역 두 곳과 500m 안 버스정류장 요약을 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    const section = (await screen.findByText('산본역')).closest('section') as HTMLElement
    expect(within(section).getByText('약 700m')).toBeInTheDocument()
    expect(within(section).getByText('1호선 · 4호선')).toBeInTheDocument()
    expect(within(section).getByText('약 1.8km')).toBeInTheDocument()
    expect(within(section).getByText('정류장 22곳 (500m 안)')).toBeInTheDocument()
    expect(within(section).getByText('약 100m')).toBeInTheDocument()
    expect(within(section).getByText('역 위치 · 2024.12.31 기준 · 버스정류장 · 2026.11.02 수집')).toBeInTheDocument()
  })

  it.each([
    [transit({ bus: { countWithin500m: 0, nearestDistanceM: null, stops: [] } }), '500m 안에 버스정류장 기록이 없어요'],
    [transit({ busBaseDate: null, bus: { countWithin500m: 0, nearestDistanceM: null, stops: [] } }), '버스정류장 자료를 아직 준비하지 못했어요'],
    [transit({ stations: [] }), '2km 안에 지하철역 기록이 없어요'],
    [transit({ stationBaseDate: null, stations: [] }), '지하철역 자료를 아직 준비하지 못했어요'],
  ])('교통 자료가 없으면 이유에 맞는 안내를 보여준다 (%#)', async (body, message) => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/transit': () => json(200, body),
    })

    renderAt('/report/24')

    expect(await screen.findByText(message)).toBeInTheDocument()
  })

  it('교통만 실패하면 다른 항목은 그대로 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/transit': () => json(500, { detail: '잠시 후 다시 시도해 주세요.' }),
    })

    renderAt('/report/24')

    expect(await screen.findByText('교통 정보를 불러오지 못했어요')).toBeInTheDocument()
    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
  })

  it('지도는 바깥 틀이 그리므로 리포트에는 지도 보기 링크가 없다', async () => {
    mockApi({ '/api/complexes/24': () => json(200, detail) })

    renderAt('/report/24')

    expect(await screen.findByRole('heading', { name: '래미안하이어스' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: '지도 보기' })).not.toBeInTheDocument()
  })

  it('리포트를 열면 최근 본 단지로 이 브라우저에 저장한다', async () => {
    window.localStorage.clear()
    mockApi({ '/api/complexes/24': () => json(200, detail) })

    renderAt('/report/24')

    await screen.findByRole('heading', { name: '래미안하이어스' })
    expect(JSON.parse(window.localStorage.getItem('dongne.recentComplexes') ?? '[]')).toEqual([
      { id: 24, name: '래미안하이어스', address: '경기도 군포시 금산로 91' },
    ])
    window.localStorage.clear()
  })

  it('주소의 단지 ID가 숫자가 아니면 요청하지 않는다', () => {
    const fetchMock = mockApi({})

    renderAt('/report/abc')

    expect(screen.getByRole('heading', { name: '페이지를 찾을 수 없어요' })).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })
  it('K-apt 단지 정보를 사실만 보여주고 없는 값은 기록 없음으로 쓴다', async () => {
    mockApi({
      '/api/complexes/24': () =>
        json(200, {
          ...detail,
          info: {
            householdCount: 1827,
            buildingCount: 21,
            topFloor: 25,
            approvalDate: '1992-09-30',
            heating: '지역난방',
            hallType: null,
            parkingCount: 1500,
            baseDate: '2026-12-02',
          },
        }),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    const section = await screen.findByRole('region', { name: '단지 정보' })
    expect(screen.getByText('2010년 준공 · 1,827세대')).toBeInTheDocument()
    expect(within(section).getByText('1,827세대')).toBeInTheDocument()
    expect(within(section).getByText('21개 동')).toBeInTheDocument()
    expect(within(section).getByText('1992.09.30')).toBeInTheDocument()
    expect(within(section).getByText('1,500대 (세대당 0.82대)')).toBeInTheDocument()
    expect(within(section).getByText('기록 없음')).toBeInTheDocument()
    expect(within(section).getByText('공동주택관리정보시스템(K-apt) · 2026.12.02 수집')).toBeInTheDocument()
  })

  it('K-apt와 연결되지 않은 단지는 기록이 없다고 안내한다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    const section = await screen.findByRole('region', { name: '단지 정보' })
    expect(within(section).getByText('공동주택관리정보시스템에서 이 단지의 기록을 찾지 못했어요')).toBeInTheDocument()
  })

  it('생활시설은 500m 안 개수, 진료과, 가장 가까운 곳을 보여준다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
    })

    renderAt('/report/24')

    const section = (await screen.findByText('튼튼내과의원')).closest('section') as HTMLElement
    expect(within(section).getByText('12곳 (500m 안)')).toBeInTheDocument()
    expect(within(section).getByText('내과·소아과 4 · 이비인후과 1 · 치과 3')).toBeInTheDocument()
    expect(within(section).getByText('500m 안에는 기록이 없어요')).toBeInTheDocument()
    expect(within(section).getByText('약 700m')).toBeInTheDocument()
    expect(within(section).getByText('1km 안에 편의점 기록이 없어요')).toBeInTheDocument()
    expect(within(section).getByText('(근린공원 · 1.3만㎡)')).toBeInTheDocument()
    expect(within(section).getByText(/상가정보 2026\.09\.30 기준/)).toBeInTheDocument()
  })

  it('생활시설 자료를 아직 넣지 않았으면 그렇게 안내한다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/amenities': () => json(200, amenities({ storeBaseDate: null, parkBaseDate: null })),
    })

    renderAt('/report/24')

    expect(await screen.findByText('병·의원 자료를 아직 준비하지 못했어요')).toBeInTheDocument()
    expect(screen.getByText('공원 자료를 아직 준비하지 못했어요')).toBeInTheDocument()
  })

  it('생활시설만 실패하면 다시 시도할 수 있다', async () => {
    mockApi({
      '/api/complexes/24': () => json(200, detail),
      '/api/complexes/24/trades': () => json(200, report()),
      '/api/complexes/24/amenities': () => json(500, { detail: '잠시 후 다시 시도해 주세요.' }),
    })

    renderAt('/report/24')

    expect(await screen.findByText('생활시설 정보를 불러오지 못했어요')).toBeInTheDocument()
    expect(await screen.findByText('9억 2천 ~ 11억 1천')).toBeInTheDocument()
  })
})
