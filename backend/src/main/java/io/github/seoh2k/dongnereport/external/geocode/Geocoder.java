package io.github.seoh2k.dongnereport.external.geocode;

import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * 주소를 좌표로 바꾸는 곳. 결정 003에 따라 제공처를 바꿀 수 있게 인터페이스로 둔다.
 * 수집 로직은 이 인터페이스에만 의존해서 테스트할 때 가짜로 바꿀 수 있다.
 */
public interface Geocoder {

    /** 제공처 이름. complex_location.source에 저장한다. */
    String source();

    /**
     * @return 주소를 찾지 못하면 빈 값
     * @throws ExternalApiException 호출이 실패했거나 응답이 올바르지 않을 때
     */
    Optional<GeoPoint> geocode(String address);
}
