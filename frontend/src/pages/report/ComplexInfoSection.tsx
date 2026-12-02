import type { ComplexInfo } from '../../api/complexes'
import { formatDate } from './format'

const NONE = '기록 없음'

/**
 * 공동주택관리정보시스템(K-apt) 단지 정보(결정 011). 리포트 맨 위 단지 정보와 함께 오므로 따로 요청하지 않는다.
 * 평가 없이 숫자와 사실만 보여준다.
 */
export function ComplexInfoSection({ info }: { info: ComplexInfo | null }) {
  return (
    <section className="report-section" aria-labelledby="complex-info-heading">
      <h2 id="complex-info-heading">단지 정보</h2>
      {info === null ? (
        <p className="muted">공동주택관리정보시스템에서 이 단지의 기록을 찾지 못했어요</p>
      ) : (
        <>
          <dl className="fact-list">
            {rows(info).map(([label, value]) => (
              <div key={label} className="fact-row">
                <dt>{label}</dt>
                <dd className={value === NONE ? 'muted' : undefined}>{value}</dd>
              </div>
            ))}
          </dl>
          <p className="muted source-note">공동주택관리정보시스템(K-apt) · {formatDate(info.baseDate)} 수집</p>
        </>
      )}
    </section>
  )
}

function rows(info: ComplexInfo): [string, string][] {
  return [
    ['세대수', info.householdCount ? `${number(info.householdCount)}세대` : NONE],
    ['동수', info.buildingCount ? `${number(info.buildingCount)}개 동` : NONE],
    ['최고층', info.topFloor ? `${info.topFloor}층` : NONE],
    ['사용승인', info.approvalDate ? formatDate(info.approvalDate) : NONE],
    ['난방', info.heating ?? NONE],
    ['복도 구조', info.hallType ?? NONE],
    ['주차', parking(info)],
  ]
}

/** "1,500대 (세대당 0.82대)". 세대수를 모르면 대수만 쓴다. */
function parking(info: ComplexInfo): string {
  if (info.parkingCount === null) {
    return NONE
  }
  const total = `${number(info.parkingCount)}대`
  if (!info.householdCount) {
    return total
  }
  const perHousehold = (info.parkingCount / info.householdCount).toFixed(2)
  return `${total} (세대당 ${perHousehold}대)`
}

function number(value: number): string {
  return value.toLocaleString('ko-KR')
}
