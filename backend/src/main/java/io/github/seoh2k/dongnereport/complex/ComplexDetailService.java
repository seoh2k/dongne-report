package io.github.seoh2k.dongnereport.complex;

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
        String address = ComplexAddress.display(row.sggCode(), row.umdName(), row.jibun(), row.roadAddress());
        // 세대수는 아직 단지 목록을 수집하지 않아 null이다. 화면은 null이면 해당 칸을 숨긴다.
        return new ComplexDetail(row.id(), row.name(), address, row.buildYear(), null, row.location());
    }
}
