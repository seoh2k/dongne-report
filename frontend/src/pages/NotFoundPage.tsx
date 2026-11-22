import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <main className="page">
      <h1>페이지를 찾을 수 없어요</h1>
      <Link to="/">검색으로 돌아가기</Link>
    </main>
  )
}
