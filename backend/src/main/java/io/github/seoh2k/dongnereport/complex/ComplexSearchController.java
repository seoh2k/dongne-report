package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ComplexSearchController {

    private final ComplexSearchService service;

    public ComplexSearchController(ComplexSearchService service) {
        this.service = service;
    }

    /** GET /api/complexes?query=래미안&limit=10 */
    @GetMapping("/api/complexes")
    public List<ComplexSearchResult> search(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) Integer limit) {
        return service.search(query, limit);
    }
}
