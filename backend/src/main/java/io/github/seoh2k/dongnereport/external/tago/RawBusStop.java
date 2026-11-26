package io.github.seoh2k.dongnereport.external.tago;

/** TAGO 응답의 정류장 한 건. 값은 응답 문자열 그대로이고 검증은 수집 작업에서 한다. */
public record RawBusStop(String nodeId, String name, String cityCode, String lat, String lng) {
}
