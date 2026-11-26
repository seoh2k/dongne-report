package io.github.seoh2k.dongnereport.ingest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.facility.StationCsvReader;
import io.github.seoh2k.dongnereport.facility.StationStore;

/**
 * dongne.load.station-file에 역 CSV 경로를 주고 실행하면 시작할 때 역 표를 그 파일로 바꾼다.
 * 학교 파일 적재(SchoolLoadRunner)와 같은 방식이다.
 */
@Component
@Order(6)
@ConditionalOnProperty(name = "dongne.load.station-file")
public class StationLoadRunner implements ApplicationRunner {

    static final String JOB_NAME = "station";
    private static final Logger log = LoggerFactory.getLogger(StationLoadRunner.class);

    private final StationCsvReader reader;
    private final StationStore store;
    private final IngestRunRecorder recorder;
    private final Path file;

    public StationLoadRunner(StationCsvReader reader, StationStore store, IngestRunRecorder recorder,
                             @Value("${dongne.load.station-file}") String file) {
        this.reader = reader;
        this.store = store;
        this.recorder = recorder;
        this.file = Path.of(file);
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        long runId = recorder.start(JOB_NAME, file.getFileName().toString());
        try {
            StationCsvReader.Result result = reader.read(Files.readAllBytes(file));
            if (result.stations().isEmpty()) {
                throw new IllegalArgumentException("적재할 역이 없음. 파일을 확인해 주세요");
            }
            int saved = store.replaceAll(result.stations());
            recorder.succeed(runId, saved);
            log.info("역 적재 완료: 저장 {}, 값 오류 {}", saved, result.invalid());
        } catch (IOException | RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }
}
