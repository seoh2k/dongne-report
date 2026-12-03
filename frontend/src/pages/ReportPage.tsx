import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'

import { getComplex, type ComplexDetail } from '../api/complexes'
import { ApiError } from '../api/http'
import { rememberRecent } from '../hooks/useRecentComplexes'
import { NotFoundPage } from './NotFoundPage'
import { AmenitySection } from './report/AmenitySection'
import { ComplexInfoSection } from './report/ComplexInfoSection'
import { ShareButton } from './report/ShareButton'
import { SchoolSection } from './report/SchoolSection'
import { TradeSection } from './report/TradeSection'
import { TransitSection } from './report/TransitSection'

/** 어떤 단지의 응답인지 함께 기억한다. notFound는 404, failed는 그 밖의 오류다. */
type DetailOutcome =
  | { id: number; detail: ComplexDetail }
  | { id: number; notFound: true }
  | { id: number; failed: true }

/**
 * 리포트. 항목마다 따로 불러와서, 한 항목이 실패해도 다른 항목은 보여준다.
 * PC는 왼쪽 패널, 휴대폰은 지도 아래서 올라오는 카드 안에 들어간다(결정 008). 지도는 바깥 틀(MapShell)이 그린다.
 */
export function ReportPage() {
  const params = useParams()
  const id = parseId(params.id)

  if (id === null) {
    return <NotFoundPage />
  }
  // 다른 단지로 이동하면 면적 선택 같은 화면 상태를 처음부터 다시 시작한다.
  return <Report key={id} id={id} />
}

function Report({ id }: { id: number }) {
  const [outcome, setOutcome] = useState<DetailOutcome | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    getComplex(id, controller.signal)
      .then((detail) => {
        setOutcome({ id, detail })
        // 첫 화면의 "최근 본 단지"에 쓴다. 이 브라우저에만 저장한다.
        rememberRecent({ id: detail.id, name: detail.name, address: detail.roadAddress })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }
        if (error instanceof ApiError && error.status === 404) {
          setOutcome({ id, notFound: true })
        } else {
          setOutcome({ id, failed: true })
        }
      })
    return () => controller.abort()
  }, [id])

  if (outcome && 'notFound' in outcome) {
    return (
      <div className="report-panel">
        <Link to="/" className="back-link">
          ← 처음으로
        </Link>
        <h1>단지를 찾을 수 없어요</h1>
        <p className="muted">주소가 바뀌었거나 없는 단지예요. 검색에서 다시 찾아 주세요.</p>
      </div>
    )
  }

  // 단지 정보를 불러오지 못하면 화면 설계에 따라 그 칸만 숨기고, 실거래가는 그대로 보여준다.
  const detail = outcome && 'detail' in outcome ? outcome.detail : null

  return (
    <div className="report-panel">
      <div className="report-topbar">
        <Link to="/" className="back-link">
          ← 처음으로
        </Link>
        {/* 공유 주소는 지금 보고 있는 화면이 아니라 언제나 리포트 주소다 */}
        <ShareButton url={`${window.location.origin}/report/${id}`} title={detail?.name} />
      </div>

      {outcome === null && <p className="muted">불러오는 중…</p>}
      {detail && <ComplexHeader detail={detail} />}
      {detail && <ComplexInfoSection info={detail.info} />}

      <TradeSection complexId={id} />
      <SchoolSection complexId={id} />
      <TransitSection complexId={id} />
      <AmenitySection complexId={id} />
    </div>
  )
}

function ComplexHeader({ detail }: { detail: ComplexDetail }) {
  const facts = [
    detail.buildYear ? `${detail.buildYear}년 준공` : null,
    detail.info?.householdCount ? `${detail.info.householdCount.toLocaleString('ko-KR')}세대` : null,
  ].filter(Boolean)

  return (
    <header className="report-header">
      <h1>{detail.name}</h1>
      <p className="muted">{detail.roadAddress}</p>
      {facts.length > 0 && <p className="muted">{facts.join(' · ')}</p>}
    </header>
  )
}

/** 주소의 단지 ID가 양의 정수가 아니면 서버에 묻지 않고 없는 페이지로 처리한다. */
function parseId(raw: string | undefined): number | null {
  if (!raw || !/^\d+$/.test(raw)) {
    return null
  }
  const id = Number(raw)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}
