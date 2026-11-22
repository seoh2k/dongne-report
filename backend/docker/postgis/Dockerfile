# 공식 postgis/postgis 이미지는 Apple Silicon(arm64)용이 없어서,
# 공식 postgres 이미지에 PostgreSQL 공식 저장소의 PostGIS 패키지를 설치해 쓴다.
FROM postgres:17

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
       postgresql-17-postgis-3 \
       postgresql-17-postgis-3-scripts \
    && rm -rf /var/lib/apt/lists/*
