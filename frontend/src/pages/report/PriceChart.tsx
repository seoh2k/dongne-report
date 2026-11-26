import type { Trade } from '../../api/complexes'
import { dateTicks, priceAxis, toDayNumber } from './chartScale'
import { formatDate, formatManwon } from './format'

/** 화면 설계: 거래가 2건 미만이면 차트 대신 목록만 보여준다. */
export const MIN_CHART_TRADES = 2

// viewBox 좌표. 실제 크기는 CSS로 화면 폭에 맞춰 늘어난다.
const WIDTH = 360
const HEIGHT = 200
const PADDING = { top: 12, right: 12, bottom: 24, left: 52 }
const PLOT_WIDTH = WIDTH - PADDING.left - PADDING.right
const PLOT_HEIGHT = HEIGHT - PADDING.top - PADDING.bottom

/**
 * 가격 추이 차트. 거래 한 건을 점 하나로 그린다(결정: 직접 SVG, 점만).
 * 가로축은 조회 기간 전체(3년)라서 거래가 없던 기간도 빈 칸으로 보인다.
 * 점은 반투명이라 같은 날 비슷한 가격의 거래가 겹치면 진하게 보인다.
 */
export function PriceChart({
  trades,
  period,
  areaGroup,
}: {
  trades: Trade[]
  period: { from: string; to: string }
  areaGroup: number
}) {
  if (trades.length < MIN_CHART_TRADES) {
    return null
  }

  const startDay = toDayNumber(period.from)
  const endDay = toDayNumber(period.to)
  const amounts = trades.map((trade) => trade.amountManwon)
  const axis = priceAxis(Math.min(...amounts), Math.max(...amounts))

  const x = (day: number) => PADDING.left + ((day - startDay) / Math.max(endDay - startDay, 1)) * PLOT_WIDTH
  const y = (manwon: number) =>
    PADDING.top + PLOT_HEIGHT - ((manwon - axis.min) / (axis.max - axis.min)) * PLOT_HEIGHT

  // 표 형태의 같은 자료(거래 목록)가 바로 아래에 있으므로, 화면 읽기 프로그램에는 요약만 읽어 준다.
  const summary =
    `${areaGroup}㎡ 가격 추이 차트. ${formatDate(period.from)}부터 ${formatDate(period.to)}까지 ` +
    `거래 ${trades.length}건, ${formatManwon(Math.min(...amounts))}에서 ${formatManwon(Math.max(...amounts))} 사이`

  return (
    <svg className="price-chart" viewBox={`0 0 ${WIDTH} ${HEIGHT}`} role="img" aria-label={summary}>
      {axis.ticks.map((value) => (
        <g key={value}>
          <line className="chart-grid" x1={PADDING.left} x2={WIDTH - PADDING.right} y1={y(value)} y2={y(value)} />
          <text className="chart-label" x={PADDING.left - 6} y={y(value)} textAnchor="end" dominantBaseline="middle">
            {formatManwon(value)}
          </text>
        </g>
      ))}

      {dateTicks(period.from, period.to).map((tick) => (
        <text
          key={tick.day}
          className="chart-label"
          x={x(tick.day)}
          y={HEIGHT - 6}
          textAnchor="middle"
        >
          {tick.label}
        </text>
      ))}

      <line
        className="chart-axis"
        x1={PADDING.left}
        x2={WIDTH - PADDING.right}
        y1={PADDING.top + PLOT_HEIGHT}
        y2={PADDING.top + PLOT_HEIGHT}
      />

      {trades.map((trade, index) => (
        <circle
          key={`${trade.dealDate}-${index}`}
          className="chart-dot"
          cx={x(toDayNumber(trade.dealDate))}
          cy={y(trade.amountManwon)}
          r={3.5}
        >
          <title>
            {formatDate(trade.dealDate)} {formatManwon(trade.amountManwon)}
            {trade.floor === null ? '' : ` ${trade.floor}층`}
          </title>
        </circle>
      ))}
    </svg>
  )
}
