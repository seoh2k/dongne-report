import { describe, expect, it } from 'vitest'

import { formatArea, formatDate, formatDistance, formatManwon, formatParkArea } from './format'

describe('formatManwon', () => {
  it.each([
    [111000, '11억 1천'],
    [92000, '9억 2천'],
    [92500, '9억 2,500'],
    [100000, '10억'],
    [8500, '8,500만'],
    [10050, '1억 50'],
  ])('%d만 원은 %s', (manwon, expected) => {
    expect(formatManwon(manwon)).toBe(expected)
  })
})

describe('formatDate', () => {
  it('하이픈을 점으로 바꾼다', () => {
    expect(formatDate('2026-09-29')).toBe('2026.09.29')
  })
})

describe('formatArea', () => {
  it('실제 전용면적을 그대로 쓴다', () => {
    expect(formatArea(84.97)).toBe('84.97㎡')
  })
})

describe('formatDistance', () => {
  it.each([
    [312, '약 300m'],
    [326, '약 350m'],
    [20, '약 50m'],
    [974, '약 950m'],
    [980, '약 1.0km'],
    [1180, '약 1.2km'],
    [2319, '약 2.3km'],
  ])('%dm는 %s', (meters, expected) => {
    expect(formatDistance(meters)).toBe(expected)
  })
})

describe('formatParkArea', () => {
  it('1만㎡ 이상은 만 단위, 아래는 쉼표를 넣은 숫자로 쓴다', () => {
    expect(formatParkArea(12500.5)).toBe('1.3만㎡')
    expect(formatParkArea(30000)).toBe('3만㎡')
    expect(formatParkArea(2233.2)).toBe('2,233㎡')
  })
})
