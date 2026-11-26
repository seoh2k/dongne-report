import { useEffect, useState } from 'react'

import { getTransit, type TransitReport } from '../../api/complexes'
import { formatDate, formatDistance } from './format'

type Outcome = { key: string; report: TransitReport } | { key: string; error: true }

/** 교통(직선거리). 지하철역 두 곳까지와 500m 안 버스정류장 요약 */
export function TransitSection({ complexId }: { complexId: number }) {
  const [attempt, setAttempt] = useState(0)
  const [outcome, setOutcome] = useState<Outcome | null>(null)
  const key = `${complexId}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    getTransit(complexId, controller.signal)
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
    <section className="report-section" aria-labelledby="transit-heading">
      <h2 id="transit-heading">교통 (직선거리)</h2>
      <div aria-live="polite">
        {current === null && <p className="muted">불러오는 중…</p>}
        {current && 'error' in current && (
          <div className="section-error">
            <p className="error">교통 정보를 불러오지 못했어요</p>
            <button type="button" className="text-button" onClick={() => setAttempt((n) => n + 1)}>
              다시 시도
            </button>
          </div>
        )}
      </div>
      {current && 'report' in current && <TransitBody report={current.report} />}
    </section>
  )
}

function TransitBody({ report }: { report: TransitReport }) {
  if (!report.located) {
    return <p className="muted">단지 위치를 아직 확인하지 못해 거리를 계산할 수 없어요</p>
  }

  const sources = [
    report.stationBaseDate ? `역 위치 · ${formatDate(report.stationBaseDate)} 기준` : null,
    report.busBaseDate ? `버스정류장 · ${formatDate(report.busBaseDate)} 수집` : null,
  ].filter((text): text is string => text !== null)

  return (
    <>
      <dl className="fact-list">
        <div className="fact-row">
          <dt>지하철</dt>
          <dd>
            <StationList report={report} />
          </dd>
        </div>
        <div className="fact-row">
          <dt>버스</dt>
          <dd>
            <BusSummary report={report} />
          </dd>
        </div>
      </dl>
      {sources.length > 0 && <p className="muted source-note">{sources.join(' · ')}</p>}
    </>
  )
}

function StationList({ report }: { report: TransitReport }) {
  if (report.stationBaseDate === null) {
    return <span className="muted">지하철역 자료를 아직 준비하지 못했어요</span>
  }
  if (report.stations.length === 0) {
    return <span className="muted">2km 안에 지하철역 기록이 없어요</span>
  }
  return (
    <ul>
      {report.stations.map((station) => (
        <li key={station.name}>
          <span>
            {station.name} <span className="muted">{station.lines.join(' · ')}</span>
          </span>
          <span className="fact-distance">{formatDistance(station.distanceM)}</span>
        </li>
      ))}
    </ul>
  )
}

function BusSummary({ report }: { report: TransitReport }) {
  if (report.busBaseDate === null) {
    return <span className="muted">버스정류장 자료를 아직 준비하지 못했어요</span>
  }
  const { countWithin500m, nearestDistanceM } = report.bus
  if (countWithin500m === 0 || nearestDistanceM === null) {
    return <span className="muted">500m 안에 버스정류장 기록이 없어요</span>
  }
  return (
    <ul>
      <li>
        <span>정류장 {countWithin500m}곳 (500m 안)</span>
      </li>
      <li>
        <span className="muted">가장 가까운 곳</span>
        <span className="fact-distance">{formatDistance(nearestDistanceM)}</span>
      </li>
    </ul>
  )
}
