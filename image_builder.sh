# Dockerfile은 미리 만든 JAR를 복사하므로 항상 새로 빌드한다.
./gradlew bootJar || exit 1

docker buildx build \
  --platform linux/amd64,linux/arm64 \
  -t louie8821/kakao-theme-maker:v1-test \
  --push \
  .