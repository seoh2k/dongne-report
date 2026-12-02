# 동네 리포트

아파트를 검색하면 실거래가, 가까운 학교, 교통 정보를 한 장으로 정리해 주는 서비스. 개인 포트폴리오이자 설계 공부용 프로젝트다.

## 먼저 읽을 문서

- `docs/01-requirements.md`: 주 사용자, 첫 버전 범위, 완성 기준
- `docs/02-api-research.md`: 외부 데이터의 제공 범위, 호출 결과, 주의점
- `docs/03-screens.md`: 검색, 리포트, 지도 화면과 항목별 상태
- `docs/04-system-design.md`: 구성도, 수집 배치, ERD, API 명세
- `docs/decisions/`: 설계 결정 기록. 결정을 바꾸면 기존 파일을 고치지 말고 새 번호로 추가한다

## 작업 방식

- 사용자에게 보이는 글은 중간 안내까지 모두 한국어로 쓴다.

- 사용자는 설계를 배우면서 만들고 싶어 한다. 설계 판단이 필요한 곳은 바로 정하지 말고, 선택지와 추천을 설명한 뒤 사용자가 고르게 한다.
- 구현은 Claude가 끝까지 직접 한다. 과제를 내거나 코드를 비워두지 않는다. 끝나면 서버를 띄워 실제로 확인하고, 무엇을 왜 그렇게 했는지 설명한다.
- 파일을 만들기 전에 같은 경로에 파일이 있는지 확인한다. 다른 세션이 만든 파일을 덮어쓰지 않는다.
- 문서, 주석, 커밋 메시지, 사용자 안내는 한국어로 쓴다.
- 커밋과 푸시는 사용자가 요청할 때만 한다. 브랜치는 `main` 하나를 쓴다.
- 확인하지 않은 것은 확인했다고 말하지 않는다. 외부 API의 조건이나 동작은 문서나 실제 호출로 확인하고, 못 했으면 그렇게 적는다.

## 구성과 실행

- `backend/`: Spring Boot 4.2, Java 17, Gradle. 패키지 `io.github.seoh2k.dongnereport`
- `frontend/`: React 19, TypeScript, Vite. 개발 서버가 `/api`를 `localhost:8080`으로 넘긴다
- DB: PostgreSQL 17 + PostGIS 3.7. `backend/docker/postgis/Dockerfile`로 빌드한다. 공식 `postgis/postgis` 이미지는 Apple Silicon용이 없어서 쓰지 않는다

```bash
cd backend && ./gradlew bootRun     # DB(compose.yaml)를 자동으로 띄운다
cd backend && ./gradlew test        # Testcontainers로 임시 DB를 띄운다. Docker 필요
cd frontend && npm run dev
cd frontend && npm test             # Vitest + Testing Library, 백엔드 없이 fetch를 가짜로 바꿔 실행
cd frontend && npm run build && npm run lint
```

- Docker Desktop의 `docker` 명령어는 `~/.docker/bin`에 있다. 셸에서 찾지 못하면 `export PATH="$HOME/.docker/bin:$PATH"`를 붙인다.
- Java 17이 기본이 아닐 수 있다. 필요하면 `JAVA_HOME=$(/usr/libexec/java_home -v 17)`을 붙인다.

## 지켜야 할 규칙

- **비밀 값:** API 키는 맨 위 폴더의 `.env`에만 둔다(`DATA_GO_KR_API_KEY`, `KAKAO_REST_API_KEY`, 지도용 `VITE_KAKAO_JS_KEY`). 프론트엔드는 `envDir: '..'`로 이 파일을 읽고 `VITE_`로 시작하는 값만 화면 코드에 넣는다. Git에 올리지 않고, 키 값을 출력하거나 로그, 예외 메시지, 문서에 남기지 않는다. 외부 API 오류 메시지에는 요청 주소를 넣지 않는다.
- **DB 구조:** 테이블은 Flyway 마이그레이션(`backend/src/main/resources/db/migration`)으로만 바꾼다. JPA는 `ddl-auto=validate`다. 이미 적용된 마이그레이션 파일은 고치지 않는다.
- **한글 정렬:** DB 기본 정렬 규칙(`en_US.utf8`)은 한글을 가나다순으로 정렬하지 않는다. 한글로 정렬하는 컬럼은 `COLLATE "ko-KR-x-icu"`를 쓴다(예: `complex.name`).
- **조회와 수집 분리:** 사용자 요청은 우리 DB만 읽는다. 외부 API는 배치에서만 부르고, 외부 호출은 저장 트랜잭션 밖에서 끝낸다.
- **외부 응답 검증:** 공공데이터포털은 HTTP 200으로 오류 본문을 보내기도 한다. 본문의 결과 코드를 확인하고, 일시 오류만 재시도한다.
- **외부 연동은 인터페이스 뒤에:** 예: `TradeSource`, `Geocoder`, `BusStopSource`. 테스트에서는 가짜 구현으로 바꾼다.
- **다시 실행해도 같은 결과:** 수집은 같은 대상을 여러 번 실행해도 중복이 생기면 안 된다. 실거래는 `natural_key`로 판별한다.
- **개인정보:** 거래의 동(`apt_dong`)은 중복 판별에만 쓰고 화면과 API 응답에 내보내지 않는다. 소유자나 거주자를 추정할 수 있는 정보를 보여주지 않는다.
- **대표 건물:** 묶음의 대표 건물은 `complex_group.representative_complex_id`에 미리 계산해 둔다(결정 009). 요청마다 거래를 세지 않는다. 거래를 바꾸는 작업 뒤에는 `ComplexGroupService.refreshRepresentatives()`를 부른다.
- **단지 묶음:** 사용자에게 보여주는 단지는 `complex_group`이다(결정 004). 실거래 단지(`complex`)의 이름은 "대원칸타빌(102동)"처럼 동 번호를 포함할 수 있으므로 화면과 API에는 묶음 이름을 쓴다. 묶음 규칙은 `ComplexNameNormalizer`, 예외는 `complex_group_override`에 있다.
- **표시 원칙:** 거리는 직선거리로, 학교는 "가까운 학교"로 표시한다(배정 학교 아님). 좋다, 나쁘다 같은 평가 문구를 쓰지 않는다.
- **테스트:** DB가 필요한 테스트는 `@IntegrationTest`를 붙인다. 테스트는 실제 외부 API를 부르지 않는다.

