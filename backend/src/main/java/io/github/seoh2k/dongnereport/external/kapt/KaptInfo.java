package io.github.seoh2k.dongnereport.external.kapt;

import java.time.LocalDate;

/**
 * 단지 하나의 기본 정보와 상세 정보에서 쓰는 항목. 응답에 없거나 읽을 수 없는 값은 null이다.
 *
 * @param address            지번 주소(kaptAddr). 예: 경기도 군포시 당동 960-4 용호마을동문아파트
 * @param roadAddress        도로명 주소(doroJuso). 예: 경기도 군포시 용호1로46번길 3
 * @param householdCount     세대수. kaptdaCnt가 0이거나 없으면 hoCnt를 쓴다(02-api-research.md 참고)
 * @param approvalDate       사용승인일(kaptUsedate)
 * @param heating            난방 방식(codeHeatNm). 예: 지역난방
 * @param hallType           복도 구조(codeHallNm). 예: 계단식
 * @param parkingGround      지상 주차대수(kaptdPcnt)
 * @param parkingUnderground 지하 주차대수(kaptdPcntu)
 */
public record KaptInfo(
        String kaptCode,
        String name,
        String bjdCode,
        String address,
        String roadAddress,
        Integer householdCount,
        Integer buildingCount,
        Integer topFloor,
        LocalDate approvalDate,
        String heating,
        String hallType,
        Integer parkingGround,
        Integer parkingUnderground) {
}
