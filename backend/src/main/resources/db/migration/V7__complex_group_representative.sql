-- 묶음의 대표 건물(해제되지 않은 거래가 가장 많은 건물, 결정 006)을 미리 계산해 둔다.
-- 지역을 서울·경기로 넓히면 거래가 수십만 건이라, 요청마다 거래를 세면 느려진다(결정 009).
-- 수집이 끝날 때와 서버를 시작할 때 다시 계산한다.
ALTER TABLE complex_group ADD COLUMN representative_complex_id BIGINT REFERENCES complex (id);

UPDATE complex_group g
SET representative_complex_id = r.id
FROM (
    SELECT DISTINCT ON (c.group_id) c.group_id, c.id
    FROM complex c
    LEFT JOIN apt_trade t ON t.complex_id = c.id AND NOT t.cancelled
    WHERE c.group_id IS NOT NULL
    GROUP BY c.group_id, c.id
    ORDER BY c.group_id, count(t.id) DESC, c.id
) r
WHERE g.id = r.group_id;

-- 지도 범위 조회(결정 009)에서 좌표로 단지를 찾는다.
CREATE INDEX idx_complex_location_location ON complex_location USING GIST (location);
