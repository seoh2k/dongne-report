package io.github.seoh2k.dongnereport.ingest;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.facility.AmenityRecord;
import io.github.seoh2k.dongnereport.facility.AmenitySource;
import io.github.seoh2k.dongnereport.facility.AmenityStore;
import io.github.seoh2k.dongnereport.facility.StoreCsvReader;

/**
 * dongne.load.store-files에 상가(상권)정보 시도별 CSV 경로를 쉼표로 이어 주고 실행하면,
 * 시작할 때 병·의원, 약국, 편의점을 그 파일들의 내용으로 바꾼다(결정 012).
 * 준 파일들이 상가 전체를 대신하므로 서울, 경기, 인천 파일을 한 번에 준다.
 *
 * <p>파일에는 기준일 열이 없다. dongne.load.store-base-date를 주면 그 날짜를, 없으면 파일 이름의 연월(예: _202609)의
 * 마지막 날을 쓴다.
 */
@Component
@Order(8)
@ConditionalOnProperty(name = "dongne.load.store-files")
public class StoreLoadRunner implements ApplicationRunner {

    static final String JOB_NAME = "store";
    private static final Logger log = LoggerFactory.getLogger(StoreLoadRunner.class);

    private final StoreCsvReader reader;
    private final AmenityStore store;
    private final IngestRunRecorder recorder;
    private final List<Path> files;
    private final LocalDate baseDate;

    public StoreLoadRunner(StoreCsvReader reader, AmenityStore store, IngestRunRecorder recorder,
                           @Value("${dongne.load.store-files}") String files,
                           @Value("${dongne.load.store-base-date:}") String baseDate) {
        this.reader = reader;
        this.store = store;
        this.recorder = recorder;
        this.files = Arrays.stream(files.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Path::of)
                .toList();
        this.baseDate = baseDate.isBlank() ? null : LocalDate.parse(baseDate.trim());
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        String target = files.stream().map(path -> path.getFileName().toString()).reduce((a, b) -> a + "," + b)
                .orElse("");
        long runId = recorder.start(JOB_NAME, target.length() > 50 ? target.substring(0, 50) : target);
        try {
            List<AmenityRecord> records = new ArrayList<>();
            int other = 0;
            int invalid = 0;
            for (Path file : files) {
                LocalDate date = baseDate != null ? baseDate
                        : StoreCsvReader.baseDateFromFileName(file.getFileName().toString()).orElse(null);
                // 상가정보 파일은 UTF-8이다(파일과 함께 오는 안내문). 수백 MB라 한 줄씩 읽는다.
                try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    StoreCsvReader.Result result = reader.read(in, date);
                    records.addAll(result.records());
                    other += result.otherIndustry();
                    invalid += result.invalid();
                    log.info("상가정보 읽음 {}: 대상 {}, 기준일 {}", file.getFileName(), result.records().size(), date);
                }
            }
            if (records.isEmpty()) {
                // 잘못된 파일로 기존 상가를 모두 지우지 않게 한다.
                throw new IllegalArgumentException("적재할 병·의원, 약국, 편의점이 없음. 파일을 확인해 주세요");
            }
            int saved = store.replaceSource(AmenitySource.STORE, records);
            recorder.succeed(runId, saved);
            log.info("상가정보 적재 완료: 저장 {}, 대상 업종 아님 {}, 값 오류 {}", saved, other, invalid);
        } catch (IOException | RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }
}
