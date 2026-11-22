/** 서버와 같은 규칙: 공백을 모두 뺀 글자 수가 2자 이상이어야 검색한다. */
export const MIN_KEYWORD_LENGTH = 2

export function keywordLength(query: string): number {
  return Array.from(query.replace(/\s+/g, '')).length
}
