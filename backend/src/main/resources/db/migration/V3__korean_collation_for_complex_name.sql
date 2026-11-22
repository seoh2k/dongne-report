-- DB 기본 정렬 규칙(en_US.utf8)은 한글을 가나다순으로 정렬하지 않는다. 예: "주공"이 "산본"보다 앞에 온다.
-- 단지명은 한국어 ICU 정렬 규칙을 쓴다. 한글은 가나다순, 그다음 영문 순서가 된다.
ALTER TABLE complex
    ALTER COLUMN name TYPE VARCHAR(100) COLLATE "ko-KR-x-icu";
