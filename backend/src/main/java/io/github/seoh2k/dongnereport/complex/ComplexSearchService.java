package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;

/** 검색어와 개수를 검사하고 정리한 뒤 검색한다. */
@Service
public class ComplexSearchService {

    static final int MIN_KEYWORD_LENGTH = 2;
    static final int MAX_KEYWORD_LENGTH = 50;
    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 20;

    private final ComplexSearchRepository repository;

    public ComplexSearchService(ComplexSearchRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ComplexSearchResult> search(String query, Integer limit) {
        String keyword = query == null ? "" : query.replaceAll("\\s+", "");
        int length = keyword.codePointCount(0, keyword.length());
        if (length < MIN_KEYWORD_LENGTH) {
            throw new InvalidRequestException("두 글자 이상 입력해 주세요.");
        }
        if (length > MAX_KEYWORD_LENGTH) {
            throw new InvalidRequestException("검색어는 " + MAX_KEYWORD_LENGTH + "자 이하로 입력해 주세요.");
        }
        return repository.search(keyword, normalizeLimit(limit));
    }

    private static int normalizeLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        if (limit < 1) {
            throw new InvalidRequestException("limit은 1 이상이어야 해요.");
        }
        return Math.min(limit, MAX_LIMIT);
    }
}
