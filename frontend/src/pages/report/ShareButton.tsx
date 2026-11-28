import { useEffect, useState } from 'react'

type ShareState = 'idle' | 'copied' | 'manual'

const COPIED_MESSAGE_MS = 2000

/**
 * 리포트 공유 버튼.
 * - 휴대폰처럼 시스템 공유를 지원하면 공유 창을 연다(카카오톡, 문자 등).
 * - 아니면 링크를 클립보드에 복사한다.
 * - 둘 다 안 되면 주소를 보여줘서 직접 복사하게 한다.
 * 사용자가 공유 창을 닫은 것은 실패가 아니므로 아무것도 보여주지 않는다.
 */
export function ShareButton({ url, title }: { url: string; title?: string }) {
  const [state, setState] = useState<ShareState>('idle')

  useEffect(() => {
    if (state !== 'copied') {
      return
    }
    const timer = window.setTimeout(() => setState('idle'), COPIED_MESSAGE_MS)
    return () => window.clearTimeout(timer)
  }, [state])

  async function share() {
    if (typeof navigator.share === 'function') {
      try {
        await navigator.share({ title: title ? `${title} · 동네 리포트` : '동네 리포트', url })
        return
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
          return
        }
        // 공유를 지원한다고 했지만 실패하면 복사로 넘어간다.
      }
    }
    try {
      if (!navigator.clipboard) {
        throw new Error('클립보드를 쓸 수 없음')
      }
      await navigator.clipboard.writeText(url)
      setState('copied')
    } catch {
      setState('manual')
    }
  }

  return (
    <div className="share">
      <button type="button" className="share-button" onClick={share}>
        공유
      </button>
      <div aria-live="polite">
        {state === 'copied' && <p className="share-message">링크를 복사했어요</p>}
      </div>
      {state === 'manual' && (
        <label className="share-manual">
          이 주소를 복사해 주세요
          <input
            type="text"
            readOnly
            value={url}
            onFocus={(event) => event.target.select()}
          />
        </label>
      )}
    </div>
  )
}
