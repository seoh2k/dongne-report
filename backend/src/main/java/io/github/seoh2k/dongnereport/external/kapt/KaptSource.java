package io.github.seoh2k.dongnereport.external.kapt;

import java.util.List;
import java.util.Optional;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * K-apt 단지 정보를 가져오는 곳. 수집 로직은 이 인터페이스에만 의존해서 테스트할 때 가짜로 바꿀 수 있다.
 */
public interface KaptSource {

    /**
     * 시군구 안의 공동주택 단지 목록.
     *
     * @throws ExternalApiException 호출이 실패했거나 응답이 올바르지 않을 때
     */
    List<KaptListItem> listBySigungu(String sggCode);

    /**
     * 단지 하나의 기본 정보와 상세 정보. 단지 코드가 더 이상 없으면 빈 값이다.
     *
     * @throws ExternalApiException 호출이 실패했거나 응답이 올바르지 않을 때
     */
    Optional<KaptInfo> fetchInfo(String kaptCode);
}
