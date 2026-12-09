#!/usr/bin/env bash
set -euo pipefail

script="$(cd "$(dirname "$0")/.." && pwd)/deploy-backend.sh"
image="ghcr.io/kakao-theme-maker/backend:sha-0123456789abcdef0123456789abcdef01234567"
export DEPLOY_TEST_DIR
DEPLOY_TEST_DIR=$(mktemp -d)
trap 'rm -rf -- "$DEPLOY_TEST_DIR"' EXIT
mkdir -p "$DEPLOY_TEST_DIR/BOOT-INF/classes/db/migration"
touch "$DEPLOY_TEST_DIR/BOOT-INF/classes/db/migration/"{V1__test,V2__update}.sql

# Docker만 대체하고 실제 배포 스크립트와 Flyway 결과 검증을 거친다.
cat > "$DEPLOY_TEST_DIR/docker" <<'DOCKER'
#!/usr/bin/env bash
set -euo pipefail
case " $* " in
  ' run '*)
    (cd "$DEPLOY_TEST_DIR" && zip -qr - BOOT-INF) ;;
  *' config '*)
    echo '{"services":{"backend":{"environment":{"SPRING_PROFILES_ACTIVE":"dev"}},"flyway":{"environment":{"FLYWAY_USER":"flyway"}}}}' ;;
  *' info '*)
    printf '{"migrations":[{"version":"1","type":"SQL","state":"Success"},{"version":"2","type":"SQL","state":"%s"}]}\n' "$V2_STATE" ;;
  *' validate '*) ;;
  *' up '*)
    [[ " $* " == *' backend '* ]]
    touch "$DEPLOY_TEST_DIR/backend-started" ;;
  *) exit 1 ;;
esac
DOCKER
chmod +x "$DEPLOY_TEST_DIR/docker"
export PATH="$DEPLOY_TEST_DIR:$PATH"

# 모든 마이그레이션이 적용되면 백엔드를 기동한다.
V2_STATE=Success bash "$script" "$image" dev
[[ -f "$DEPLOY_TEST_DIR/backend-started" ]]
rm "$DEPLOY_TEST_DIR/backend-started"

# 릴리스의 V2가 아직 적용되지 않았으면 백엔드를 기동하기 전에 중단한다.
if V2_STATE=Pending bash "$script" "$image" dev > "$DEPLOY_TEST_DIR/result" 2>&1; then
  echo "V2가 미적용 상태인데 배포에 성공했습니다." >&2
  exit 1
fi
grep -Fq '2 Pending' "$DEPLOY_TEST_DIR/result"
[[ ! -e "$DEPLOY_TEST_DIR/backend-started" ]]
