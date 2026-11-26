import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // 비밀 값과 설정은 저장소 맨 위의 .env 한 곳에 둔다. VITE_로 시작하는 값만 화면 코드에 들어간다.
  envDir: '..',
  server: {
    // 개발 중에는 /api 요청을 Spring Boot(8080)로 넘긴다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
  },
})
