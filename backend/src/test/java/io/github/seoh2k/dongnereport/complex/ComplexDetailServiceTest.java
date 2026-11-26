package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        ComplexDetail detail = serviceReturning(row("11110", "청운동", "1", "자하문로 1")).get(12);

        assertThat(detail.roadAddress()).isEqualTo("자하문로 1");
    }

    @Test
    void householdCountIsNotCollectedYet() {
        ComplexDetail detail = serviceReturning(row("41410", "산본동", "1150", "금산로 91")).get(12);

        assertThat(detail.householdCount()).isNull();
    }

    @Test
    void passesLocationThrough() {
        GeoPoint point = new GeoPoint(37.3693, 126.9369);
        ComplexDetailRepository.Row row = new ComplexDetailRepository.Row(
                12, "래미안하이어스", "41410", "산본동", "1150", "금산로 91", 2010, point);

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
        return new ComplexDetailRepository.Row(12, "래미안하이어스", sgg, umd, jibun, road, 2010, null);
    }
}
