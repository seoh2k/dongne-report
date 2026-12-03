package io.github.seoh2k.dongnereport.facility;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AmenityReportController {

    private final AmenityReportService service;

    public AmenityReportController(AmenityReportService service) {
        this.service = service;
    }

    /** GET /api/complexes/12/amenities: 주변 생활시설(결정 012) */
    @GetMapping("/api/complexes/{id}/amenities")
    public AmenityReport get(@PathVariable long id) {
        return service.get(id);
    }
}
