package io.github.seoh2k.dongnereport.facility;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SchoolReportController {

    private final SchoolReportService service;

    public SchoolReportController(SchoolReportService service) {
        this.service = service;
    }

    /** GET /api/complexes/12/schools */
    @GetMapping("/api/complexes/{id}/schools")
    public SchoolReport get(@PathVariable long id) {
        return service.get(id);
    }
}
