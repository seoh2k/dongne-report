package io.github.seoh2k.dongnereport.complex;

import java.util.Optional;

import io.github.seoh2k.dongnereport.common.GeoPoint;

public interface ComplexDetailRepository {

    /**
     * 단지 묶음 하나의 기본 정보를 찾는다. 주소, 준공연도, 좌표는 묶음에서 해제되지 않은 거래가 가장 많은 건물의 값이다.
     * 묶음이 없거나 속한 건물이 없으면 빈 값이다.
     */
    Optional<Row> find(long groupId);

    /** DB에서 읽은 그대로의 값. 주소 조립은 서비스에서 한다. info는 K-apt 단지와 연결되지 않았으면 null이다. */
    record Row(
            long id,
            String name,
            String sggCode,
            String umdName,
            String jibun,
            String roadAddress,
            Integer buildYear,
            GeoPoint location,
            ComplexInfo info) {
    }
}
