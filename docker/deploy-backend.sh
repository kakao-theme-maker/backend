#!/usr/bin/env bash
set -euo pipefail

# CI가 넘긴 커밋 SHA 태그와 배포 환경(dev/prod)만 허용한다.
if [[ $# != 2 || ! $1 =~ ^ghcr\.io/kakao-theme-maker/backend:sha-[0-9a-f]{40}$ || ! $2 =~ ^(dev|prod)$ ]]; then
  echo "Usage: $0 ghcr.io/kakao-theme-maker/backend:sha-<40-char-commit-sha> <dev|prod>" >&2
  exit 2
fi
cd -- "$(dirname -- "$0")"
export BACKEND_IMAGE="$1"
profile="$2"

compose() { docker compose --env-file backend.env -f docker-compose.deploy.yml "$@"; }

# 서버 비밀번호가 포함된 Compose 설정은 출력하지 않고 프로필과 DB 계정만 확인한다.
compose config --format json backend flyway | jq -e --arg profile "$profile" '
  if .services.backend.environment.SPRING_PROFILES_ACTIVE != $profile then error("Spring profile mismatch")
  elif (.services.flyway.environment.FLYWAY_USER | ascii_downcase) == "root" then error("Flyway preflight requires a non-root account")
  else true end' >/dev/null

work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
# 배포 이미지를 받고, 앱 대신 /bin/cat을 실행해 JAR만 꺼낸다.
docker run --rm --pull=always --platform linux/arm64 \
  --entrypoint /bin/cat "$BACKEND_IMAGE" /app/app.jar > "$work/app.jar"
unzip -q "$work/app.jar" 'BOOT-INF/classes/db/migration/*' -d "$work"
# Compose가 이 디렉터리를 /flyway/sql에 마운트하므로 Flyway 컨테이너에 읽기 권한을 준다.
export RELEASE_SQL_DIR="$work/BOOT-INF/classes/db/migration"
chmod -R a+rX "$RELEASE_SQL_DIR"

# LIMIT 0으로 데이터를 읽어 오지 않고 두 테이블의 존재와 조회 권한을 확인한다.
flyway() {
  compose run --rm -T flyway \
    '-initSql=SELECT 1 FROM flyway_schema_history, design_board LIMIT 0' "$@"
}

# SQL은 배포 전에 DB에 적용해야 한다. 적용 대기 중인 SQL(Pending)이 있으면 백엔드 교체 전에 멈춘다.
# 기존 DB를 Flyway에 등록하면서 V1을 수동 베이스라인으로 지정한 경우도 허용한다.
flyway -outputType=json info | jq -er '
  if (any(.migrations[]; .version == "1" and .type == "SQL" and (.state == "Success" or .state == "Ignored (Baseline)")) | not)
    then error("Missing applied or manually baselined V1 in this release")
  else
    [.migrations[] | select((
      (.type == "SQL" and .state == "Success") or
      (.version == "1" and ((.type == "BASELINE" and .state == "Baseline") or (.type == "SQL" and .state == "Ignored (Baseline)")))
    ) | not) | "\(.version) \(.state)"] |
    if length == 0 then "Database is up to date with this release"
    else error("Unexpected migration state: " + join(", ")) end
  end'
# 이미 적용한 SQL의 내용이 달라졌는지 DB 이력의 체크섬과 JAR 속 파일을 대조한다.
flyway validate
# SQL 검증에 사용한 로컬 이미지로 기동하도록 같은 태그를 다시 받지 않는다.
compose up -d --pull never backend
