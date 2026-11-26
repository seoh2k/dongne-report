import { describe, expect, it } from 'vitest'

import { dateTicks, priceAxis, toDayNumber } from './chartScale'

describe('toDayNumber', () => {
  it('하루 차이는 1이다', () => {
    expect(toDayNumber('2026-03-01') - toDayNumber('2026-02-28')).toBe(1)
  })
})

describe('dateTicks', () => {
  it('기간 안의 1월과 7월에 눈금을 둔다', () => {
    expect(dateTicks('2023-12-01', '2026-11-22').map((t) => t.label)).toEqual([
      '24.01', '24.07', '25.01', '25.07', '26.01', '26.07',
    ])
  })

  it('기간 첫날이 1월 1일이면 그 날도 포함한다', () => {
    expect(dateTicks('2024-01-01', '2024-06-30').map((t) => t.label)).toEqual(['24.01'])
  })
})

describe('priceAxis', () => {
  it('눈금 간격에 맞춰 범위를 바깥으로 넓힌다', () => {
    const axis = priceAxis(92000, 111000)

    expect(axis.min).toBeLessThanOrEqual(92000)
    expect(axis.max).toBeGreaterThanOrEqual(111000)
    expect(axis.ticks[0]).toBe(axis.min)
    expect(axis.ticks.at(-1)).toBe(axis.max)
  })

  it('눈금은 2개 이상 5개 이하다', () => {
    for (const [min, max] of [[92000, 111000], [30000, 32000], [8000, 150000], [45000, 45500]]) {
      const { ticks } = priceAxis(min, max)
      expect(ticks.length).toBeLessThanOrEqual(5)
      expect(ticks.length).toBeGreaterThanOrEqual(2)
    }
  })

  it('9억 2천 ~ 11억 1천은 1억 간격으로 나눈다', () => {
    expect(priceAxis(92000, 111000).ticks).toEqual([90000, 100000, 110000, 120000])
  })

  it('모든 거래가 같은 가격이어도 범위가 0이 되지 않는다', () => {
    const axis = priceAxis(50000, 50000)

    expect(axis.max).toBeGreaterThan(axis.min)
    expect(axis.min).toBeLessThan(50000)
    expect(axis.max).toBeGreaterThan(50000)
  })
})
