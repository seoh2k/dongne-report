import { Link, useParams } from 'react-router'

/** 리포트 화면은 다음 단계에서 만든다. 지금은 검색에서 이동이 되는지만 확인한다. */
export function ReportPage() {
  const { id } = useParams()

  return (
    <main className="page">
      <Link to="/" className="back-link">
        ← 검색으로
      </Link>
      <h1>리포트</h1>
      <p className="muted">단지 {id}번의 리포트는 준비 중이에요.</p>
    </main>
  )
}
