package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;

/**
 * 리포트의 생활시설 항목(결정 012). 거리는 단지 대표 좌표에서 잰 직선거리(미터, 반올림)다. 평가 없이 개수와 거리만 준다.
 *
 * @param located       단지 좌표가 있는지. false면 모든 항목이 비어 있다
 * @param storeBaseDate 상가정보 파일의 기준일. 아직 적재하지 않았으면 null
 * @param parkBaseDate  공원 파일에서 가장 최근 데이터기준일자. 아직 적재하지 않았으면 null
 */
public record AmenityReport(
        boolean located,
        Category clinic,
        Category pharmacy,
        Category convenience,
        Category park,
        LocalDate storeBaseDate,
        LocalDate parkBaseDate) {

    /**
     * @param countWithin500m 반경 500m 안 개수
     * @param nearest         1km 안에서 가장 가까운 곳. 없으면 null
     * @param specialties     병·의원만: 500m 안 진료과별 개수. 다른 종류는 빈 목록
     */
    public record Category(int countWithin500m, Place nearest, List<Specialty> specialties) {

        static Category empty() {
            return new Category(0, null, List.of());
        }
    }

    /**
     * @param detail 공원만: 공원구분(예: 근린공원). 상가는 null
     * @param areaM2 공원만: 면적(제곱미터). 모르면 null
     */
    public record Place(String name, String detail, Double areaM2, int distanceM, double lat, double lng) {
    }

    /** @param key INTERNAL_PEDIATRIC(내과·소아과), ENT(이비인후과), DENTAL(치과) */
    public record Specialty(String key, int count) {
    }
}
