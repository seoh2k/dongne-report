import { BrowserRouter, Navigate, Route, Routes, useParams } from 'react-router'

import type { MapFactory } from './map/mapView'
import { HomePanel } from './pages/HomePanel'
import { MapShell } from './pages/MapShell'
import { NotFoundPage } from './pages/NotFoundPage'
import { ReportPage } from './pages/ReportPage'

/** 예전 지도 화면 주소(/report/:id/map)로 공유된 링크는 리포트로 보낸다. 지도는 이제 리포트 옆에 늘 있다 */
function OldMapRedirect() {
  const { id } = useParams()
  return <Navigate to={`/report/${id}`} replace />
}

/** 화면 주소 목록. 테스트에서 가짜 지도를 넣으려고 mapFactory를 받는다 */
export function AppRoutes({ mapFactory }: { mapFactory?: MapFactory }) {
  return (
    <Routes>
      <Route element={<MapShell mapFactory={mapFactory} />}>
        <Route index element={<HomePanel />} />
        <Route path="report/:id" element={<ReportPage />} />
      </Route>
      <Route path="/report/:id/map" element={<OldMapRedirect />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}

function App() {
  return (
    <BrowserRouter>
      <AppRoutes />
    </BrowserRouter>
  )
}

export default App
