package io.github.seoh2k.dongnereport.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.seoh2k.dongnereport.IntegrationTest;
import io.github.seoh2k.dongnereport.complex.KaptComplexStore;
import io.github.seoh2k.dongnereport.external.ExternalApiException;
import io.github.seoh2k.dongnereport.external.kapt.KaptInfo;
import io.github.seoh2k.dongnereport.external.kapt.KaptListItem;
import io.github.seoh2k.dongnereport.external.kapt.KaptSource;

@IntegrationTest
class KaptIngestJobTest {

    private static final Instant NOW = Instant.parse("2026-12-01T21:00:00Z");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    KaptComplexStore store;

    @Autowired
    IngestRunRecorder recorder;

    private final FakeSource source = new FakeSource();

    @BeforeEach
    void setUp() {
        jdbc.sql("TRUNCATE apt_trade, complex, complex_group, kapt_complex, ingest_run RESTART IDENTITY CASCADE")
                .update();
    }

    private KaptIngestJob job(int maxPerRun, Instant now) {
        return new KaptIngestJob(store, source, recorder, List.of("41410"),
                new KaptIngestProperties(Duration.ZERO, Duration.ofDays(30), maxPerRun),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void linksByJibunOrRoadAndLeavesAmbiguousUnlinked() {
        long byJibun = insertComplex("41410-1", "당동", "960-4", "다른로 1");
        long byRoad = insertComplex("41410-2", "당동", "1", "용호1로 55");
        long ambiguous = insertComplex("41410-3", "당동", "737-7", "금당로 102");
        long none = insertComplex("41410-4", "당동", "999", "없는로 9");
        source.add(info("A1", "경기도 군포시 당동 960-4 가단지", "경기도 군포시 용호1로46번길 3"));
        source.add(info("A2", "경기도 군포시 당동 957-2 나단지", "경기도 군포시 용호1로 55"));
        // 지번은 A3, 도로명은 A4와 같아 후보가 둘이다.
        source.add(info("A3", "경기도 군포시 당동 737-7 다단지", "경기도 군포시 다른길 1"));
        source.add(info("A4", "경기도 군포시 당동 1-1 라단지", "경기도 군포시 금당로 102"));

        KaptIngestJob.Result result = job(100, NOW).run();

        assertThat(result.listed()).isEqualTo(4);
        assertThat(result.fetched()).isEqualTo(4);
        assertThat(result.linkedComplexes()).isEqualTo(2);
        assertThat(link(byJibun)).isEqualTo("A1/LINKED");
        assertThat(link(byRoad)).isEqualTo("A2/LINKED");
        assertThat(link(ambiguous)).isEqualTo("null/AMBIGUOUS");
        assertThat(link(none)).isEqualTo("null/NONE");
        assertThat(jdbc.sql("SELECT household_count FROM kapt_complex WHERE kapt_code = 'A1'")
                .query(Integer.class).single()).isEqualTo(100);
    }

    @Test
    void runningAgainWithinTtlDoesNotCallInfoAgain() {
        source.add(info("A1", "경기도 군포시 당동 960-4 가단지", "경기도 군포시 용호1로46번길 3"));
        job(100, NOW).run();

        job(100, NOW.plus(Duration.ofDays(1))).run();
        assertThat(source.infoCalls).hasSize(1);
        assertThat(count("SELECT count(*) FROM kapt_complex")).isEqualTo(1);

        job(100, NOW.plus(Duration.ofDays(31))).run();
        assertThat(source.infoCalls).hasSize(2);
    }

    @Test
    void fetchesAtMostLimitPerRunOldestFirst() {
        source.add(info("A1", "경기도 군포시 당동 1 가", null));
        source.add(info("A2", "경기도 군포시 당동 2 나", null));
        source.add(info("A3", "경기도 군포시 당동 3 다", null));

        job(2, NOW).run();
        assertThat(source.infoCalls).containsExactly("A1", "A2");

        job(2, NOW.plus(Duration.ofMinutes(1))).run();
        assertThat(source.infoCalls).containsExactly("A1", "A2", "A3");
    }

    @Test
    void temporaryFailureSkipsOnlyThatComplexAndMissingIsNotAskedAgain() {
        source.add(info("A1", "경기도 군포시 당동 1 가", null));
        source.add(info("A2", "경기도 군포시 당동 2 나", null));
        source.list.add(new KaptListItem("A9", "사라진단지", "4141010100"));
        source.failing.add("A1");

        KaptIngestJob.Result result = job(100, NOW).run();

        assertThat(result.failed()).isEqualTo(1);
        assertThat(result.fetched()).isEqualTo(1);
        assertThat(result.missing()).isEqualTo(1);

        source.failing.clear();
        source.infoCalls.clear();
        job(100, NOW.plus(Duration.ofHours(1))).run();
        assertThat(source.infoCalls).containsExactly("A1");
    }

    @Test
    void keyErrorStopsAndIsRecorded() {
        source.listError = new ExternalApiException("단지 정보 API 오류 (코드 30)", false);

        assertThatThrownBy(() -> job(100, NOW).run()).isInstanceOf(ExternalApiException.class);
        assertThat(jdbc.sql("SELECT status FROM ingest_run").query(String.class).single()).isEqualTo("FAILED");
    }

    @Test
    void skipsListItemsWithoutValidLegalDongCode() {
        source.list.add(new KaptListItem("A1", "가", "41410"));
        source.list.add(new KaptListItem(" ", "나", "4141010100"));

        assertThat(job(100, NOW).run().listed()).isZero();
    }

    private static KaptInfo info(String code, String address, String road) {
        return new KaptInfo(code, "단지" + code, "4141010100", address, road, 100, 2, 15,
                LocalDate.of(2000, 1, 1), "지역난방", "계단식", 10, 20);
    }

    private long insertComplex(String aptSeq, String umd, String jibun, String road) {
        return jdbc.sql("""
                        INSERT INTO complex (apt_seq, name, sgg_code, umd_name, jibun, road_address)
                        VALUES (:aptSeq, '단지', '41410', :umd, :jibun, :road)
                        RETURNING id
                        """)
                .param("aptSeq", aptSeq)
                .param("umd", umd)
                .param("jibun", jibun)
                .param("road", road)
                .query(Long.class)
                .single();
    }

    private String link(long complexId) {
        return jdbc.sql("SELECT coalesce(kapt_code, 'null') || '/' || link_status FROM complex WHERE id = :id")
                .param("id", complexId)
                .query(String.class)
                .single();
    }

    private int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }

    private static class FakeSource implements KaptSource {

        final List<KaptListItem> list = new ArrayList<>();
        final Map<String, KaptInfo> infos = new HashMap<>();
        final Set<String> failing = new HashSet<>();
        final List<String> infoCalls = new ArrayList<>();
        ExternalApiException listError;

        void add(KaptInfo info) {
            list.add(new KaptListItem(info.kaptCode(), info.name(), info.bjdCode()));
            infos.put(info.kaptCode(), info);
        }

        @Override
        public List<KaptListItem> listBySigungu(String sggCode) {
            if (listError != null) {
                throw listError;
            }
            return List.copyOf(list);
        }

        @Override
        public Optional<KaptInfo> fetchInfo(String kaptCode) {
            infoCalls.add(kaptCode);
            if (failing.contains(kaptCode)) {
                throw new ExternalApiException("단지 정보 API HTTP 오류: 503", true);
            }
            return Optional.ofNullable(infos.get(kaptCode));
        }
    }
}
