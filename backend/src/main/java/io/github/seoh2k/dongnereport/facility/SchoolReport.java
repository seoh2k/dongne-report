package io.github.seoh2k.dongnereport.facility;

import java.time.LocalDate;
import java.util.List;

/**
 * 리포트의 가까운 학교 항목. 거리는 단지 대표 좌표에서 잰 직선거리(미터, 반올림)다. 배정 학교가 아니다.
 *
 * @param located  단지 좌표가 있는지. false면 거리를 잴 수 없어 목록이 모두 비어 있다
 * @param baseDate 학교 파일의 데이터기준일자. 학교 파일을 아직 적재하지 않았으면 null이다
 */
public record SchoolReport(
        boolean located,
        List<NearbySchool> elementary,
        List<NearbySchool> middle,
        List<NearbySchool> high,
        LocalDate baseDate) {

    public record NearbySchool(String name, int distanceM, double lat, double lng) {
    }
}
