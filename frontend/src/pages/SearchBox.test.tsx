import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'

import type { ComplexSearchResult } from '../api/complexes'
import { SearchBox } from './SearchBox'

const hyers: ComplexSearchResult = {
  id: 24,
  name: '래미안하이어스',
  regionName: '군포시',
  dongName: '산본동',
  roadAddress: '금산로 91',
  buildYear: 2010,
}

/** 검색 응답을 정한다. 지원 지역(/api/coverage)은 군포시로 답하고, 돌려주는 목록에는 검색 요청만 담는다 */
function mockFetch(status: number, body: unknown) {
  const searchCalls: string[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string) => {
      if (url === '/api/coverage') {
        return Promise.resolve(Response.json({ label: '군포시', regions: ['경기도 군포시'] }))
      }
      searchCalls.push(url)
      return Promise.resolve(
        new Response(JSON.stringify(body), {
          status,
          headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
        }),
      )
    }),
  )
  return searchCalls
}

async function typeQuery(text: string) {
  render(
    <MemoryRouter>
      <SearchBox />
    </MemoryRouter>,
  )
  await userEvent.type(screen.getByLabelText('단지명이나 주소'), text)
}

describe('SearchBox', () => {
  it('한 글자면 안내만 보여주고 요청하지 않는다', async () => {
    const searchCalls = mockFetch(200, [])

    await typeQuery('래')

    expect(screen.getByText('두 글자 이상 입력해 주세요.')).toBeInTheDocument()
    await new Promise((resolve) => setTimeout(resolve, 400))
    expect(searchCalls).toHaveLength(0)
  })

  it('검색 결과를 동, 도로명, 준공연도와 함께 보여주고 리포트로 연결한다', async () => {
    const searchCalls = mockFetch(200, [hyers])

    await typeQuery('래미안')

    const link = await screen.findByRole('link', { name: /래미안하이어스/ })
    expect(link).toHaveAttribute('href', '/report/24')
    expect(screen.getByText('군포시 산본동 · 금산로 91 · 2010년 준공')).toBeInTheDocument()
    expect(searchCalls).toHaveLength(1)
    expect(searchCalls[0]).toContain('query=%EB%9E%98%EB%AF%B8%EC%95%88')
  })

  it('결과가 없으면 서버가 알려 준 지원 지역을 안내한다', async () => {
    mockFetch(200, [])

    await typeQuery('없는단지')

    expect(await screen.findByText('검색 결과가 없어요. 현재 군포시 아파트만 지원해요.')).toBeInTheDocument()
  })

  it('결과가 10개로 꽉 차면 더 자세히 입력하라고 안내한다', async () => {
    mockFetch(200, Array.from({ length: 10 }, (_, i) => ({ ...hyers, id: i + 1, name: `단지${i + 1}` })))

    await typeQuery('산본동')

    expect(await screen.findByText('찾는 단지가 없으면 더 자세히 입력해 보세요.')).toBeInTheDocument()
  })

  it('400 오류는 서버가 보낸 안내 문구를 보여준다', async () => {
    mockFetch(400, { status: 400, detail: '검색어는 50자 이하로 입력해 주세요.' })

    await typeQuery('아주긴검색어')

    expect(await screen.findByText('검색어는 50자 이하로 입력해 주세요.')).toBeInTheDocument()
  })

  it('서버 오류는 내부 내용 대신 일반 안내를 보여준다', async () => {
    mockFetch(500, { status: 500, detail: '내부 오류 내용' })

    await typeQuery('래미안')

    expect(await screen.findByText('잠시 후 다시 시도해 주세요.')).toBeInTheDocument()
    expect(screen.queryByText('내부 오류 내용')).not.toBeInTheDocument()
  })
})
