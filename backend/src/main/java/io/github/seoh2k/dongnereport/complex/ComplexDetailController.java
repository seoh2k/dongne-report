package io.github.seoh2k.dongnereport.complex;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ComplexDetailController {

    private final ComplexDetailService service;

    public ComplexDetailController(ComplexDetailService service) {
        this.service = service;
    }

    /** GET /api/complexes/12 */
    @GetMapping("/api/complexes/{id}")
    public ComplexDetail get(@PathVariable long id) {
        return service.get(id);
    }
}
