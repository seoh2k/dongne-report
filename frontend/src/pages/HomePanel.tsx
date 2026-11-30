import { useEffect, useState } from 'react'
import { Link } from 'react-router'

import { getPopularComplexes, type PopularComplex } from '../api/complexes'
import { useCoverageNotice } from '../hooks/useCoverage'
import { useRecentComplexes } from '../hooks/useRecentComplexes'

const STEPS = [
  { title: '단지를 찾아요', body: '단지명이나 주소로 검색하거나, 지도에서 단지를 눌러요.' },
  { title: '한 장으로 봐요', body: '최근 3년 실거래가, 가까운 학교, 지하철과 버스를 모아서 보여줘요.' },
  { title: '함께 살펴봐요', body: '공유 버튼으로 가족이나 친구에게 리포트를 보내요.' },
]

/**
 * 단지를 고르기 전 왼쪽 패널. 사용 방법, 최근 본 단지, 최근 거래가 많은 단지를 보여준다.
 * 휴대폰에서는 지도만 보여주므로 감춘다(CSS, 결정 008).
 */
export function HomePanel() {
  const recent = useRecentComplexes()
  const coverageNotice = useCoverageNotice()
  const [popular, setPopular] = useState<PopularComplex[] | null>(null)
  const [popularFailed, setPopularFailed] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    getPopularComplexes(controller.signal)
      .then(setPopular)
      .catch(() => {
        if (!controller.signal.aborted) {
          setPopularFailed(true)
        }
      })
    return () => controller.abort()
  }, [])

  return (
    <div className="home-panel">
      <section className="home-hero">
        <h1>우리 동네 아파트, 한 장으로 살펴봐요</h1>
        <p className="muted">실거래가와 학교, 교통을 한곳에 모았어요.</p>
      </section>

      <section className="home-card" aria-labelledby="home-steps">
        <h2 id="home-steps">이렇게 써요</h2>
        <ol className="home-steps">
          {STEPS.map((step, index) => (
            <li key={step.title}>
              <span className="home-step-number" aria-hidden="true">
                {index + 1}
              </span>
              <span>
                <strong>{step.title}</strong>
                <span className="muted">{step.body}</span>
              </span>
            </li>
          ))}
        </ol>
      </section>

      {recent.items.length > 0 && (
        <section className="home-card" aria-labelledby="home-recent">
          <div className="home-card-title">
            <h2 id="home-recent">최근 본 단지</h2>
            <button type="button" className="text-button" onClick={recent.clear}>
              지우기
            </button>
          </div>
          <ul className="home-list">
            {recent.items.map((item) => (
              <li key={item.id}>
                <Link to={`/report/${item.id}`} className="home-list-item">
                  <span className="home-list-name">{item.name}</span>
                  <span className="muted">{item.address}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      {!popularFailed && popular !== null && popular.length > 0 && (
        <section className="home-card" aria-labelledby="home-popular">
          <h2 id="home-popular">최근 3개월 거래가 많은 단지</h2>
          <ol className="home-list home-ranking">
            {popular.map((item, index) => (
              <li key={item.id}>
                <Link to={`/report/${item.id}`} className="home-list-item">
                  <span className="home-rank" aria-hidden="true">
                    {index + 1}
                  </span>
                  <span className="home-list-text">
                    <span className="home-list-name">{item.name}</span>
                    <span className="muted">{[item.dongName, item.roadAddress].filter(Boolean).join(' · ')}</span>
                  </span>
                  <span className="home-badge">거래 {item.tradeCount.toLocaleString('ko-KR')}건</span>
                </Link>
              </li>
            ))}
          </ol>
        </section>
      )}

      {coverageNotice && <p className="muted footnote">{coverageNotice}</p>}
    </div>
  )
}
