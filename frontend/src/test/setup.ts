import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

import { resetCoverageCache } from '../hooks/useCoverage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  resetCoverageCache()
})
