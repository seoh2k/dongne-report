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
        return new ComplexDetail(row.id(), row.name(), address, row.buildYear(), row.info(), row.location());
    }
}
