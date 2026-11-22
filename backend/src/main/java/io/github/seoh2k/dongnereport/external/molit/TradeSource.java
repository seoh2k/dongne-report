package io.github.seoh2k.dongnereport.external.molit;

import java.time.YearMonth;
import java.util.List;

/**
 * 실거래 자료를 가져오는 곳. 수집 로직은 이 인터페이스에만 의존해서 테스트할 때 가짜로 바꿀 수 있다.
 */
public interface TradeSource {

    /** 지역(시군구 코드 5자리)과 거래월의 모든 거래 */
    List<RawTrade> fetchMonth(String regionCode, YearMonth dealMonth);
}
