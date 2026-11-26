import { useEffect, useState } from 'react'

import { getTrades, type TradeReport } from '../../api/complexes'
import { ApiError } from '../../api/http'
import { formatArea, formatDate, formatManwon } from './format'
import { PriceChart } from './PriceChart'

/** 처음에 보여줄 거래 수. 나머지는 "거래 더 보기"로 펼친다. */
export const INITIAL_TRADE_COUNT = 10

/** 어떤 요청(단지, 면적, 재시도 횟수)의 응답인지 함께 기억한다. */
type Outcome = { key: string; report: TradeReport } | { key: string; error: string }

export function TradeSection({ complexId }: { complexId: number }) {
  // null이면 서버가 거래가 가장 많은 면적을 고른다.
  const [requestedArea, setRequestedArea] = useState<number | null>(null)
  const [attempt, setAttempt] = useState(0)
  const [outcome, setOutcome] = useState<Outcome | null>(null)
  // 면적 탭은 다른 면적을 불러오는 동안에도 그대로 보여준다. 탭이 깜빡이지 않게 하려는 것이다.
  const [tabs, setTabs] = useState<TradeReport['areaGroups']>([])
  const [expanded, setExpanded] = useState(false)

  const key = `${complexId}|${requestedArea ?? ''}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    getTrades(complexId, requestedArea, controller.signal)
      .then((report) => {
        setOutcome({ key, report })
        setTabs(report.areaGroups)
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }
        // 실거래 항목의 오류 문구는 화면 설계에서 정한 하나로 통일한다.
        const message = error instanceof ApiError && error.status === 404
          ? '단지를 찾을 수 없어요.'
          : '실거래가를 불러오지 못했어요'
        setOutcome({ key, error: message })
      })
    return () => controller.abort()
  }, [complexId, requestedArea, key])

  const current = outcome?.key === key ? outcome : null
  const report = current && 'report' in current ? current.report : null
  const errorMessage = current && 'error' in current ? current.error : null
  const selectedArea = requestedArea ?? report?.selectedAreaGroup ?? null

  function selectArea(area: number) {
    setRequestedArea(area)
    setExpanded(false)
  }

  return (
    <section className="report-section" aria-labelledby="trade-heading">
      <h2 id="trade-heading">실거래가 (최근 3년)</h2>

      {tabs.length > 0 && (
        <div className="area-tabs" role="tablist" aria-label="전용면적">
          {tabs.map(({ areaGroup, count }) => (
            <button
              key={areaGroup}
              type="button"
              role="tab"
              aria-selected={areaGroup === selectedArea}
              className="area-tab"
              onClick={() => selectArea(areaGroup)}
            >
              {areaGroup}㎡<span className="visually-hidden"> {count}건</span>
            </button>
          ))}
        </div>
      )}

      <div aria-live="polite">
        {current === null && <p className="muted">불러오는 중…</p>}
        {errorMessage && (
          <div className="section-error">
            <p className="error">{errorMessage}</p>
            <button type="button" className="text-button" onClick={() => setAttempt((n) => n + 1)}>
              다시 시도
            </button>
          </div>
        )}
      </div>

      {report && <TradeBody report={report} expanded={expanded} onExpand={() => setExpanded(true)} />}
    </section>
  )
}

function TradeBody({
  report,
  expanded,
  onExpand,
}: {
  report: TradeReport
  expanded: boolean
  onExpand: () => void
}) {
  if (report.areaGroups.length === 0) {
    return <p className="muted">최근 3년 거래 기록이 없어요</p>
  }
  if (report.trades.length === 0) {
    return <p className="muted">선택한 면적은 최근 3년 거래 기록이 없어요</p>
  }

  const visible = expanded ? report.trades : report.trades.slice(0, INITIAL_TRADE_COUNT)
  const hiddenCount = report.trades.length - visible.length

  return (
    <>
      {report.period && report.selectedAreaGroup !== null && (
        <PriceChart trades={report.trades} period={report.period} areaGroup={report.selectedAreaGroup} />
      )}
      {report.priceRange && (
        <p className="price-range">
          최근 3년{' '}
          <strong>
            {formatManwon(report.priceRange.minManwon)} ~ {formatManwon(report.priceRange.maxManwon)}
          </strong>
        </p>
      )}
      <table className="trade-table">
        <thead>
          <tr>
            <th scope="col">계약일</th>
            <th scope="col">금액</th>
            <th scope="col">전용면적</th>
            <th scope="col">층</th>
          </tr>
        </thead>
        <tbody>
          {visible.map((trade, index) => (
            <tr key={`${trade.dealDate}-${index}`}>
              <td>{formatDate(trade.dealDate)}</td>
              <td className="trade-amount">{formatManwon(trade.amountManwon)}</td>
              <td>{formatArea(trade.exclusiveArea)}</td>
              <td>{trade.floor === null ? '-' : `${trade.floor}층`}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {hiddenCount > 0 && (
        <button type="button" className="text-button more-button" onClick={onExpand}>
          거래 더 보기 ({hiddenCount}건)
        </button>
      )}
      {report.baseDate && (
        <p className="muted source-note">국토교통부 실거래가 · {formatDate(report.baseDate)} 기준</p>
      )}
    </>
  )
}
