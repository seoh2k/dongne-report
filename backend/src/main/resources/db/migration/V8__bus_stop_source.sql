-- 버스정류장 출처(결정 009). TAGO는 서울을 제공하지 않아 서울은 서울시 버스정류소 위치정보 파일로 넣는다.
-- 파일로 넣은 정류장은 다시 받지 않으므로 "60일 넘게 다시 보이지 않으면 뺀다"(결정 007)를 적용하지 않는다.
ALTER TABLE bus_stop
    ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'TAGO'
        CHECK (source IN ('TAGO', 'SEOUL_FILE')),
    -- 파일로 넣은 정류장의 자료 기준일. TAGO 정류장은 비워 두고 fetched_at을 쓴다.
    ADD COLUMN base_date DATE;
