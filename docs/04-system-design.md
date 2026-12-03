# 시스템 설계

- 상태: 확정 (2026-11-22)
- 확정 사항은 맨 아래 "결정 사항"에 정리했다.

## 1. 구성도

```mermaid
flowchart LR
    user[사용자 브라우저]
    subgraph front[프론트엔드]
        spa[React + TypeScript]
    end
    subgraph back[백엔드: Spring Boot]
        api[조회 API]
        batch[수집 배치]
        ports[외부 연동 인터페이스]
    end
    db[(PostgreSQL + PostGIS)]
    subgraph ext[외부 자료]
        trade[실거래가 API]
        kapt[단지 목록과 기본 정보 API]
        kakao[카카오 주소 변환 API]
        tago[TAGO 버스정류소 API]
        files[학교, 지하철역 파일]
    end

    user --> spa
    spa -->|REST JSON| api
    api --> db
    batch --> ports
    ports --> trade
    ports --> kapt
    ports --> kakao
    ports --> tago
    files -->|적재 명령| batch
    batch --> db
```

- **조회와 수집을 나눈다:** 외부 데이터는 배치가 정해진 시간에 미리 받아 우리 DB에 저장한다. 사용자가 리포트를 열면 백엔드는 외부 API를 부르지 않고 DB에 저장된 데이터만 읽어 응답한다. 외부 API가 느리거나 오류를 내도 마지막으로 저장된 데이터로 리포트를 보여줄 수 있다. 대신 데이터는 실시간이 아니라 마지막 수집 시점 기준이므로, 화면에 자료 기준일을 함께 보여준다.
- **외부 연동은 인터페이스 뒤에 둔다:** 결정 003에 따라 좌표 변환처럼 바뀔 수 있는 제공처는 인터페이스로 감싼다.
- **저장소 하나에 두 프로젝트:** `frontend/`와 `backend/` 폴더로 나눈다. 혼자 개발하므로 버전과 문서를 한곳에서 관리하는 편이 쉽다.

### 백엔드 패키지

| 패키지 | 역할 |
|---|---|
| `complex` | 단지 검색과 기본 정보, 단지 목록 연결 |
| `trade` | 실거래 저장, 면적 탭, 가격 범위 |
| `facility` | 학교, 지하철역, 버스정류장, 생활시설과 거리 계산 |
| `ingest` | 수집 배치와 실행 기록 |
| `coverage` | 지원 지역 안내(결정 010) |
| `external` | 외부 API 클라이언트와 응답 검증 |
| `common` | 오류 응답 형식, 공통 설정 |

## 2. 수집 배치

| 작업 | 주기 | 내용 |
|---|---|---|
| 실거래 수집 | 매일 | 최근 3개월을 다시 받아 새 거래를 추가하고 해제 여부를 갱신한다. 처음에는 3년치를 한 번에 받는다 |
| 단지 정보(K-apt) 수집과 연결 | 매일(6시) | 수집 지역의 단지 목록을 받고, 정보를 받은 지 30일이 지난 단지만 오래된 순으로 최대 3,000곳의 기본·상세 정보를 받는다(단지 기준 월 1회). 끝나면 모든 실거래 단지를 법정동·지번 또는 도로명 주소로 다시 연결한다(결정 011). 처음에는 `dongne.ingest.kapt.ingest-on-startup=true`로 한 번 받는다 |
| 좌표 갱신 | 매일(4시 30분) | 좌표가 없거나 만료된 건물만 변환한다. 만료 기간은 30일이다. 도로명 먼저, 못 찾으면 지번(결정 006). 처음에는 `dongne.ingest.location.refresh-on-startup=true`로 한 번 채운다 |
| 버스정류장 수집 | 매월 2일 5시 | 단지 묶음 대표 좌표마다 반경 500m 정류장을 받아 넣거나 고친다. 60일 넘게 다시 보이지 않은 정류장은 조회에서 뺀다(결정 007). 처음에는 `dongne.ingest.bus-stop.ingest-on-startup=true`로 한 번 받는다 |
| 학교, 지하철역 적재 | 파일 갱신 시 | 내려받은 파일을 명령으로 적재한다. 역은 XLSX를 엑셀에서 CSV로 저장해 `--dongne.load.station-file=파일 경로`로 넣는다(결정 007). 학교는 `--dongne.load.school-file=파일 경로`로 실행하면 표 전체를 그 파일로 바꾼다. 운영 중인 초, 중, 고만 넣고 분교도 넣는다 |
| 생활시설 적재 | 파일 갱신 시(상가 분기, 공원 연간) | 상가(상권)정보 시도별 CSV를 `--dongne.load.store-files=서울,경기,인천 파일`로, 도시공원 CSV를 `--dongne.load.park-file=파일 경로`로 주면 출처마다 표를 그 파일로 바꾼다. 상가는 수백 MB라 한 줄씩 읽고 병·의원, 약국, 편의점만 남긴다(결정 012) |

