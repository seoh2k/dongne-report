import { useEffect, useState } from 'react'

import { getSchools, type NearbySchool, type SchoolReport } from '../../api/complexes'
import { formatDate, formatDistance } from './format'

type Outcome = { key: string; report: SchoolReport } | { key: string; error: true }

const LEVELS: { key: 'elementary' | 'middle' | 'high'; label: string }[] = [
  { key: 'elementary', label: '초' },
  { key: 'middle', label: '중' },
  { key: 'high', label: '고' },
]

/** 가까운 학교(직선거리). 배정 학교가 아니라는 안내를 항상 함께 보여준다. */
export function SchoolSection({ complexId }: { complexId: number }) {
  const [attempt, setAttempt] = useState(0)
  const [outcome, setOutcome] = useState<Outcome | null>(null)
  const key = `${complexId}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    getSchools(complexId, controller.signal)
      .then((report) => setOutcome({ key, report }))
      .catch(() => {
        if (!controller.signal.aborted) {
          setOutcome({ key, error: true })
        }
      })
    return () => controller.abort()
  }, [complexId, key])

  const current = outcome?.key === key ? outcome : null

  return (
    <section className="report-section" aria-labelledby="school-heading">
      <h2 id="school-heading">가까운 학교 (직선거리)</h2>
      <div aria-live="polite">
        {current === null && <p className="muted">불러오는 중…</p>}
        {current && 'error' in current && (
          <div className="section-error">
            <p className="error">학교 정보를 불러오지 못했어요</p>
            <button type="button" className="text-button" onClick={() => setAttempt((n) => n + 1)}>
              다시 시도
            </button>
          </div>
        )}
      </div>
      {current && 'report' in current && <SchoolBody report={current.report} />}
    </section>
  )
}

function SchoolBody({ report }: { report: SchoolReport }) {
  if (report.baseDate === null) {
    return <p className="muted">학교 자료를 아직 준비하지 못했어요</p>
  }
  if (!report.located) {
    return <p className="muted">단지 위치를 아직 확인하지 못해 거리를 계산할 수 없어요</p>
  }
  const isEmpty = LEVELS.every(({ key }) => report[key].length === 0)
  if (isEmpty) {
    return <p className="muted">2km 안에 학교 기록이 없어요</p>
  }

  return (
    <>
      <dl className="fact-list">
        {LEVELS.map(({ key, label }) => (
          <div key={key} className="fact-row">
            <dt>{label}</dt>
            <dd>
              {report[key].length === 0 ? (
                <span className="muted">2km 안에 없음</span>
              ) : (
                <ul>
                  {report[key].map((school: NearbySchool) => (
                    <li key={school.name}>
                      <span>{school.name}</span>
                      <span className="fact-distance">{formatDistance(school.distanceM)}</span>
                    </li>
                  ))}
                </ul>
              )}
            </dd>
          </div>
        ))}
      </dl>
      <p className="muted notice">ⓘ 배정 학교와 다를 수 있어요</p>
      <p className="muted source-note">학교 위치 · {formatDate(report.baseDate)} 기준</p>
    </>
  )
}
