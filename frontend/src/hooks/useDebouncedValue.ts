import { useEffect, useState } from 'react'

/** 입력이 delayMs 동안 멈추면 그 값을 돌려준다. 글자를 칠 때마다 요청을 보내지 않기 위해 쓴다. */
export function useDebouncedValue<T>(value: T, delayMs: number): T {
  const [debounced, setDebounced] = useState(value)

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(value), delayMs)
    return () => window.clearTimeout(timer)
  }, [value, delayMs])

  return debounced
}
