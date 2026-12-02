package io.github.seoh2k.dongnereport.complex;

import java.time.LocalDate;

/**
 * 공동주택관리정보시스템(K-apt)의 단지 정보(결정 011). 값이 없으면 각 항목이 null이다.
 *
 * @param parkingCount 지상과 지하 주차대수의 합
 * @param baseDate     정보를 받은 날(한국 시간). 화면에 기준일로 보여준다
 */
public record ComplexInfo(
        Integer householdCount,
        Integer buildingCount,
        Integer topFloor,
        LocalDate approvalDate,
        String heating,
        String hallType,
        Integer parkingCount,
        LocalDate baseDate) {

    static Integer sum(Integer ground, Integer underground) {
        if (ground == null && underground == null) {
            return null;
        }
        return (ground == null ? 0 : ground) + (underground == null ? 0 : underground);
    }
}
