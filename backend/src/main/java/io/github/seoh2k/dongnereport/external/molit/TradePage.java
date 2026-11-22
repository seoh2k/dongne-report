package io.github.seoh2k.dongnereport.external.molit;

import java.util.List;

/** 실거래 API 응답의 한 페이지 */
public record TradePage(int totalCount, List<RawTrade> items) {

    public TradePage {
        items = List.copyOf(items);
    }
}
