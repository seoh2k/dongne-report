-- 사용자에게 보여주는 단지 단위. 결정 004 참고.
-- 실거래 자료는 동 하나짜리 단지를 "대원칸타빌(102동)"처럼 동별로 따로 기록한다.
-- 이름에서 동 표시를 지우고, 같은 법정동에서 정리한 이름이 같으면 하나의 단지로 묶는다.
CREATE TABLE complex_group (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sgg_code   CHAR(5)      NOT NULL,
    umd_name   VARCHAR(30)  NOT NULL,
    -- 묶는 기준. 보통 표시 이름과 같고, 예외 표로 바꿀 수 있다.
    group_key  VARCHAR(100) NOT NULL,
    -- 사용자에게 보여주는 이름. 동 번호를 포함하지 않는다.
    name       VARCHAR(100) COLLATE "ko-KR-x-icu" NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (sgg_code, umd_name, group_key)
);

ALTER TABLE complex ADD COLUMN group_id BIGINT REFERENCES complex_group (id);
CREATE INDEX idx_complex_group_id ON complex (group_id);

-- 이름 규칙으로 제대로 묶이지 않는 단지를 직접 지정한다.
CREATE TABLE complex_group_override (
    apt_seq   VARCHAR(20)  PRIMARY KEY,
    group_key VARCHAR(100) NOT NULL,
    name      VARCHAR(100) NOT NULL,
    reason    VARCHAR(300) NOT NULL
);

-- 상훈(당정동): 한세로4번길 10의 A동(1007-6)과 B동은 이름 규칙대로 "상훈"으로 묶이고,
-- 한세로78번길 3의 A동(976-2)과 "상훈비동"(B동의 한글 표기)은 별개 단지로 따로 묶는다.
INSERT INTO complex_group_override (apt_seq, group_key, name, reason) VALUES
    ('41410-1244', '상훈|한세로78번길3', '상훈', '상훈(A동)(976-2): 한세로4번길 10의 상훈과 다른 위치에 있는 별개 단지'),
    ('41410-1248', '상훈|한세로78번길3', '상훈', '상훈비동: B동의 한글 표기, 976-2와 같은 주소');
