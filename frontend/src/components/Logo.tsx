/**
 * 동네 리포트 로고. 연두색 둥근 네모 안에 흰 집이 있고, 지붕 위에 새싹이 돋아 있다.
 * public/favicon.svg와 같은 그림이다. 장식이면 aria-hidden으로 두고, 이름은 옆 글자로 알린다.
 */
export function LogoMark({ size = 32 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden="true" focusable="false" className="logo-mark">
      <rect width="32" height="32" rx="9" fill="var(--brand, #6CB33F)" />
      <path d="M8 16 16 9.5 24 16v8a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 8 24z" fill="#ffffff" />
      <path d="M13.8 25.5v-4.8a2.2 2.2 0 0 1 4.4 0v4.8z" fill="var(--brand, #6CB33F)" />
      <path d="M16 9.5V6.2" stroke="#ffffff" strokeWidth="1.6" strokeLinecap="round" />
      <path d="M16 7c.2-2.1 1.8-3.3 4-3.3-.1 2.1-1.8 3.3-4 3.3z" fill="#ffffff" />
      <path d="M16 7.8c-.2-1.8-1.6-2.9-3.5-2.9.1 1.8 1.6 2.9 3.5 2.9z" fill="#ffffff" />
    </svg>
  )
}
