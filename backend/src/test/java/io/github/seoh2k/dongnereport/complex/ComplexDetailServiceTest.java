package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

class ComplexDetailServiceTest {

    @Test
    void addsRegionNameToRoadAddress() {
        ComplexDetail detail = serviceReturning(row("41410", "산본동", "1150", "금산로 91")).get(12);

        assertThat(detail.roadAddress()).isEqualTo("경기도 군포시 금산로 91");
    }

    @Test
    void usesDongAndJibunWhenRoadAddressIsMissing() {
        ComplexDetail detail = serviceReturning(row("41410", "금정동", "875", null)).get(12);

        assertThat(detail.roadAddress()).isEqualTo("경기도 군포시 금정동 875");
    }

    @Test
    void leavesOutUnknownRegion() {
        ComplexDetail detail = serviceReturning(row("50130", "서귀동", "1", "중앙로 1")).get(12);

        assertThat(detail.roadAddress()).isEqualTo("중앙로 1");
    }

    @Test
    void infoIsNullWhenNotLinked() {
        ComplexDetail detail = serviceReturning(row("41410", "산본동", "1150", "금산로 91")).get(12);

        assertThat(detail.info()).isNull();
    }

    @Test
    void passesInfoThrough() {
        ComplexInfo info = new ComplexInfo(1827, 21, 25, LocalDate.of(1992, 9, 30), "지역난방", "복도식", 1500,
                LocalDate.of(2026, 12, 2));
        ComplexDetailRepository.Row row = new ComplexDetailRepository.Row(
                12, "세종", "41410", "산본동", "1145", "산본천로 34", 1992, null, info);

        assertThat(serviceReturning(row).get(12).info()).isEqualTo(info);
    }

    @Test
    void passesLocationThrough() {
        GeoPoint point = new GeoPoint(37.3693, 126.9369);
        ComplexDetailRepository.Row row = new ComplexDetailRepository.Row(
                12, "래미안하이어스", "41410", "산본동", "1150", "금산로 91", 2010, point, null);

        assertThat(serviceReturning(row).get(12).location()).isEqualTo(point);
    }

    @Test
    void unknownComplexIsNotFound() {
        assertThatThrownBy(() -> new ComplexDetailService(id -> Optional.empty()).get(999))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("단지를 찾을 수 없어요.");
    }

    private static ComplexDetailService serviceReturning(ComplexDetailRepository.Row row) {
        return new ComplexDetailService(id -> Optional.of(row));
    }

    private static ComplexDetailRepository.Row row(String sgg, String umd, String jibun, String road) {
        return new ComplexDetailRepository.Row(12, "래미안하이어스", sgg, umd, jibun, road, 2010, null, null);
    }
}
