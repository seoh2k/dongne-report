/** 차트 축 계산. 그리기와 분리해서 테스트하기 쉽게 둔다. */

const DAY_MS = 24 * 60 * 60 * 1000

/** "2026-09-29" → 1970-01-01부터 센 날짜 수. 시간대 영향을 받지 않게 UTC로 계산한다. */
export function toDayNumber(isoDate: string): number {
  const [year, month, day] = isoDate.split('-').map(Number)
  return Date.UTC(year, month - 1, day) / DAY_MS
}

export interface DateTick {
  day: number
  label: string
}

/**
 * 가로축 눈금. 기간 안의 1월 1일과 7월 1일에 "24.01"처럼 표시한다.
 * 3년이면 눈금이 6개쯤이라 좁은 화면에서도 글자가 겹치지 않는다.
 */
export function dateTicks(from: string, to: string): DateTick[] {
  const start = toDayNumber(from)
  const end = toDayNumber(to)
  const [fromYear] = from.split('-').map(Number)
  const [toYear] = to.split('-').map(Number)
  const ticks: DateTick[] = []
  for (let year = fromYear; year <= toYear; year++) {
    for (const month of [1, 7]) {
      const day = Date.UTC(year, month - 1, 1) / DAY_MS
      if (day >= start && day <= end) {
        ticks.push({ day, label: `${String(year % 100).padStart(2, '0')}.${String(month).padStart(2, '0')}` })
      }
    }
  }
  return ticks
}

/** 사람이 읽기 쉬운 눈금 간격(만 원). 1천만, 2천만, 2,500만, 5천만, 1억 … */
const NICE_STEPS = [500, 1000, 2000, 2500, 5000, 10000, 20000, 25000, 50000, 100000, 200000, 500000]

const MAX_PRICE_TICKS = 5

export interface PriceAxis {
  min: number
  max: number
  ticks: number[]
}

/**
 * 세로축 범위와 눈금. 0부터 시작하지 않고 거래 가격 근처만 보여준다.
 * 가격 차이가 화면에서 보이게 하려는 것이다. 범위는 눈금 간격에 맞춰 바깥으로 넓힌다.
 */
export function priceAxis(minManwon: number, maxManwon: number): PriceAxis {
  // 모든 거래가 같은 값이면 위아래로 조금 띄워서 점이 축에 붙지 않게 한다.
  const low = minManwon === maxManwon ? minManwon * 0.95 : minManwon
  const high = minManwon === maxManwon ? maxManwon * 1.05 : maxManwon

  const step =
    NICE_STEPS.find((s) => Math.ceil(high / s) - Math.floor(low / s) <= MAX_PRICE_TICKS - 1) ??
    NICE_STEPS[NICE_STEPS.length - 1]
  const min = Math.floor(low / step) * step
  const max = Math.ceil(high / step) * step

  const ticks: number[] = []
  for (let value = min; value <= max; value += step) {
    ticks.push(value)
  }
  return { min, max, ticks }
}
