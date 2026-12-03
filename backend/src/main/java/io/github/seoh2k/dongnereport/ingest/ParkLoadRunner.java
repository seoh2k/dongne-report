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

import io.github.seoh2k.dongnereport.facility.AmenitySource;
import io.github.seoh2k.dongnereport.facility.AmenityStore;
import io.github.seoh2k.dongnereport.facility.ParkCsvReader;

/**
 * dongne.load.park-file에 전국도시공원정보표준데이터 CSV 경로를 주고 실행하면 시작할 때 공원을 그 파일로 바꾼다(결정 012).
 */
@Component
@Order(9)
@ConditionalOnProperty(name = "dongne.load.park-file")
public class ParkLoadRunner implements ApplicationRunner {

    static final String JOB_NAME = "park";
    private static final Logger log = LoggerFactory.getLogger(ParkLoadRunner.class);

    private final ParkCsvReader reader;
    private final AmenityStore store;
    private final IngestRunRecorder recorder;
    private final Path file;

    public ParkLoadRunner(ParkCsvReader reader, AmenityStore store, IngestRunRecorder recorder,
                          @Value("${dongne.load.park-file}") String file) {
        this.reader = reader;
        this.store = store;
        this.recorder = recorder;
        this.file = Path.of(file);
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        long runId = recorder.start(JOB_NAME, file.getFileName().toString());
        try {
            ParkCsvReader.Result result = reader.read(Files.readAllBytes(file));
            if (result.parks().isEmpty()) {
                throw new IllegalArgumentException("적재할 공원이 없음. 파일을 확인해 주세요");
            }
            int saved = store.replaceSource(AmenitySource.PARK, result.parks());
            recorder.succeed(runId, saved);
            log.info("공원 적재 완료: 저장 {}, 대상 아님(묘지공원) {}, 값 오류 {}",
                    saved, result.excluded(), result.invalid());
        } catch (IOException | RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }
}
