import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import type { ComplexDetail, Trade, TradeReport } from '../api/complexes'
import { ReportPage } from './ReportPage'

const detail: ComplexDetail = {
  id: 24,
  name: '래미안하이어스',
  roadAddress: '경기도 군포시 금산로 91',
  buildYear: 2010,
  householdCount: null,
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

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}

/** 주소에 따라 다른 응답을 준다. 응답은 함수로 받아 요청마다 새 Response를 만든다. */
function mockApi(routes: Record<string, () => Response>) {
  const fetchMock = vi.fn((url: string) => {
    const handler = routes[url]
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

  it('주소의 단지 ID가 숫자가 아니면 요청하지 않는다', () => {
    const fetchMock = mockApi({})

    renderAt('/report/abc')

    expect(screen.getByRole('heading', { name: '페이지를 찾을 수 없어요' })).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })
})
