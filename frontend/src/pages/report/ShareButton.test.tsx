import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { ShareButton } from './ShareButton'

const URL = 'http://localhost:5173/report/14'

/** jsdom의 navigator에는 share와 clipboard가 없어서 테스트마다 직접 붙이고 뗀다. */
function setNavigator(values: { share?: unknown; clipboard?: unknown }) {
  for (const [key, value] of Object.entries(values)) {
    Object.defineProperty(navigator, key, { value, configurable: true, writable: true })
  }
}

afterEach(() => {
  setNavigator({ share: undefined, clipboard: undefined })
})

describe('ShareButton', () => {
  it('시스템 공유를 지원하면 리포트 주소와 단지 이름으로 공유 창을 연다', async () => {
    const share = vi.fn().mockResolvedValue(undefined)
    const writeText = vi.fn()
    setNavigator({ share, clipboard: { writeText } })

    render(<ShareButton url={URL} title="래미안하이어스" />)
    await userEvent.click(screen.getByRole('button', { name: '공유' }))

    expect(share).toHaveBeenCalledWith({ title: '래미안하이어스 · 동네 리포트', url: URL })
    expect(writeText).not.toHaveBeenCalled()
  })

  it('사용자가 공유 창을 닫으면 아무 안내도 하지 않는다', async () => {
    const share = vi.fn().mockRejectedValue(new DOMException('canceled', 'AbortError'))
    const writeText = vi.fn()
    setNavigator({ share, clipboard: { writeText } })

    render(<ShareButton url={URL} />)
    await userEvent.click(screen.getByRole('button', { name: '공유' }))

    expect(writeText).not.toHaveBeenCalled()
    expect(screen.queryByText('링크를 복사했어요')).not.toBeInTheDocument()
    expect(screen.queryByText('이 주소를 복사해 주세요')).not.toBeInTheDocument()
  })

  it('시스템 공유가 없으면 링크를 복사하고 안내한다', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined)
    setNavigator({ share: undefined, clipboard: { writeText } })

    render(<ShareButton url={URL} />)
    await userEvent.click(screen.getByRole('button', { name: '공유' }))

    expect(writeText).toHaveBeenCalledWith(URL)
    expect(await screen.findByText('링크를 복사했어요')).toBeInTheDocument()
  })

  it('공유와 복사가 모두 안 되면 주소를 보여줘서 직접 복사하게 한다', async () => {
    setNavigator({ share: undefined, clipboard: undefined })

    render(<ShareButton url={URL} />)
    await userEvent.click(screen.getByRole('button', { name: '공유' }))

    expect(screen.getByLabelText('이 주소를 복사해 주세요')).toHaveValue(URL)
  })
})
