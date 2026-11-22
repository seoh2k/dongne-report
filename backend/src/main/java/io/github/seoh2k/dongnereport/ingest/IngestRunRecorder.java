package io.github.seoh2k.dongnereport.ingest;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 수집 실행 기록을 남긴다. 저장 트랜잭션이 실패해도 기록은 남아야 하므로 트랜잭션 밖에서 바로 커밋한다.
 */
@Component
public class IngestRunRecorder {

    private static final int MAX_MESSAGE_LENGTH = 1000;

    private final JdbcClient jdbc;

    public IngestRunRecorder(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long start(String jobName, String target) {
        return jdbc.sql("""
                        INSERT INTO ingest_run (job_name, target, status)
                        VALUES (:jobName, :target, 'RUNNING')
                        RETURNING id
                        """)
                .param("jobName", jobName)
                .param("target", target)
                .query(Long.class)
                .single();
    }

    public void succeed(long runId, int rowCount) {
        jdbc.sql("""
                        UPDATE ingest_run
                        SET status = 'SUCCESS', row_count = :rowCount, finished_at = now()
                        WHERE id = :id
                        """)
                .param("rowCount", rowCount)
                .param("id", runId)
                .update();
    }

    public void fail(long runId, String message) {
        String safe = message == null ? "알 수 없는 오류" : message;
        if (safe.length() > MAX_MESSAGE_LENGTH) {
            safe = safe.substring(0, MAX_MESSAGE_LENGTH);
        }
        jdbc.sql("""
                        UPDATE ingest_run
                        SET status = 'FAILED', error_message = :message, finished_at = now()
                        WHERE id = :id
                        """)
                .param("message", safe)
                .param("id", runId)
                .update();
    }
}
