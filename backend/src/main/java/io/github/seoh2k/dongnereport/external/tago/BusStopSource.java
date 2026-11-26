package io.github.seoh2k.dongnereport.external.tago;

import java.util.List;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * 좌표 근처 버스정류장을 가져오는 곳. 수집 로직은 이 인터페이스에만 의존해서 테스트할 때 가짜로 바꿀 수 있다.
 */
public interface BusStopSource {

    /**
     * 좌표에서 반경 500m 안의 정류장. 반경은 TAGO가 정하며 바꿀 수 없다.
     *
     * @throws ExternalApiException 호출이 실패했거나 응답이 올바르지 않을 때
     */
    List<RawBusStop> fetchNear(GeoPoint point);
}
