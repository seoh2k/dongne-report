package io.github.seoh2k.dongnereport.ingest;

/** 수집 작업 한 번의 결과 */
public record IngestSummary(int targets, int succeeded, int failed, int inserted, int updated, int skipped) {

    static IngestSummary skippedBecauseRunning() {
        return new IngestSummary(0, 0, 0, 0, 0, 0);
    }
}
