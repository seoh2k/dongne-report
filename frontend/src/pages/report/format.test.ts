import { describe, expect, it } from 'vitest'

import { formatArea, formatDate, formatManwon } from './format'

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
