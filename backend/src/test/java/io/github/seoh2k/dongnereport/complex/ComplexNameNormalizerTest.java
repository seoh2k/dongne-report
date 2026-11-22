package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 군포시 실거래 자료에 실제로 있는 이름들 */
class ComplexNameNormalizerTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', value = {
            "개성하이뷰(102동)|개성하이뷰",
            "당정마을누리에뜰(103,104동)|당정마을누리에뜰",
            "대원칸타빌(104동,105동)|대원칸타빌",
            "퇴계주공(351~359동)|퇴계주공",
            "상훈(A동)(1007-6)|상훈",
            "덕산(101동)(1,2호)|덕산",
            "거성에이플101동|거성에이플",
            "신안A동|신안",
            "용호마을동문301동|용호마을동문",
            "덕산101동(901-1)|덕산",
            "효성102동(922-14)|효성",
            "세경싸이버빌(101)|세경싸이버빌",
            "동아(900)|동아",
            "남경(16-2)|남경",
            "충무주공2단지2차(873-2)|충무주공2단지2차",
    })
    void removesBuildingAndLotMarks(String original, String expected) {
        assertThat(ComplexNameNormalizer.displayName(original)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} 그대로")
    @CsvSource({
            "백두(극동)",
            "래미안하이어스",
            "주공9단지금강",
            "개나리주공13",
            "산본e편한세상",
            "SK VIEW",
    })
    void keepsNamesWithoutBuildingNumbers(String name) {
        assertThat(ComplexNameNormalizer.displayName(name)).isEqualTo(name);
    }
}
