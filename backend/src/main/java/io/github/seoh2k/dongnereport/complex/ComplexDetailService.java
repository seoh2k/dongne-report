package io.github.seoh2k.dongnereport.complex;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.common.NotFoundException;

@Service
public class ComplexDetailService {

    static final String NOT_FOUND_MESSAGE = "단지를 찾을 수 없어요.";

    private final ComplexDetailRepository repository;

    public ComplexDetailService(ComplexDetailRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ComplexDetail get(long groupId) {
        ComplexDetailRepository.Row row = repository.find(groupId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
        // 세대수와 좌표는 아직 수집하지 않는다. 화면은 null이면 해당 칸을 숨긴다.
        return new ComplexDetail(row.id(), row.name(), fullAddress(row), row.buildYear(), null, null);
    }

    /**
     * "경기도 군포시 금산로 91"처럼 시도와 시군구를 붙인다.
     * 도로명이 없는 단지는 "경기도 군포시 금정동 875"처럼 법정동과 지번으로 쓴다.
     */
    static String fullAddress(ComplexDetailRepository.Row row) {
        List<String> parts = new ArrayList<>();
        RegionNames.of(row.sggCode()).ifPresent(parts::add);
        if (row.roadAddress() != null && !row.roadAddress().isBlank()) {
            parts.add(row.roadAddress());
        } else {
            parts.add(row.umdName());
            if (row.jibun() != null && !row.jibun().isBlank()) {
                parts.add(row.jibun());
            }
        }
        return String.join(" ", parts);
    }
}
