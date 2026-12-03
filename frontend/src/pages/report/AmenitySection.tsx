import { useEffect, useState } from 'react'

import { getAmenities, type AmenityCategory, type AmenityReport, type SpecialtyKey } from '../../api/complexes'
import { formatDate, formatDistance, formatParkArea } from './format'

type Outcome = { key: string; report: AmenityReport } | { key: string; error: true }

const SPECIALTY_LABELS: Record<SpecialtyKey, string> = {
  INTERNAL_PEDIATRIC: '내과·소아과',
  ENT: '이비인후과',
  DENTAL: '치과',
}

/**
 * 주변 생활시설(직선거리, 결정 012). 종류마다 500m 안 개수와 1km 안에서 가장 가까운 곳을 보여준다.
 * 평가 없이 개수와 거리만 쓴다.
 */
export function AmenitySection({ complexId }: { complexId: number }) {
  const [attempt, setAttempt] = useState(0)
  const [outcome, setOutcome] = useState<Outcome | null>(null)
  const key = `${complexId}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    getAmenities(complexId, controller.signal)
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
    <section className="report-section" aria-labelledby="amenity-heading">
      <h2 id="amenity-heading">생활시설 (직선거리)</h2>
      <div aria-live="polite">
        {current === null && <p className="muted">불러오는 중…</p>}
        {current && 'error' in current && (
          <div className="section-error">
            <p className="error">생활시설 정보를 불러오지 못했어요</p>
            <button type="button" className="text-button" onClick={() => setAttempt((n) => n + 1)}>
              다시 시도
            </button>
          </div>
        )}
      </div>
      {current && 'report' in current && <AmenityBody report={current.report} />}
    </section>
  )
}

function AmenityBody({ report }: { report: AmenityReport }) {
  if (!report.located) {
    return <p className="muted">단지 위치를 아직 확인하지 못해 거리를 계산할 수 없어요</p>
  }
  const storeReady = report.storeBaseDate !== null
  const sources = [
    report.storeBaseDate ? `병·의원, 약국, 편의점 · 소상공인시장진흥공단 상가정보 ${formatDate(report.storeBaseDate)} 기준` : null,
    report.parkBaseDate ? `공원 · 전국도시공원정보 ${formatDate(report.parkBaseDate)} 기준` : null,
  ].filter((text): text is string => text !== null)

  return (
    <>
      <dl className="fact-list">
        <Row label="병·의원" category={report.clinic} ready={storeReady} showSpecialties />
        <Row label="약국" category={report.pharmacy} ready={storeReady} />
        <Row label="편의점" category={report.convenience} ready={storeReady} />
        <Row label="공원" category={report.park} ready={report.parkBaseDate !== null} />
      </dl>
      {sources.length > 0 && <p className="muted source-note">{sources.join(' · ')}</p>}
    </>
  )
}

function Row({
  label,
  category,
  ready,
  showSpecialties = false,
}: {
  label: string
  category: AmenityCategory
  ready: boolean
  showSpecialties?: boolean
}) {
  return (
    <div className="fact-row">
      <dt>{label}</dt>
      <dd>
        <CategoryBody label={label} category={category} ready={ready} showSpecialties={showSpecialties} />
      </dd>
    </div>
  )
}

function CategoryBody({
  label,
  category,
  ready,
  showSpecialties,
}: {
  label: string
  category: AmenityCategory
  ready: boolean
  showSpecialties: boolean
}) {
  if (!ready) {
    return <span className="muted">{label} 자료를 아직 준비하지 못했어요</span>
  }
  const { countWithin500m, nearest } = category
  if (countWithin500m === 0 && nearest === null) {
    return <span className="muted">1km 안에 {label} 기록이 없어요</span>
  }
  const specialties =
    showSpecialties && countWithin500m > 0
      ? category.specialties.map((s) => `${SPECIALTY_LABELS[s.key]} ${s.count}`).join(' · ')
      : null
  return (
    <ul>
      <li>
        <span>{countWithin500m > 0 ? `${countWithin500m}곳 (500m 안)` : '500m 안에는 기록이 없어요'}</span>
      </li>
      {specialties && (
        <li>
          <span className="muted">{specialties}</span>
        </li>
      )}
      {nearest && (
        <li>
          <span>
            <span className="muted">가장 가까운 곳</span> {nearest.name}
            {nearest.detail && <span className="muted"> {parkDetail(nearest.detail, nearest.areaM2)}</span>}
          </span>
          <span className="fact-distance">{formatDistance(nearest.distanceM)}</span>
        </li>
      )}
    </ul>
  )
}

/** "(근린공원 · 1.3만㎡)", 면적을 모르면 "(근린공원)" */
function parkDetail(type: string, areaM2: number | null): string {
  return areaM2 === null ? `(${type})` : `(${type} · ${formatParkArea(areaM2)})`
}