- **최근 3개월을 다시 받는 이유:** 거래 신고는 계약 후 30일까지 들어오고, 해제 정보는 나중에 붙는다.
- **같은 작업을 다시 실행해도 결과가 같아야 한다:** 실거래 자료에는 거래 고유번호가 없다. 여러 항목을 묶은 키로 중복을 막는다(ERD의 `apt_trade` 참고).
- **응답을 검증한다:** HTTP 200이어도 본문의 결과 코드와 형식을 확인한다. 실패하면 재시도하고 실행 기록에 남긴다.

## 3. ERD

```mermaid
erDiagram
    complex_group ||--|{ complex : groups
    complex ||--o{ apt_trade : has
    complex ||--o| complex_location : has
    complex }o--o| kapt_complex : "linked to"

    complex {
        bigint id PK
        varchar apt_seq UK "실거래 단지 식별값"
        varchar name
        varchar sgg_code "시군구 코드"
        varchar umd_name "법정동"
        varchar jibun
        varchar road_address
        int build_year
        varchar kapt_code FK "연결된 경우만"
        varchar link_status "LINKED, AMBIGUOUS, NONE"
        bigint group_id FK "보여주는 단지 묶음"
        timestamp updated_at
    }
    complex_group {
        bigint id PK
        char sgg_code
        varchar umd_name
        varchar group_key "묶는 기준"
        varchar name "동 번호를 뺀 표시 이름"
    }
    complex_group_override {
        varchar apt_seq PK
        varchar group_key
        varchar name
        varchar reason
    }
    complex_location {
        bigint complex_id PK
        geography location "Point, 4326"
        varchar source "KAKAO"
        varchar address_used
        timestamp geocoded_at
        timestamp expires_at
    }
    kapt_complex {
        varchar kapt_code PK
        varchar name
        char sgg_code
        char bjd_code
        varchar umd_name "연결용"
        varchar jibun "연결용"
        varchar road_address "연결용, 시도와 시군구 제외"
        int household_count
        int building_count
        int top_floor
        date approval_date
        varchar heating
        varchar hall_type
        int parking_ground
        int parking_underground
        timestamp info_fetched_at
    }
    apt_trade {
        bigint id PK
        bigint complex_id FK
        date deal_date
        int amount_manwon "만 원"
        numeric exclusive_area
        int area_group "소수점 버림"
        int floor
        varchar apt_dong "중복 판별용, 화면 미노출"
        boolean cancelled
        varchar natural_key UK
        timestamp updated_at
    }
    school {
        varchar school_id PK
        varchar name
        varchar level "ELEMENTARY, MIDDLE, HIGH"
        boolean branch "분교 여부"
        varchar road_address
        geography location
        date base_date
        timestamp loaded_at
    }
    station {
        bigint id PK
        varchar station_code "역번호, 비어 있을 수 있음"
        varchar name "역 이름, 노선마다 한 줄"
        varchar line_name
        geography location
        date base_date
        timestamp loaded_at
    }
    bus_stop {
        varchar node_id PK
        varchar name
        int city_code
        geography location
        timestamp fetched_at "마지막으로 응답에 나온 시각"
    }
    amenity {
        bigint id PK
        varchar source "STORE, PARK"
        varchar source_id "상가업소번호 또는 공원 관리번호"
        varchar kind "CLINIC, PHARMACY, CONVENIENCE, PARK"
        varchar detail "업종 코드 또는 공원구분"
        varchar name
        geography location
        numeric area_m2 "공원만"
        date base_date
        timestamp loaded_at
    }
    ingest_run {
        bigint id PK
        varchar job_name
        varchar target "예: 41410-202609"
        varchar status
        int row_count
        text error_message
        timestamp started_at
        timestamp finished_at
    }
```

