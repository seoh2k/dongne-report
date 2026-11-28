package io.github.seoh2k.dongnereport.complex;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ComplexPointController {

    private final ComplexPointRepository repository;

    public ComplexPointController(ComplexPointRepository repository) {
        this.repository = repository;
    }

    /**
     * GET /api/complexes/locations: 첫 화면 지도에 모든 단지를 찍는다.
     * 군포시 단지 수백 곳이라 한 번에 보낸다. 지역을 넓혀 수천 곳이 되면 지도 범위로 거르는 방식을 검토한다.
     * "/api/complexes/{id}"보다 글자 그대로인 경로가 먼저 맞는다.
     */
    @GetMapping("/api/complexes/locations")
    public List<ComplexPoint> locations() {
        return repository.findAll();
    }
}
