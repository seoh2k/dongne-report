# 동네 리포트

아파트를 검색하면 실거래가, 가까운 학교, 교통 정보를 한 장으로 정리해 주는 서비스입니다.

> 현재 상태: 개발 시작. 프로젝트 기본 구조만 있고 기능은 아직 없습니다.

## 기술 구성

- 프론트엔드: React 19, TypeScript, Vite, 카카오맵
- 백엔드: Spring Boot 4.2, Java 17, Gradle
- DB: PostgreSQL 17, PostGIS 3.7 (Docker, Apple Silicon에서도 돌도록 공식 postgres 이미지에 PostGIS를 설치해 빌드)

## 실행 방법

필요한 도구: Java 17, Node.js, Docker

```bash
# 백엔드: Docker로 DB를 자동으로 띄우고 8080 포트에서 실행
cd backend
./gradlew bootRun
```

```bash
# 백엔드 테스트: 개발 DB와 분리된 임시 DB를 Testcontainers로 띄워서 실행
cd backend
./gradlew test
```

```bash
# 프론트엔드: 5173 포트에서 실행, /api 요청은 백엔드로 전달
cd frontend
npm install
npm run dev
```

```bash
# 프론트엔드 테스트
cd frontend
npm test
```

API 키는 저장소 맨 위 폴더의 `.env`에 둡니다. 이 파일은 Git에 올리지 않습니다.

## 실거래 수집

백엔드가 실행 중이면 매일 새벽 4시에 최근 3개월 실거래를 다시 받습니다. 처음 한 번은 3년치를 받아야 합니다.

```bash
# 3년치 수집: 시작할 때 한 번 받고, 이후에는 평소처럼 실행된다
cd backend
./gradlew bootRun --args='--dongne.ingest.trade.backfill-on-startup=true'
```

수집 결과는 DB의 `ingest_run` 테이블에 지역과 거래월별로 남습니다.

## 설계 문서

| 순서 | 문서 | 내용 |
|---|---|---|
| 1 | [요구사항](docs/01-requirements.md) | 주 사용자, 첫 버전 범위 |
| 2 | [API 조사 노트](docs/02-api-research.md) | 외부 데이터의 제공 범위와 이용 조건 |
| 3 | [화면 설계](docs/03-screens.md) | 화면 흐름, 와이어프레임, 화면 상태 |
| 4 | [시스템 설계](docs/04-system-design.md) | 구성도, 수집 배치, ERD, API 명세 |
| - | [설계 결정 기록](docs/decisions/README.md) | 무엇을 왜 그렇게 결정했는지 |

## 데이터 원칙

- 누구나 이용할 수 있는 공개 데이터만 사용합니다.
- 업무에서 만든 코드와 내부 자료는 사용하지 않습니다.
- API 키는 저장소에 올리지 않습니다.
