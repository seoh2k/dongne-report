package io.github.seoh2k.dongnereport.facility;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransitReportController {

    private final TransitReportService service;

    public TransitReportController(TransitReportService service) {
        this.service = service;
    }

    /** GET /api/complexes/12/transit */
    @GetMapping("/api/complexes/{id}/transit")
    public TransitReport get(@PathVariable long id) {
        return service.get(id);
    }
}
