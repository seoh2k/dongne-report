-- 실거래 단지. 결정 002에 따라 실거래 자료의 단지 식별값(apt_seq)을 기준으로 삼는다.
CREATE TABLE complex (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    apt_seq      VARCHAR(20)  NOT NULL UNIQUE,
    name         VARCHAR(100) NOT NULL,
    sgg_code     CHAR(5)      NOT NULL,
    umd_name     VARCHAR(30)  NOT NULL,
    jibun        VARCHAR(30),
    -- 시도와 시군구를 뺀 도로명과 건물번호. 예: 금산로 91
    road_address VARCHAR(200),
    build_year   SMALLINT,
    -- 단지 목록과 연결되면 채운다. 단지 목록 테이블을 만들 때 외래 키를 건다.
    kapt_code    VARCHAR(20),
    link_status  VARCHAR(10)  NOT NULL DEFAULT 'NONE'
        CHECK (link_status IN ('LINKED', 'AMBIGUOUS', 'NONE')),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 아파트 매매 실거래.
CREATE TABLE apt_trade (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    complex_id     BIGINT        NOT NULL REFERENCES complex (id),
    deal_date      DATE          NOT NULL,
    -- 실수 오차를 피하려고 만 원 단위 정수로 저장한다.
    amount_manwon  INTEGER       NOT NULL CHECK (amount_manwon > 0),
    exclusive_area NUMERIC(9, 4) NOT NULL CHECK (exclusive_area > 0),
    -- 화면 면적 탭용. 전용면적의 소수점 이하를 버린 값.
    area_group     SMALLINT      NOT NULL,
    floor          SMALLINT,
    -- 중복 판별에만 쓴다. 화면과 API 응답에 내보내지 않는다.
    apt_dong       VARCHAR(30),
    cancelled      BOOLEAN       NOT NULL DEFAULT FALSE,
    -- 실거래 자료에 거래 고유번호가 없어 여러 항목을 이어 만든 키. 중복 저장을 막는다.
    natural_key    VARCHAR(200)  NOT NULL UNIQUE,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- 리포트 조회: 단지와 면적별로 최근 거래부터 읽는다. 해제된 거래는 조회하지 않는다.
CREATE INDEX idx_apt_trade_report
    ON apt_trade (complex_id, area_group, deal_date DESC)
    WHERE NOT cancelled;

-- 수집 작업 실행 기록. 대상 하나(지역과 거래월)마다 한 줄씩 남긴다.
CREATE TABLE ingest_run (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_name      VARCHAR(50)  NOT NULL,
    target        VARCHAR(50)  NOT NULL,
    status        VARCHAR(10)  NOT NULL CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    row_count     INTEGER,
    error_message VARCHAR(1000),
    started_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finished_at   TIMESTAMPTZ
);

CREATE INDEX idx_ingest_run_job_target ON ingest_run (job_name, target, started_at DESC);
