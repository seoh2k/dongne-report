-- 공동주택관리정보시스템(K-apt)의 단지 정보. 결정 002에 따라 실거래 단지(complex)에 주소로 연결해 추가 정보로만 쓴다.
-- 단지 목록 API에서 코드와 이름을 받고, 기본 정보와 상세 정보 API로 나머지를 채운다.
CREATE TABLE kapt_complex (
    kapt_code           VARCHAR(20)  PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    -- 법정동 코드 앞 5자리. 실거래의 시군구 코드와 같다.
    sgg_code            CHAR(5)      NOT NULL,
    bjd_code            CHAR(10)     NOT NULL,
    -- 연결용 주소. 기본 정보의 지번 주소와 도로명 주소에서 시도와 시군구를 뺀 값이다.
    -- 실거래 단지의 umd_name, jibun, road_address와 같은 형식으로 맞춘다. 예: 당동 / 960-4 / 용호1로46번길 3
    umd_name            VARCHAR(30),
    jibun               VARCHAR(30),
    road_address        VARCHAR(200),
    household_count     INTEGER,
    building_count      INTEGER,
    top_floor           INTEGER,
    -- 사용승인일
    approval_date       DATE,
    heating             VARCHAR(30),
    hall_type           VARCHAR(30),
    parking_ground      INTEGER,
    parking_underground INTEGER,
    -- 기본 정보와 상세 정보를 마지막으로 받은 시각. NULL이면 아직 받지 못했다.
    info_fetched_at     TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_kapt_complex_sgg ON kapt_complex (sgg_code, info_fetched_at);
CREATE INDEX idx_kapt_complex_jibun ON kapt_complex (sgg_code, umd_name, jibun);
CREATE INDEX idx_kapt_complex_road ON kapt_complex (sgg_code, road_address);

-- V2에서 미뤄 둔 외래 키. 연결은 수집 배치가 다시 계산한다.
ALTER TABLE complex
    ADD CONSTRAINT fk_complex_kapt_code FOREIGN KEY (kapt_code) REFERENCES kapt_complex (kapt_code);
