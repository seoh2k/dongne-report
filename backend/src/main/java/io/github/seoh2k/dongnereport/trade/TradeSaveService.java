package io.github.seoh2k.dongnereport.trade;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.seoh2k.dongnereport.complex.ComplexGroupService;
import io.github.seoh2k.dongnereport.external.molit.RawTrade;

/**
 * 한 달치 거래를 저장한다. 같은 달을 여러 번 저장해도 결과가 같다.
 * 외부 API 호출은 이 트랜잭션 밖에서 끝낸 뒤 넘겨받는다. 응답을 기다리는 동안 DB 연결을 붙잡지 않기 위해서다.
 */
@Service
public class TradeSaveService {

    private static final Logger log = LoggerFactory.getLogger(TradeSaveService.class);

    private final JdbcClient jdbc;
    private final TradeNormalizer normalizer;
    private final ComplexGroupService groupService;

    public TradeSaveService(JdbcClient jdbc, TradeNormalizer normalizer, ComplexGroupService groupService) {
        this.jdbc = jdbc;
        this.normalizer = normalizer;
        this.groupService = groupService;
    }

    @Transactional
    public MonthSaveResult saveMonth(List<RawTrade> rawTrades) {
        Map<String, Long> complexIds = new HashMap<>();
        // 같은 달 응답 안에서 모든 값이 같은 거래가 여러 건이면 순번을 붙여 각각 저장한다.
        // 같은 달을 다시 받으면 같은 순번이 나오므로 중복 저장되지 않는다.
        Map<String, Integer> occurrences = new HashMap<>();
        int inserted = 0;
        int updated = 0;
        int unchanged = 0;
        int skipped = 0;

        for (RawTrade raw : rawTrades) {
            TradeRow row;
            try {
                row = normalizer.normalize(raw);
            } catch (InvalidTradeException e) {
                skipped++;
                log.warn("저장할 수 없는 거래를 건너뜀: aptSeq={} 이유={}", raw.aptSeq(), e.getMessage());
                continue;
            }
            long complexId = complexIds.computeIfAbsent(row.aptSeq(), seq -> saveComplex(row));
            int occurrence = occurrences.merge(row.baseKey(), 1, Integer::sum);
            String naturalKey = row.baseKey() + "#" + occurrence;

            switch (upsertTrade(complexId, row, naturalKey)) {
                case INSERTED -> inserted++;
                case UPDATED -> updated++;
                case UNCHANGED -> unchanged++;
            }
        }
        return new MonthSaveResult(rawTrades.size(), inserted, updated, unchanged, skipped);
    }

    /** 단지를 저장하고, 사용자에게 보여줄 단지 묶음에 연결한다. */
    private long saveComplex(TradeRow row) {
        long complexId = upsertComplex(row);
        groupService.assign(complexId, row.aptSeq(), row.complexName(), row.sggCode(), row.umdName());
        return complexId;
    }

    private long upsertComplex(TradeRow row) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, jibun, road_address, build_year)
                        VALUES (:aptSeq, :name, :sggCode, :umdName, :jibun, :roadAddress, :buildYear)
                        ON CONFLICT (apt_seq) DO UPDATE SET
                            name = EXCLUDED.name,
                            umd_name = EXCLUDED.umd_name,
                            jibun = COALESCE(EXCLUDED.jibun, complex.jibun),
                            road_address = COALESCE(EXCLUDED.road_address, complex.road_address),
                            build_year = COALESCE(EXCLUDED.build_year, complex.build_year),
                            updated_at = now()
                        RETURNING id
                        """)
                .param("aptSeq", row.aptSeq())
                .param("name", row.complexName())
                .param("sggCode", row.sggCode())
                .param("umdName", row.umdName())
                .param("jibun", row.jibun())
                .param("roadAddress", row.roadAddress())
                .param("buildYear", row.buildYear())
                .query(Long.class)
                .single();
    }

    private UpsertOutcome upsertTrade(long complexId, TradeRow row, String naturalKey) {
        // 이미 있는 거래는 해제 여부가 바뀐 경우에만 갱신한다.
        // xmax = 0이면 이번 문장에서 새로 넣은 행이다(PostgreSQL 내부 값).
        List<Boolean> result = jdbc.sql("""
                        INSERT INTO apt_trade (complex_id, deal_date, amount_manwon, exclusive_area, area_group,
                                               floor, apt_dong, cancelled, natural_key)
                        VALUES (:complexId, :dealDate, :amount, :area, :areaGroup,
                                :floor, :aptDong, :cancelled, :naturalKey)
                        ON CONFLICT (natural_key) DO UPDATE SET
                            cancelled = EXCLUDED.cancelled,
                            updated_at = now()
                        WHERE apt_trade.cancelled IS DISTINCT FROM EXCLUDED.cancelled
                        RETURNING (xmax = 0) AS inserted
                        """)
                .param("complexId", complexId)
                .param("dealDate", row.dealDate())
                .param("amount", row.amountManwon())
                .param("area", row.exclusiveArea())
                .param("areaGroup", row.areaGroup())
                .param("floor", row.floor())
                .param("aptDong", row.aptDong())
                .param("cancelled", row.cancelled())
                .param("naturalKey", naturalKey)
                .query(Boolean.class)
                .list();
        if (result.isEmpty()) {
            return UpsertOutcome.UNCHANGED;
        }
        return result.get(0) ? UpsertOutcome.INSERTED : UpsertOutcome.UPDATED;
    }

    private enum UpsertOutcome { INSERTED, UPDATED, UNCHANGED }
}
