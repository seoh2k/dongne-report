/**
 * 만 원 단위 금액을 "11억 1천", "9억 2,500", "8,500만"처럼 쓴다.
 * 억 아래가 천 단위로 떨어지면 "1천"으로 줄이고, 아니면 쉼표를 넣은 숫자로 쓴다.
 */
export function formatManwon(manwon: number): string {
  const eok = Math.floor(manwon / 10000)
  const rest = manwon % 10000
  if (eok === 0) {
    return `${rest.toLocaleString('ko-KR')}만`
  }
  if (rest === 0) {
    return `${eok}억`
  }
  const restText = rest % 1000 === 0 ? `${rest / 1000}천` : rest.toLocaleString('ko-KR')
  return `${eok}억 ${restText}`
}

/** "2026-09-29"를 "2026.09.29"로 쓴다. */
export function formatDate(isoDate: string): string {
  return isoDate.replaceAll('-', '.')
}

/** 84.97 → "84.97㎡" */
export function formatArea(area: number): string {
  return `${area}㎡`
}