## 진행 상황 (2026-11-30)

- 끝남: 요구사항, API 조사, 화면 설계, 시스템 설계, 프로젝트 생성, 실거래 수집 배치, 단지 검색 API, 검색 화면, 단지 묶음, 리포트(단지 정보, 실거래와 차트, 학교, 교통), 단지 좌표 갱신, 학교와 역 파일 적재, 버스정류장 수집, 지도 화면, 공유 버튼, 지도를 늘 띄우는 화면 구성(결정 008: PC는 왼쪽 패널 + 오른쪽 지도, 휴대폰은 지도 + 아래 카드), 서울·경기로 넓히기 위한 코드(결정 009: 대표 건물 미리 계산, 지도 범위 조회와 숫자 묶기, 시군구 코드 목록, 서울 버스정류장 파일 적재), 인천을 더해 수도권 전체로 넓히는 코드와 지원 지역 안내 API(결정 010)
- 2026-11-28 실제 데이터로 전체 확인: 학교 12,004곳, 역 1,099줄, 좌표 221곳, 버스정류장 432곳을 개발 DB에 넣었고, 카카오맵 표시와 좌표 정확도(장소 검색과 중앙값 116m)를 확인했다. 버스정류장 이름 인코딩 버그와 면적 탭 때문에 페이지가 가로로 넓어지는 버그를 고쳤다
- 실거래: 군포시(41410) 2023-12 ~ 2026-11, 10,305건을 개발 DB에 수집했다. 실거래 단지 221곳이 묶음 185곳이다
- 완성 기준: 1단계(군포시) 7개 모두 확인(2026-11-29). 표본 10곳 실거래 772건 중 771건이 국토교통부 공개시스템과 일치했다
- 수도권 수집 전(2026-11-30): 실거래 API가 2026-11-28에 HTTP_ERROR로 멈춰 시군구 코드 검증과 3년치 수집을 못 했다. 수집 대상(`dongne.ingest.trade.region-codes`)은 아직 군포시뿐이다. 서울, 경기, 인천 코드를 실거래 API로 검증한 뒤 넣고, 3년치 수집 → 좌표 갱신 → 버스(경기·인천은 TAGO, 서울은 `--dongne.load.seoul-bus-stop-file`) 순서로 채운다. 인천은 2026-07-01 개편으로 생긴 제물포구·영종구·서해구·검단구의 새 코드를 찾아 `RegionNames`에 더하고, TAGO 도시 목록에 인천이 있는지도 확인한다(결정 010). 화면의 지원 지역 안내는 `GET /api/coverage`가 수집 기록으로 정하므로 따로 고치지 않는다
- 서울 버스정류장(2026-11-29): 서울시 파일(2026-11-02 기준, XLSX를 CSV로 바꿈) 11,215곳을 넣었다. 한강선착장 8곳은 뺐다. 기준일은 `--dongne.load.seoul-bus-stop-base-date=2026-11-02`로 준다
- 처음 실행: 학교 `--dongne.load.school-file=CSV 경로`, 역 `--dongne.load.station-file=CSV 경로`(XLSX를 엑셀에서 CSV로 저장), 좌표 `--dongne.ingest.location.refresh-on-startup=true`, 버스 `--dongne.ingest.bus-stop.ingest-on-startup=true`로 한 번 실행해 채운다. 버스는 좌표가 있어야 한다
- 테스트: GitHub Actions(`.github/workflows/ci.yml`)가 푸시마다 백엔드와 프론트엔드 테스트를 돌린다
- 키: 카카오맵 JavaScript 키(`VITE_KAKAO_JS_KEY`)도 맨 위 `.env`에 둔다(`vite.config.ts`의 `envDir: '..'`). 카카오 앱의 JavaScript SDK 도메인에 `http://localhost:5173`을 등록했다
- 지역 이름은 `RegionNames`에 서울 25개 구, 경기 31개 시군, 인천 10개 군·구(개편 전 코드)가 있다
- 단지 정보(K-apt, 결정 011, 2026-12-02): 매일 6시 배치가 30일 지난 단지만 최대 3,000곳 받고 실거래 단지를 주소로 다시 연결한다. 처음은 `--dongne.ingest.kapt.ingest-on-startup=true`. 군포시 98곳 중 87곳을 받았고(11곳은 API HTTP_ERROR로 다음 실행), 묶음 185곳 중 75곳에 정보가 붙었다
- 다음 기능(2026-12-02 사용자 결정, 추천순): ① K-apt 단지 정보(끝남) ② 주변 생활시설(병원, 약국, 편의점, 공원) 파일 적재 ③ 전세 실거래와 전세가 비율 ④ 공동주택 공시가격 ⑤ 도보 등시선(pgRouting). 옛 항공사진은 이용 조건 확인 전까지 보류. 신호등이나 점수 같은 평가 표시는 하지 않는다
- 확인할 것: 카카오 좌표 장기 저장 조건(결정 003). 모든 값이 같은 거래는 공식 자료에도 따로 나오므로 그대로 둔다(2026-11-29 확인)
