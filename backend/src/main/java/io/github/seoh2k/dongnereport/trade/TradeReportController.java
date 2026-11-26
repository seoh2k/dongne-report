package io.github.seoh2k.dongnereport.trade;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TradeReportController {

    private final TradeReportService service;

    public TradeReportController(TradeReportService service) {
        this.service = service;
    }

    /** GET /api/complexes/12/trades?areaGroup=84 */
    @GetMapping("/api/complexes/{id}/trades")
    public TradeReport get(
            @PathVariable long id,
            @RequestParam(required = false) Integer areaGroup) {
        return service.get(id, areaGroup);
    }
}