- **`complex`가 기준이다:** 결정 002에 따라 실거래 단지를 기준으로 삼고, `kapt_complex`는 연결된 경우에만 붙는다.
- **사용자에게는 `complex_group`을 보여준다:** 결정 004에 따라 동별로 나뉜 실거래 단지를 하나로 묶는다. 검색과 리포트, 리포트 주소의 id는 묶음 기준이다. 규칙이 틀리는 단지는 `complex_group_override`로 직접 지정한다.
- **좌표를 별도 테이블로 둔다:** 결정 003의 갱신형 캐시라서 제공처, 변환 시각, 만료 시각을 함께 관리한다.
- **학교, 역, 정류장, 생활시설은 단지와 관계를 저장하지 않는다:** 거리는 PostGIS로 조회할 때 계산한다. 공간 인덱스(GiST)를 `location`에 건다.
- **`apt_trade.natural_key`:** 단지, 계약일, 금액, 전용면적, 층, 동을 이어 만든다. 같은 날 같은 조건의 거래가 다른 동에서 있을 수 있어 동을 넣는다. 동은 화면과 API 응답에 내보내지 않는다. 같은 달 응답 안에서 모든 값이 같은 거래가 여러 건이면 `#1`, `#2`처럼 순번을 붙인다. 같은 달을 다시 받아도 같은 순번이 나와 중복 저장되지 않는다.
- **금액은 정수(만 원)로 저장한다:** 실수형으로 저장하면 계산 오차가 생길 수 있다. 화면 표시는 프론트엔드에서 한다.

## 4. API 명세

공통 규칙:
- 주소는 `/api`로 시작하고 JSON을 주고받는다.
- 거리는 미터 단위 정수로 보내고, "약 300m" 같은 표시는 프론트엔드에서 만든다.
- 오류는 [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) 형식으로 보낸다.

리포트 항목별로 API를 나눈다. 완성 기준 4번처럼 한 항목이 실패해도 다른 항목은 보여주기 위해서다.

### 단지 검색

`GET /api/complexes?query=래미안&limit=10`

```json
[
  {
    "id": 12,
    "name": "래미안하이어스",
    "regionName": "군포시",
    "dongName": "산본동",
    "roadAddress": "금산로 91",
    "buildYear": 2010
  }
]
```

| 항목 | 규칙 |
|---|---|
| 검색 대상 | 단지명, 동 이름, 도로명 주소 |
| 맞추는 방식 | 포함 검색. 영문 대소문자를 구분하지 않는다 |
| 띄어쓰기 | 검색어와 대상 모두 공백을 지우고 비교한다 |
| 특수 문자 | `%`와 `_`는 글자 그대로 찾는다 |
| 정렬 | 일치 정도순: 단지명이 검색어와 같음 → 검색어로 시작 → 포함 → 동 이름이나 도로명만 맞음. 같은 단계 안은 가나다순(2026-12-03 변경) |
| 개수 | 기본 10개. 20보다 크면 20개로 줄이고, 1보다 작으면 400 오류 |
| 짧은 검색어 | 공백을 뺀 검색어가 2자 미만이면 400 오류, "두 글자 이상 입력해 주세요" |

- `roadAddress`는 도로명으로 검색했을 때 왜 그 단지가 나왔는지 보여주려고 넣었다.
- `regionName`은 같은 이름의 동이나 단지를 구별하려고 넣은 짧은 시군구 이름이다("송파구", "수원시"). 경기 일반구는 시까지만 쓴다(결정 009). 모르는 지역이면 `null`이다.
- `id`는 단지 묶음(`complex_group`)의 id다. 묶음에 건물이 여러 곳이면 이름은 동 번호를 뺀 이름이고, `roadAddress`와 `buildYear`는 거래가 가장 많은 건물의 값이다. 도로명 검색은 묶음에 속한 모든 건물의 도로명으로 찾는다.

