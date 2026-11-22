package io.github.seoh2k.dongnereport.complex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;

class ComplexSearchServiceTest {

    private String receivedKeyword;
    private int receivedLimit;

    private final ComplexSearchService service = new ComplexSearchService((keyword, limit) -> {
        receivedKeyword = keyword;
        receivedLimit = limit;
        return List.of();
    });

    @Test
    void removesAllSpacesBeforeSearching() {
        service.search("  래미안 하이어스 ", null);

        assertThat(receivedKeyword).isEqualTo("래미안하이어스");
    }

    @Test
    void rejectsKeywordShorterThanTwoCharactersAfterRemovingSpaces() {
        assertThatThrownBy(() -> service.search(" 래 ", null))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("두 글자 이상 입력해 주세요.");
    }

    @Test
    void rejectsTooLongKeyword() {
        assertThatThrownBy(() -> service.search("가".repeat(51), null))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void usesDefaultLimit() {
        service.search("래미안", null);

        assertThat(receivedLimit).isEqualTo(10);
    }

    @Test
    void capsLimitAtTwenty() {
        service.search("래미안", 100);

        assertThat(receivedLimit).isEqualTo(20);
    }

    @Test
    void rejectsLimitBelowOne() {
        assertThatThrownBy(() -> service.search("래미안", 0)).isInstanceOf(InvalidRequestException.class);
    }
}
