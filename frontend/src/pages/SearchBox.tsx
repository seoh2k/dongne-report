import { useEffect, useState } from 'react'
import { Link } from 'react-router'

import { ApiError } from '../api/http'
import { SEARCH_LIMIT, searchComplexes, type ComplexSearchResult } from '../api/complexes'
import { useCoverageNotice } from '../hooks/useCoverage'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { MIN_KEYWORD_LENGTH, keywordLength } from './searchKeyword'

/** 검색어 하나에 대한 응답. 어떤 검색어의 응답인지 함께 기억한다. */
type SearchOutcome =
  | { query: string; results: ComplexSearchResult[] }
  | { query: string; error: string }

const DEBOUNCE_MS = 250

/**
 * 단지 검색창과 결과 목록. PC에서는 왼쪽 패널 맨 위, 휴대폰에서는 지도 위에 뜬다(결정 008).
 * 결과를 누르면 그 단지 리포트로 가고 검색어를 비워 목록을 닫는다.
 */
export function SearchBox() {
  const [query, setQuery] = useState('')
  const debouncedQuery = useDebouncedValue(query, DEBOUNCE_MS)
  const [outcome, setOutcome] = useState<SearchOutcome | null>(null)
  const coverageNotice = useCoverageNotice()

  const trimmed = debouncedQuery.trim()
  const isLongEnough = keywordLength(trimmed) >= MIN_KEYWORD_LENGTH

  useEffect(() => {
    if (!isLongEnough) {
      return
    }
    // 빠르게 입력하면 이전 요청의 응답이 늦게 도착해 최신 결과를 덮어쓸 수 있다.
    // 새 검색을 시작할 때 이전 요청을 취소해서 이를 막는다.
    const controller = new AbortController()
    searchComplexes(trimmed, controller.signal)
      .then((results) => setOutcome({ query: trimmed, results }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }
        const message = error instanceof ApiError ? error.message : '잠시 후 다시 시도해 주세요.'
        setOutcome({ query: trimmed, error: message })
      })
    return () => controller.abort()
  }, [trimmed, isLongEnough])

  // 로딩 여부는 따로 저장하지 않고 계산한다: 지금 검색어의 응답이 아직 없으면 로딩 중이다.
  // 입력창이 비어 있으면(결과를 고른 뒤 포함) 이전 결과를 보여주지 않는다.
  const typedLength = keywordLength(query)
  const active = typedLength > 0
  const current = active && isLongEnough && outcome?.query === trimmed ? outcome : null
  const isLoading = active && isLongEnough && current === null
  const results = current && 'results' in current ? current.results : null
  const errorMessage = current && 'error' in current ? current.error : null

  return (
    <div className="search-box">
      <label className="visually-hidden" htmlFor="complex-search">
        단지명이나 주소
      </label>
      <input
        id="complex-search"
        className="search-input"
        type="search"
        placeholder="단지명이나 주소 입력"
        autoComplete="off"
        value={query}
        onChange={(event) => setQuery(event.target.value)}
      />

      {active && (
        <div className="search-dropdown">
          <div className="search-status" aria-live="polite">
            {typedLength < MIN_KEYWORD_LENGTH && <p className="muted">두 글자 이상 입력해 주세요.</p>}
            {isLoading && <p className="muted">찾는 중…</p>}
            {errorMessage && <p className="error">{errorMessage}</p>}
            {results && results.length === 0 && (
              <p className="muted">{coverageNotice ? `검색 결과가 없어요. ${coverageNotice}.` : '검색 결과가 없어요.'}</p>
            )}
          </div>

          {results && results.length > 0 && (
            <>
              <ul className="search-results">
                {results.map((complex) => (
                  <li key={complex.id}>
                    <Link to={`/report/${complex.id}`} className="search-result" onClick={() => setQuery('')}>
                      <span className="search-result-name">{complex.name}</span>
                      <span className="search-result-meta">{describe(complex)}</span>
                    </Link>
                  </li>
                ))}
              </ul>
              {results.length >= SEARCH_LIMIT && (
                <p className="muted search-more">찾는 단지가 없으면 더 자세히 입력해 보세요.</p>
              )}
            </>
          )}
        </div>
      )}
    </div>
  )
}

function describe(complex: ComplexSearchResult): string {
  return [
    complex.regionName ? `${complex.regionName} ${complex.dongName}` : complex.dongName,
    complex.roadAddress,
    complex.buildYear ? `${complex.buildYear}년 준공` : null,
  ]
    .filter(Boolean)
    .join(' · ')
}
