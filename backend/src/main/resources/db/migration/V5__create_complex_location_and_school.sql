-- 실거래 단지(건물)의 좌표. 결정 003에 따라 갱신형 캐시로 관리한다.
-- 주소는 도로명을 먼저 쓰고, 도로명이 없거나 찾지 못하면 지번을 쓴다(결정 006).
CREATE TABLE complex_location (
    complex_id   BIGINT PRIMARY KEY REFERENCES complex (id),
    location     geography(Point, 4326) NOT NULL,
    -- 좌표를 준 곳. 예: KAKAO
    source       VARCHAR(20)  NOT NULL,
    -- 변환에 쓴 주소. 도로명으로 찾았는지 지번으로 찾았는지 나중에 확인하려고 남긴다.
    address_used VARCHAR(300) NOT NULL,
    geocoded_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- 이 시각이 지나면 다시 변환한다.
    expires_at   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_complex_location_expires_at ON complex_location (expires_at);

-- 학교 위치. 전국초중등학교위치표준데이터 파일에서 운영 중인 초, 중, 고등학교만 넣는다.
-- 파일을 적재할 때마다 표 전체를 바꾼다.
CREATE TABLE school (
    school_id    VARCHAR(20)  PRIMARY KEY,
    name         VARCHAR(100) NOT NULL,
    level        VARCHAR(10)  NOT NULL CHECK (level IN ('ELEMENTARY', 'MIDDLE', 'HIGH')),
    branch       BOOLEAN      NOT NULL DEFAULT FALSE,
    road_address VARCHAR(300),
    location     geography(Point, 4326) NOT NULL,
    -- 파일의 데이터기준일자
    base_date    DATE,
    loaded_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 단지에서 반경 안의 학교를 찾는 공간 검색용
CREATE INDEX idx_school_location ON school USING GIST (location);
