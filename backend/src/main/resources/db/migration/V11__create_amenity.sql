-- 주변 생활시설(결정 012). 병·의원, 약국, 편의점은 소상공인시장진흥공단 상가(상권)정보 파일에서,
-- 공원은 전국도시공원정보표준데이터 파일에서 적재한다. 두 파일 모두 좌표가 들어 있어 따로 변환하지 않는다.
-- 파일을 적재할 때마다 그 출처(source)의 줄을 모두 바꾼다.
CREATE TABLE amenity (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- STORE(상가정보) 또는 PARK(도시공원)
    source     VARCHAR(10)  NOT NULL CHECK (source IN ('STORE', 'PARK')),
    -- 상가업소번호 또는 공원 관리번호
    source_id  VARCHAR(40)  NOT NULL,
    kind       VARCHAR(20)  NOT NULL CHECK (kind IN ('CLINIC', 'PHARMACY', 'CONVENIENCE', 'PARK')),
    -- 상가는 상권업종소분류코드(예: Q10201), 공원은 공원구분(예: 근린공원)
    detail     VARCHAR(40),
    name       VARCHAR(200) NOT NULL,
    location   geography(Point, 4326) NOT NULL,
    -- 공원 면적(제곱미터). 상가는 비어 있다.
    area_m2    NUMERIC(14, 1),
    base_date  DATE,
    loaded_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_amenity_source UNIQUE (source, source_id)
);

CREATE INDEX idx_amenity_location ON amenity USING GIST (location);
