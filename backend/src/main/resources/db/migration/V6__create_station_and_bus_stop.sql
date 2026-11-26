-- 도시철도 역. 전국도시철도역사정보표준데이터 파일(엑셀에서 CSV로 저장한 것)을 적재한다.
-- 파일은 역과 노선 한 쌍이 한 줄이다. 금정역처럼 여러 노선이 서는 역은 여러 줄이 되고, 화면에서 한 줄로 묶는다.
-- 파일을 적재할 때마다 표 전체를 바꾼다.
CREATE TABLE station (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- 파일의 역번호. 비어 있을 수 있다.
    station_code VARCHAR(30),
    name         VARCHAR(100) NOT NULL,
    line_name    VARCHAR(100) NOT NULL,
    location     geography(Point, 4326) NOT NULL,
    base_date    DATE,
    loaded_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_station_location ON station USING GIST (location);

-- 버스정류장. TAGO 좌표기반근접정류소 조회(반경 500m)로 단지마다 받아 넣거나 고친다.
-- 사라진 정류장은 지우지 않고, 오래 다시 보이지 않으면 조회에서 뺀다(결정 007).
CREATE TABLE bus_stop (
    node_id    VARCHAR(30)  PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    city_code  INTEGER,
    location   geography(Point, 4326) NOT NULL,
    -- 마지막으로 응답에 나온 시각
    fetched_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_bus_stop_location ON bus_stop USING GIST (location);
