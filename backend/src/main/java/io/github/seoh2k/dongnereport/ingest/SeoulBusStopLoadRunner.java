package io.github.seoh2k.dongnereport.ingest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.facility.BusStopStore;
import io.github.seoh2k.dongnereport.facility.SeoulBusStopCsvReader;

/**
 * dongne.load.seoul-bus-stop-file에 서울시 버스정류소 위치정보 CSV 경로를 주고 실행하면,
 * 시작할 때 서울 파일 정류장을 그 파일로 바꾼다(결정 009). TAGO로 받은 경기 정류장은 건드리지 않는다.
 * dongne.load.seoul-bus-stop-base-date에 파일의 기준일(예: 2020-12-31)을 주면 리포트에 그 날짜를 보여준다.
 */
@Component
@Order(7)
@ConditionalOnProperty(name = "dongne.load.seoul-bus-stop-file")
public class SeoulBusStopLoadRunner implements ApplicationRunner {

    static final String JOB_NAME = "seoul-bus-stop";
    private static final Logger log = LoggerFactory.getLogger(SeoulBusStopLoadRunner.class);

    private final SeoulBusStopCsvReader reader;
    private final BusStopStore store;
    private final IngestRunRecorder recorder;
    private final Path file;
    private final LocalDate baseDate;

    public SeoulBusStopLoadRunner(SeoulBusStopCsvReader reader, BusStopStore store, IngestRunRecorder recorder,
                                  @Value("${dongne.load.seoul-bus-stop-file}") String file,
                                  @Value("${dongne.load.seoul-bus-stop-base-date:}") String baseDate) {
        this.reader = reader;
        this.store = store;
        this.recorder = recorder;
        this.file = Path.of(file);
        this.baseDate = baseDate.isBlank() ? null : LocalDate.parse(baseDate.trim());
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        long runId = recorder.start(JOB_NAME, file.getFileName().toString());
        try {
            SeoulBusStopCsvReader.Result result = reader.read(Files.readAllBytes(file));
            if (result.stops().isEmpty()) {
                throw new IllegalArgumentException("적재할 정류장이 없음. 파일을 확인해 주세요");
            }
            int saved = store.replaceSeoulFile(result.stops(), baseDate);
            recorder.succeed(runId, saved);
            log.info("서울 버스정류장 적재 완료: 저장 {}, 값 오류 {}, 버스정류장 아님 {}", saved, result.invalid(), result.notBus());
        } catch (IOException | RuntimeException e) {
            recorder.fail(runId, e.getClass().getSimpleName() + ": " + e.getMessage());
            throw e;
        }
    }
}
