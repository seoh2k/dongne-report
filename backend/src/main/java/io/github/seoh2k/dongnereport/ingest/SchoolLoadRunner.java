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

import io.github.seoh2k.dongnereport.facility.SchoolCsvReader;
import io.github.seoh2k.dongnereport.facility.SchoolStore;

/**
 * dongne.load.school-file에 학교 파일 경로를 주고 실행하면 시작할 때 학교 표를 그 파일로 바꾼다.
 * 학교 파일은 공공데이터포털에서 사람이 내려받는다. 실거래 3년치 수집과 같은 이유로 관리용 API를 열지 않았다.
 */
@Component
@Order(5)
@ConditionalOnProperty(name = "dongne.load.school-file")
public class SchoolLoadRunner implements ApplicationRunner {

    static final String JOB_NAME = "school";
    private static final Logger log = LoggerFactory.getLogger(SchoolLoadRunner.class);

    private final SchoolCsvReader reader;
    private final SchoolStore store;
    private final IngestRunRecorder recorder;
    private final Path file;

    public SchoolLoadRunner(SchoolCsvReader reader, SchoolStore store, IngestRunRecorder recorder,
                            @Value("${dongne.load.school-file}") String file) {
        this.reader = reader;
        this.store = store;
        this.recorder = recorder;
        this.file = Path.of(file);
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        long runId = recorder.start(JOB_NAME, file.getFileName().toString());
        try {
            SchoolCsvReader.Result result = reader.read(Files.readAllBytes(file));
            if (result.schools().isEmpty()) {
                // 잘못된 파일로 기존 학교를 모두 지우지 않게 한다.
                throw new IllegalArgumentException("적재할 학교가 없음. 파일을 확인해 주세요");
            }
            int saved = store.replaceAll(result.schools());
            recorder.succeed(runId, saved);
            log.info("학교 적재 완료: 저장 {}, 대상 아님(학교급, 운영상태) {}, 값 오류 {}",
                    saved, result.otherLevelOrClosed(), result.invalid());
        } catch (IOException | RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }
}
