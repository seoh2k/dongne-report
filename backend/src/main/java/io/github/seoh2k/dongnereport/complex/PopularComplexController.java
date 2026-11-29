package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.seoh2k.dongnereport.common.InvalidRequestException;

@RestController
public class PopularComplexController {

    static final int MAX_LIMIT = 10;

    private final PopularComplexRepository repository;

    public PopularComplexController(PopularComplexRepository repository) {
        this.repository = repository;
    }

    /**
     * GET /api/complexes/popular?limit=5: 최근 3개월 거래가 많은 단지(첫 화면 왼쪽 패널).
     * "/api/complexes/{id}"보다 글자 그대로인 경로가 먼저 맞는다.
     */
    @GetMapping("/api/complexes/popular")
    public List<PopularComplex> popular(@RequestParam(defaultValue = "5") int limit) {
        if (limit < 1) {
            throw new InvalidRequestException("limit은 1 이상이어야 해요.");
        }
        return repository.findTop(Math.min(limit, MAX_LIMIT));
    }
}