### 지도 범위의 단지

`GET /api/complexes/locations?swLat=37.30&swLng=126.88&neLat=37.40&neLng=127.00`

```json
{
  "complexes": [ { "id": 14, "name": "래미안하이어스", "lat": 37.3693, "lng": 126.9369 } ],
  "clusters": [ { "count": 128, "lat": 37.35, "lng": 126.95 } ]
}
```

- 지도에 보이는 범위(남서쪽, 북동쪽 꼭짓점)의 단지 묶음을 돌려준다(결정 008, 009). `id`는 단지 묶음의 id다.
- 범위 안 단지가 300곳 이하면 `complexes`에 하나씩 담는다. 넘으면 범위를 가로 8칸 격자로 나눠 같은 칸의 단지를 `clusters`의 숫자 하나로 묶고, 한 칸에 하나뿐이면 `complexes`에 담는다.
- 좌표는 묶음의 대표 건물 좌표다(결정 006). 대표 건물의 좌표가 없는 묶음은 뺀다.
- 범위 값이 없거나, 남서쪽이 북동쪽보다 크거나, 위도·경도 폭이 8도를 넘으면 400 오류다.

### 단지 기본 정보

`GET /api/complexes/{id}`

```json
{
  "id": 12,
  "name": "래미안하이어스",
  "roadAddress": "경기도 군포시 금산로 91",
  "buildYear": 2010,
  "info": {
    "householdCount": 1827,
    "buildingCount": 21,
    "topFloor": 25,
    "approvalDate": "1994-07-07",
    "heating": "지역난방",
    "hallType": "복도식",
    "parkingCount": 915,
    "baseDate": "2026-12-02"
  },
  "location": { "lat": 37.3693, "lng": 126.9369 }
}
```

- `info`는 공동주택관리정보시스템(K-apt) 단지 정보다. 묶음에서 연결된 건물들이 모두 같은 K-apt 단지일 때만 있고, 아니면 `null`이다(결정 011). 안의 값도 없으면 각각 `null`이다. `parkingCount`는 지상과 지하의 합, `baseDate`는 정보를 받은 날이다.
- 좌표가 없으면 `location`은 `null`이다. 좌표는 묶음에서 거래가 가장 많은 건물의 것이다(결정 006).
- `roadAddress`는 묶음에서 거래가 가장 많은 건물의 도로명에 시도와 시군구를 붙인 값이다. 도로명이 없으면 법정동과 지번으로 쓴다.
- 없는 단지면 404 오류, "단지를 찾을 수 없어요."

### 실거래

`GET /api/complexes/{id}/trades?areaGroup=84`

```json
{
  "period": { "from": "2023-11-01", "to": "2026-10-31" },
  "areaGroups": [
    { "areaGroup": 84, "count": 41 },
    { "areaGroup": 59, "count": 17 }
  ],
  "selectedAreaGroup": 84,
  "priceRange": { "minManwon": 92000, "maxManwon": 111000 },
  "trades": [
    { "dealDate": "2026-09-29", "amountManwon": 111000, "exclusiveArea": 84.97, "floor": 20 }
  ],
  "baseDate": "2026-10-31"
}
```

- `areaGroup`을 빼면 거래가 가장 많은 면적을 고른다.
- 해제된 거래는 모두 뺀다.
- 차트와 목록이 같은 `trades`를 쓴다. 3년치라 단지 한 곳의 한 면적이면 양이 많지 않을 것으로 본다. "거래 더 보기"는 서버에서 나누지 않고 화면에서 펼친다.
- 기간은 마지막으로 수집한 달을 기준으로 정하고, `baseDate`는 `period.to`와 같다(결정 005).
- 면적 탭은 거래 수가 많은 순서이고, 같으면 작은 면적이 앞이다. 거래는 최근 계약일부터다.
- 기간 안에 거래가 없는 면적을 고르면 `trades`는 빈 배열, `priceRange`는 `null`이다.
- 한 번도 수집하지 않은 지역이면 `period`와 `baseDate`가 `null`이다.
- `areaGroup`이 1 ~ 999가 아니면 400 오류, 없는 단지면 404 오류.

