/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** 카카오맵 JavaScript 키. 브라우저에 드러나는 키라 카카오 개발자 콘솔에 등록한 도메인에서만 동작한다 */
  readonly VITE_KAKAO_JS_KEY?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
