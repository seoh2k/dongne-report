import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import type { PopularComplex } from '../api/complexes'
import { rememberRecent } from '../hooks/useRecentComplexes'
import { HomePanel } from './HomePanel'

const popular: PopularComplex[] = [
  { id: 71, name: '율곡', dongName: '금정동', roadAddress: '광정로 25', buildYear: 1994, tradeCount: 58 },
  { id: 14, name: '래미안하이어스', dongName: '산본동', roadAddress: '금산로 91', buildYear: 2010, tradeCount: 41 },
]

/** 인기 단지 응답을 정한다. 지원 지역(/api/coverage)은 따로 정하지 않으면 군포시로 답한다 */
function mockPopular(status: number, body: unknown, coverage: unknown = { label: '군포시', regions: ['경기도 군포시'] }) {
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string) =>
      Promise.resolve(
        url === '/api/coverage'
          ? Response.json(coverage)
          : new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }),
      ),
    ),
  )
}

function renderPanel() {
  render(
    <MemoryRouter>
      <HomePanel />
    </MemoryRouter>,
  )
}

afterEach(() => {
  window.localStorage.clear()
})

describe('HomePanel', () => {
  it('사용 방법 세 단계를 보여준다', () => {
    mockPopular(200, [])

    renderPanel()

    expect(screen.getByRole('heading', { name: '이렇게 써요' })).toBeInTheDocument()
    expect(screen.getByText('단지를 찾아요')).toBeInTheDocument()
    expect(screen.getByText('함께 살펴봐요')).toBeInTheDocument()
  })

  it('최근 거래가 많은 단지를 순위와 거래 수로 보여주고 리포트로 연결한다', async () => {
    mockPopular(200, popular)

    renderPanel()

    const first = await screen.findByRole('link', { name: /율곡/ })
    expect(first).toHaveAttribute('href', '/report/71')
    expect(screen.getByText('거래 58건')).toBeInTheDocument()
    expect(screen.getByText('금정동 · 광정로 25')).toBeInTheDocument()
  })

  it('거래 많은 단지를 불러오지 못하면 그 칸만 감춘다', async () => {
    mockPopular(500, {})

    renderPanel()

    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(screen.queryByRole('heading', { name: '최근 3개월 거래가 많은 단지' })).not.toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '이렇게 써요' })).toBeInTheDocument()
  })

  it('최근 본 단지는 이 브라우저에 저장된 순서대로 보여주고 지울 수 있다', async () => {
    mockPopular(200, [])
    rememberRecent({ id: 14, name: '래미안하이어스', address: '경기도 군포시 금산로 91' })
    rememberRecent({ id: 43, name: '대원칸타빌', address: '경기도 군포시 당정역로38번길 3' })
    rememberRecent({ id: 14, name: '래미안하이어스', address: '경기도 군포시 금산로 91' })

    renderPanel()

    const links = screen.getAllByRole('link').map((link) => link.getAttribute('href'))
    expect(links).toEqual(['/report/14', '/report/43'])

    await userEvent.click(screen.getByRole('button', { name: '지우기' }))
    expect(screen.queryByRole('heading', { name: '최근 본 단지' })).not.toBeInTheDocument()
    expect(window.localStorage.getItem('dongne.recentComplexes')).toBeNull()
  })

  it('저장된 값이 깨져 있어도 화면은 그대로 보여준다', () => {
    mockPopular(200, [])
    window.localStorage.setItem('dongne.recentComplexes', '{깨진 값')

    renderPanel()

    expect(screen.queryByRole('heading', { name: '최근 본 단지' })).not.toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '이렇게 써요' })).toBeInTheDocument()
  })

  it('서버가 알려 준 지원 지역을 안내한다', async () => {
    mockPopular(200, [], { label: '서울, 군포시', regions: [] })

    renderPanel()

    expect(await screen.findByText('현재 서울, 군포시 아파트만 지원해요')).toBeInTheDocument()
  })

  it('수집한 지역이 없으면 지원 지역 안내를 숨긴다', async () => {
    mockPopular(200, [], { label: null, regions: [] })

    renderPanel()

    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(screen.queryByText(/아파트만 지원해요/)).not.toBeInTheDocument()
  })
})