### 가까운 학교

`GET /api/complexes/{id}/schools`

```json
{
  "located": true,
  "elementary": [ { "name": "○○초등학교", "distanceM": 312, "lat": 37.37, "lng": 126.93 } ],
  "middle": [],
  "high": [],
  "baseDate": "2026-03-20"
}
```

- 학교급별로 2km 안에서 가까운 순서로 두 곳까지 보낸다. 거리는 단지 대표 좌표(결정 006)에서 잰 직선거리를 반올림한 미터다.
- 단지 좌표가 아직 없으면 `located`가 `false`이고 목록은 모두 빈 배열이다.
- `baseDate`는 학교 파일의 데이터기준일자다. 학교 파일을 아직 적재하지 않았으면 `null`이다.
- 없는 단지면 404 오류.

### 교통

`GET /api/complexes/{id}/transit`

```json
{
  "located": true,
  "stations": [
    { "name": "산본역", "lines": ["4호선"], "distanceM": 704, "lat": 37.358, "lng": 126.933 },
    { "name": "금정역", "lines": ["1호선", "4호선"], "distanceM": 1833, "lat": 37.372, "lng": 126.943 }
  ],
  "bus": {
    "countWithin500m": 22,
    "nearestDistanceM": 88,
    "stops": [ { "name": "산본래미안아파트", "distanceM": 88, "lat": 37.3687, "lng": 126.9368 } ]
  },
  "stationBaseDate": "2024-12-31",
  "busBaseDate": "2026-11-02"
}
```

- 역은 2km 안에서 가까운 두 곳까지다. 같은 역의 여러 노선은 한 곳으로 묶어 `lines`에 담는다(결정 007).
- 버스는 반경 500m 안이고 최근 60일 안에 받은 정류장만 센다. `stops`는 그 정류장 전체를 가까운 순서로 담는다.
- 단지 좌표가 아직 없으면 `located`가 `false`이고 목록은 비어 있다.
- `stationBaseDate`는 역 파일의 데이터기준일자, `busBaseDate`는 정류장을 마지막으로 받은 날이다. 자료를 아직 넣지 않았으면 `null`이다.
- 지도 화면은 이 응답과 학교 응답을 다시 써서 표시한다. 지도 전용 API는 만들지 않는다.

### 생활시설

`GET /api/complexes/{id}/amenities`

```json
{
  "located": true,
  "clinic": {
    "countWithin500m": 30,
    "nearest": { "name": "○○의원", "detail": null, "areaM2": null, "distanceM": 45, "lat": 37.49, "lng": 127.06 },
    "specialties": [
      { "key": "INTERNAL_PEDIATRIC", "count": 4 },
      { "key": "ENT", "count": 1 },
      { "key": "DENTAL", "count": 10 }
    ]
  },
  "pharmacy": { "countWithin500m": 9, "nearest": { "...": "..." }, "specialties": [] },
  "convenience": { "countWithin500m": 19, "nearest": { "...": "..." }, "specialties": [] },
  "park": {
    "countWithin500m": 2,
    "nearest": { "name": "대치제2지구소공원", "detail": "소공원", "areaM2": 595.5, "distanceM": 277, "lat": 37.5, "lng": 127.06 },
    "specialties": []
  },
  "storeBaseDate": "2026-09-30",
  "parkBaseDate": "2026-11-29"
}
```

- 개수는 단지 대표 좌표에서 500m 안, `nearest`는 1km 안에서 가장 가까운 곳이고 없으면 `null`이다(결정 012).
- `specialties`는 병·의원만 채운다. 내과·소아과는 상가정보에서 한 분류다. 0곳인 과도 내보낸다.
- `detail`과 `areaM2`는 공원만 채운다. 상가의 업종 코드는 내보내지 않는다.
- 단지 좌표가 없으면 `located`가 `false`이고 모든 개수가 0이다. 자료를 아직 넣지 않았으면 그 기준일이 `null`이다.

