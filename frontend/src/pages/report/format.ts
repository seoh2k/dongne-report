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

/**
 * 직선거리 표시(화면 설계). 1km 미만은 50m 단위로 반올림해 "약 300m",
 * 1km 이상은 소수 한 자리로 "약 1.2km". 반올림해서 1,000m가 되면 km로 쓴다.
 */
export function formatDistance(meters: number): string {
  const rounded = Math.max(50, Math.round(meters / 50) * 50)
  if (rounded < 1000) {
    return `약 ${rounded}m`
  }
  return `약 ${(meters / 1000).toFixed(1)}km`
}

/** 공원 면적. 1만㎡ 이상은 "1.3만㎡", 아래는 "2,233㎡" */
export function formatParkArea(areaM2: number): string {
  if (areaM2 >= 10000) {
    return `${(areaM2 / 10000).toFixed(1).replace(/\.0$/, '')}만㎡`
  }
  return `${Math.round(areaM2).toLocaleString('ko-KR')}㎡`
}
