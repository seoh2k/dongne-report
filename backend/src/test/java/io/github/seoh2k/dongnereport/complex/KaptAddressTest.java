package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KaptAddressTest {

    @Test
    void readsDongAndJibun() {
        assertThat(KaptAddress.jibun("경기도 군포시 당동 960-4 용호마을동문아파트"))
                .contains(new KaptAddress.Jibun("당동", "960-4"));
        assertThat(KaptAddress.jibun("서울특별시 강남구 역삼동 123 역삼아파트"))
                .contains(new KaptAddress.Jibun("역삼동", "123"));
    }

    @Test
    void skipsGuInCityWithGu() {
        assertThat(KaptAddress.jibun("경기도 수원시 장안구 정자동 111-2 가아파트"))
                .contains(new KaptAddress.Jibun("정자동", "111-2"));
    }

    @Test
    void keepsEupOrMyeonBeforeRi() {
        assertThat(KaptAddress.jibun("경기도 화성시 봉담읍 동화리 100 가아파트"))
                .contains(new KaptAddress.Jibun("봉담읍 동화리", "100"));
    }

    @Test
    void numberInComplexNameIsNotJibun() {
        // 이름 속 숫자보다 앞에 있는 지번을 먼저 찾는다.
        assertThat(KaptAddress.jibun("경기도 군포시 산본동 1145 세종2 아파트"))
                .contains(new KaptAddress.Jibun("산본동", "1145"));
        assertThat(KaptAddress.jibun("경기도 군포시 산본동")).isEmpty();
        assertThat(KaptAddress.jibun(null)).isEmpty();
    }

    @Test
    void readsRoadAndBuildingNumber() {
        assertThat(KaptAddress.road("경기도 군포시 용호1로46번길 3")).contains("용호1로46번길 3");
        assertThat(KaptAddress.road("경기도 군포시 당정역로38번길 10-9")).contains("당정역로38번길 10-9");
        assertThat(KaptAddress.road("서울특별시 강남구 테헤란로 152 (역삼동)")).contains("테헤란로 152");
        assertThat(KaptAddress.road("경기도 군포시")).isEmpty();
        assertThat(KaptAddress.road(null)).isEmpty();
    }
}