### 지원 지역

`GET /api/coverage`

```json
{ "label": "군포시", "regions": ["경기도 군포시"] }
```

- 수집 대상 시군구 중 실거래 수집에 한 번이라도 성공한 곳이다(결정 010).
- `label`은 화면 안내용 짧은 이름이다. 시도를 모두 모았으면 "서울", 일부면 "군포시", 서울·경기·인천을 모두 모았으면 "수도권"이다. 이름이 넷 이상이면 "군포시, 의왕시, 안양시 외 2곳"처럼 줄인다. 수집한 곳이 없으면 `null`이다.

### 자료 기준일

별도 API를 두지 않고, 항목마다 응답에 기준일을 함께 보낸다. 항목별로 실패할 수 있게 API를 나눈 것과 같은 이유다.

| 항목 | 필드 |
|---|---|
| 실거래 | `baseDate` (결정 005) |
| 학교 | `baseDate` |
| 교통 | `stationBaseDate`, `busBaseDate` |
| 단지 정보 | `info.baseDate` |
| 생활시설 | `storeBaseDate`, `parkBaseDate` |

처음 설계한 `GET /api/sources`는 만들지 않았다.

### 오류 응답 예시

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "단지를 찾을 수 없어요."
}
```

## 5. 결정 사항

| 항목 | 결정 | 이유 | 감수할 점 |
|---|---|---|---|
| 지도 라이브러리 | 카카오맵 JavaScript SDK | 익숙한 한글 지도이고, 좌표 변환과 같은 카카오 앱을 쓴다 | 카카오 약관에 더 묶인다. JavaScript 키와 사이트 도메인 등록이 필요하고, 무료 쿼터를 좌표 변환과 나눠 쓸 수 있다 |
| 카카오맵 키 | 맨 위 `.env`의 `VITE_KAKAO_JS_KEY`를 빌드할 때 넣는다 | 다른 키와 같은 곳에 두고 가장 단순하다. 이 키는 브라우저에 드러나는 키라 등록한 도메인에서만 동작한다 | 키를 바꾸면 다시 빌드해야 한다. 프론트엔드는 `VITE_`로 시작하는 값만 읽으므로 다른 비밀 값은 화면 코드에 들어가지 않는다 |
| 차트 | 라이브러리 없이 SVG로 직접 그린다 | 점 하나씩 그리는 산점도 하나뿐이라 라이브러리가 필요 없고, 번들이 가볍다 | 축 눈금, 툴팁, 접근성을 직접 만든다. 차트 종류가 늘면 라이브러리를 다시 검토한다 |
| 역 파일 형식 | XLSX를 엑셀에서 CSV로 저장해 적재 | 학교와 같은 CSV 읽기를 쓰고 라이브러리를 늘리지 않는다(결정 007) | 파일이 갱신될 때마다 사람이 변환한다 |
| 학교 파일 적재 방법 | 서버 시작 옵션으로 파일 경로를 주면 적재 | 실거래 3년치 수집과 같은 방식이고, 관리용 API와 인증을 만들 필요가 없다 | 적재하려면 서버를 다시 시작해야 한다. 파일 내용 전체로 표를 바꾸므로 전국 파일을 써야 한다 |
| 배치 도구 | `@Scheduled` | 작업이 몇 개뿐이고 단순하다 | 재시작과 실행 기록을 직접 만든다(`ingest_run`). 작업이 복잡해지면 Spring Batch로 옮긴다 |
| 거리 계산 시점 | 조회할 때 PostGIS로 계산 | 군포시 규모에서는 충분하고, 데이터가 바뀌어도 다시 계산할 필요가 없다 | 수도권으로 넓히고 느려지면 미리 계산하는 방식을 다시 검토한다 |
| 리포트 주소의 단지 ID | 우리 DB의 숫자 ID | 짧고 외부 자료의 형식을 드러내지 않는다 | DB를 새로 만들면 ID가 바뀌어 공유 링크가 깨질 수 있다. 운영 DB는 지우고 다시 만들지 않는다 |
