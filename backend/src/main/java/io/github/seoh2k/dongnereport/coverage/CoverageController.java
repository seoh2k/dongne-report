package io.github.seoh2k.dongnereport.coverage;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CoverageController {

    private final CoverageService service;

    public CoverageController(CoverageService service) {
        this.service = service;
    }

    /** GET /api/coverage: 화면의 "현재 ○○ 아파트만 지원해요" 안내(결정 010) */
    @GetMapping("/api/coverage")
    public Coverage coverage() {
        return service.coverage();
    }
}
