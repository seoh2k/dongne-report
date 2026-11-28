package io.github.seoh2k.dongnereport.complex;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ComplexPointController {

    private final ComplexPointRepository repository;

    public ComplexPointController(ComplexPointRepository repository) {
        this.repository = repository;
    }

    /**
     * GET /api/complexes/locations?swLat=&swLng=&neLat=&neLng=: 지도에 보이는 범위의 단지(결정 009).
     * 범위 안 단지가 많으면 가까운 단지를 숫자로 묶어 보낸다.
     * "/api/complexes/{id}"보다 글자 그대로인 경로가 먼저 맞는다.
     */
    @GetMapping("/api/complexes/locations")
    public ComplexMapView locations(
            @RequestParam double swLat,
            @RequestParam double swLng,
            @RequestParam double neLat,
            @RequestParam double neLng) {
        return repository.findIn(new MapBounds(swLat, swLng, neLat, neLng));
    }
}
