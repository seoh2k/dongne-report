/** 단지를 고르기 전 왼쪽 패널의 안내. 휴대폰에서는 지도만 보여주므로 감춘다(CSS) */
export function HomePanel() {
  return (
    <div className="home-panel">
      <h1>동네 리포트</h1>
      <p className="muted">아파트 실거래가, 학교, 교통을 한 장으로 확인하세요</p>
      <p className="muted">단지를 검색하거나 지도에서 점을 눌러 보세요.</p>
      <p className="muted footnote">현재 군포시 아파트만 지원해요</p>
    </div>
  )
}
