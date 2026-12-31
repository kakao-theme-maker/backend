# Komentum Backend

카카오톡 테마 제작, 커스터마이징, 공유, 커뮤니티 기능을 제공하는 Spring Boot 백엔드입니다. 사용자는 테마와 디자인 컴포넌트를 만들고, 게시판에 공유하며, 좋아요/북마크/댓글/카테고리로 콘텐츠를 관리할 수 있습니다.

## 목차

- [프로젝트 개요](#프로젝트-개요)
- [주요 기능](#주요-기능)
- [기술 스택](#기술-스택)
- [아키텍처](#아키텍처)
- [패키지 구조](#패키지-구조)
- [로컬 실행](#로컬-실행)
- [Docker 실행](#docker-실행)
- [테스트](#테스트)
- [API 개요](#api-개요)
- [디자인 에셋 삭제 정책](#디자인-에셋-삭제-정책)
- [운영 및 보안 메모](#운영-및-보안-메모)

## 프로젝트 개요

이 프로젝트는 카카오톡 테마 제작 서비스를 위한 단일 모듈 백엔드 애플리케이션입니다. 테마 편집 데이터, 이미지 리소스, 색상 스타일, 디자인 컴포넌트, 게시판 콘텐츠, 사용자 인증을 하나의 Spring Boot 애플리케이션에서 처리합니다.

서비스의 핵심 목표는 다음과 같습니다.

- 사용자가 직접 만든 테마와 디자인 컴포넌트를 저장하고 재사용할 수 있게 한다.
- Android/iOS 테마 패키징에 필요한 리소스 편집 흐름을 백엔드에서 관리한다.
- 테마 게시판과 디자인 게시판을 통해 사용자 제작물을 공유한다.
- JWT, OAuth2, Redis 기반 인증 구조로 로그인과 토큰 재발급을 처리한다.
- 파일 저장소를 로컬/S3 구현체로 분리해 개발 환경과 배포 환경을 구분한다.

## 주요 기능

| 영역 | 기능                                                      |
| --- |---------------------------------------------------------|
| 사용자/인증 | 로컬 회원가입, 로그인, 로그아웃, 토큰 재발급, Kakao OAuth2 연동, 사용자 프로필 수정 |
| 테마 | 테마 생성, 상세 조회, 수정, 완료 처리, 공개/인기/북마크 테마 조회                |
| 테마 패키징 | Android 테마 리소스 편집, iOS 테마 패키지 생성, 이미지/색상 스타일 반영         |
| 디자인 컴포넌트 | 단일/다중 업로드, 컴포넌트 타입/색상 스타일 매핑, 사용자별 업로드/북마크 조회           |
| 게시판 | 테마 게시글, 디자인 게시글, 대표 이미지 업로드, 목록/상세 조회, 수정, 삭제           |
| 커뮤니티 | 댓글, 댓글 좋아요, 게시글 좋아요, 북마크, 카테고리, 태그                      |
| 카탈로그 | 사용자의 테마와 디자인 컴포넌트를 통합한 커스텀 컴포넌트 조회                      |
| Seed | 개발용 사용자, 게시글, 댓글, 테마, 디자인 컴포넌트 데이터 생성                   |

## 기술 스택

| 분류 | 기술 |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3.4.3, Spring Web, Spring Validation |
| Security | Spring Security, JWT, OAuth2 Client, Kakao OAuth |
| Data | Spring Data JPA, QueryDSL, MySQL, Redis |
| Mapping | MapStruct, Lombok |
| File Storage | Local File Storage, AWS S3, CloudFront |
| API 문서 | springdoc-openapi, Swagger UI |
| Test | JUnit 5, Spring Boot Test, Mockito, H2, Embedded Redis |
| Build/Runtime | Gradle, Docker, Docker Compose |

빌드 산출물은 `kakao-theme-maker.jar` 이름으로 생성됩니다.

## 아키텍처

요청 처리는 다음 계층을 기준으로 분리되어 있습니다.

```text
Client
  -> Controller
  -> Facade / Service
  -> RepositorySupport / Repository
  -> Database

File Upload
  -> FileManager
  -> Local Storage or S3
```

- `Controller`: HTTP 요청, multipart payload, 인증 principal을 받아 유스케이스 계층에 위임합니다.
- `Facade`: 여러 도메인 서비스, 트랜잭션, 파일 업로드/삭제를 조합하는 애플리케이션 유스케이스를 담당합니다.
- `Service`: 엔티티 조회, 검증, 상태 변경, 단일 도메인 규칙을 처리합니다.
- `RepositorySupport`: QueryDSL 기반 목록 조회, projection, 동적 조건, 정렬을 담당합니다.
- `Repository`: Spring Data JPA 기반 CRUD를 담당합니다.
- `FileManager`: 파일 저장소를 추상화하며 로컬 저장소와 S3 저장소 구현을 분리합니다.

## 패키지 구조

```text
src/main/java/com/komentum
|-- auth                # JWT 생성/검증, 토큰 타입
|-- catalog             # 사용자 커스텀 컴포넌트 통합 조회
|-- config              # QueryDSL, Swagger, Web, multipart 설정
|-- designcomponent     # 디자인 컴포넌트, 타입, 색상 스타일, 플랫폼 매핑
|-- global              # 공통 응답, 예외, 보안, 파일 저장소, 유틸, properties
|-- post                # 게시글, 게시판, 댓글, 좋아요, 북마크, 카테고리, 태그
|-- seed                # 개발용 seed 데이터 생성
|-- theme               # 테마 편집, Android/iOS 리소스 처리, 테마 조회/관리
`-- user                # 사용자, 인증, OAuth2/Kakao, Redis 토큰 저장
```

생성 코드는 `src/main/generated`에 위치하며 직접 수정하지 않습니다.

## 로컬 실행

### 요구 사항

- JDK 17
- MySQL 8.x
- Redis 6.x 이상
- Docker. Android 테마 패키징 기능은 Docker CLI와 apktool 관련 이미지를 사용합니다.

### 설정 파일

Gradle 빌드와 실행 과정은 다음 설정 파일을 `src/main/resources` 또는 `src/test/resources`로 복사하도록 구성되어 있습니다.

```text
backend_config/dev/monolithic/application.yml
backend_config/dev/monolithic/application-{dev,prod}.yml
backend_config/dev/monolithic/application-test.yml
```

로컬 실행 전 `application.yml`에는 최소한 다음 값이 필요합니다.

```yaml
server:
  port: 8080

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/theme_database
    username: root
    password: <DB_PASSWORD>
  data:
    redis:
      host: localhost
      port: 6379

jwt:
  secret: <JWT_SECRET>

file:
  base-url: http://localhost:8080
  storage: local
```

Kakao OAuth, AWS S3, CloudFront, allowed origin, token 만료 시간은 환경별 설정 파일이나 환경 변수로 관리합니다. 실제 secret 값은 저장소에 커밋하지 않습니다.

다음 민감값은 설정 파일에서 환경 변수로 참조하므로 배포 서버에 지정해야 합니다. 저장소 루트에서 `dev` 프로필로 직접 실행할 때는 로컬용 기본값을 사용하므로 지정하지 않아도 됩니다. 직접 만든 이미지를 Docker로 실행할 때는 이 기본값이 이미지에 없으므로 지정해야 합니다. S3 키는 `file.storage`가 `s3`일 때만 필요합니다.

```text
KAKAO_CLIENT_ID
KAKAO_CLIENT_SECRET
JWT_SECRET
AWS_S3_ACCESS_KEY
AWS_S3_SECRET_KEY
TEST_USER_PASSWORD
SPRING_DATASOURCE_PASSWORD
```

### 실행 명령

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

기본 서버 포트는 `8080`입니다.

Swagger UI가 활성화된 환경에서는 다음 주소에서 API를 확인할 수 있습니다.

```text
http://localhost:8080/swagger-ui/index.html
```

## Docker 실행

Docker Compose 구성은 backend, MySQL, Redis 서비스를 함께 실행합니다.

```bash
docker compose -f docker/docker-compose.yml up -d
```

주요 포트는 다음과 같습니다.

| 서비스 | 컨테이너 포트 | 호스트 포트 |
| --- | ---: | ---: |
| Backend | 8080 | 28080 |
| MySQL | 3306 | 23306 |
| Redis | 6379 | compose 내부 네트워크 |

Compose 실행에는 `docker/.env` 파일이 필요합니다.

```env
MYSQL_ROOT_PASSWORD=<DB_PASSWORD>
MYSQL_DATABASE=theme_database
MYSQL_ROOT_HOST=%
```

배포 이미지는 테스트가 통과한 JAR를 사용합니다. 환경 설정은 JAR에 포함되며, 민감값은 서버의 `backend.env` 환경 변수로, 서명 키는 서버 파일로 제공합니다.

### 이미지 직접 빌드

개발·운영 배포는 CI가 만든 이미지를 사용합니다. 로컬에서 이미지를 직접 만들 때는 저장소 루트에서 실행합니다.

```bash
./gradlew bootJar && docker build -t kakao-theme-maker:local .
```

Dockerfile은 미리 만든 JAR를 복사하므로, 소스나 설정을 바꾸면 두 명령을 함께 다시 실행해야 합니다. x86용은 `docker build`에 `--platform linux/amd64`를, ARM64용은 `--platform linux/arm64`를 붙입니다.

`image_builder.sh`는 이미지를 Docker Hub에 바로 푸시하므로 로컬 확인용으로 사용하지 않습니다.

## 테스트

전체 테스트는 다음 명령으로 실행합니다.

```bash
./gradlew test
```

테스트는 H2와 Embedded Redis를 사용합니다. Gradle의 `copyConfig`와 `copyTestConfig` task가 `backend_config/dev/monolithic`의 `application.yml`, `application-test.yml`, 테스트용 `release.jks`를 복사하므로 `backend_config` 서브모듈이 필요하며, 환경 변수는 지정하지 않아도 됩니다. Flyway 검증과 Android 통합 테스트에는 Docker가 필요합니다.

테스트 작성 시 권장 기준은 다음과 같습니다.

- Controller 변경은 MockMvc 기반 테스트를 추가합니다.
- 파일 업로드 기능은 DB rollback뿐 아니라 업로드 파일 정리까지 검증합니다.
- 인증/인가 기능은 owner/admin 성공/실패 케이스를 모두 확인합니다.
- QueryDSL 목록 조회는 정렬, pageable, 좋아요/북마크 계산을 함께 확인합니다.

## API 개요

응답은 도메인별 DTO 또는 공통 응답 래퍼를 사용합니다. 인증이 필요한 API는 `Authorization: Bearer <ACCESS_TOKEN>` 헤더 또는 refresh token cookie 흐름을 전제로 합니다.

### Auth / User

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/auth/local/sign-up` | 로컬 회원가입 |
| `POST` | `/api/auth/local/sign-in` | 로컬 로그인 및 토큰 발급 |
| `POST` | `/api/auth/local/sign-out` | 로그아웃 및 저장된 토큰 삭제 |
| `POST` | `/api/auth/reissue` | refresh token 기반 access token 재발급 |
| `GET` | `/api/users/me` | 현재 로그인 사용자 조회 |
| `PATCH` | `/api/users/me/profile-image` | 프로필 이미지 수정 |
| `PUT` | `/api/users/{public_user_id}/follow` | 사용자 팔로우 |
| `DELETE` | `/api/users/{public_user_id}/follow` | 사용자 팔로우 해제 |

### Theme

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/themes` | 새 테마 생성 |
| `PUT` | `/api/themes/{themeComponentId}` | 테마 색상/이미지/상태 수정 |
| `POST` | `/api/themes/{themeComponentId}/builds` | Android/iOS 테마 패키지 제작 시작 |
| `GET` | `/api/theme-builds/{buildId}` | 테마 패키지 제작 상태 조회 |
| `PUT` | `/api/themes/{id}/done` | 테마 완료 처리 |
| `GET` | `/api/themes/public` | 공개 테마 목록 조회 |
| `GET` | `/api/themes/popular` | 인기 테마 조회 |
| `GET` | `/api/themes/bookmarked` | 북마크한 테마 조회 |

### Design Component

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/design-components` | 디자인 컴포넌트 단일 업로드 |
| `POST` | `/api/design-components/bulk` | 디자인 컴포넌트 대량 업로드 |
| `GET` | `/api/design-components` | 디자인 컴포넌트 목록 조회 |
| `GET` | `/api/design-components/uploaded` | 내가 업로드한 컴포넌트 조회 |
| `GET` | `/api/design-components/bookmarked` | 북마크한 컴포넌트 조회 |
| `PUT` | `/api/design-components/{id}` | 디자인 컴포넌트 수정 |
| `DELETE` | `/api/design-components/{id}` | 디자인 컴포넌트 삭제 |

### Board / Post

| Method | Path | 설명 |
| --- | --- | --- |
| `GET` | `/api/theme-boards` | 테마 게시글 목록 조회 |
| `POST` | `/api/theme-boards` | 테마 게시글 생성 |
| `PUT` | `/api/theme-boards/{post_id}` | 테마 게시글 수정 |
| `GET` | `/api/design-boards` | 디자인 게시글 목록 조회 |
| `POST` | `/api/design-boards` | 디자인 게시글 생성 |
| `PATCH` | `/api/design-boards/{post_id}` | 디자인 게시글 수정 |

디자인 게시글 목록과 상세 목록은 `typeCodeGroup`(대분류)을 정확히 1개 받아야 합니다.
목록과 상세 목록은 대분류가 없거나 비었거나 2개 이상이면 400을 반환합니다.
단건 조회(`/api/design-boards/{post_id}`)는 게시글 전체 대표 이미지를 사용합니다. 비활성 에셋이 섞여 있으면 ID가 가장 작은 활성 에셋 이미지로 대체합니다.
목록 응답의 `groupAssets`에는 선택한 대분류의 활성 에셋이 모두 ID 순서로 담기며, FE가 이 이미지들을 배치해 썸네일을 만듭니다.
`previewImageUrl`은 그중 첫 번째 이미지이고, 상세 목록의 각 응답에서는 배열의 첫 번째 값이 같은 이미지입니다.

### Community / Catalog

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/posts/{post_id}/comments` | 댓글 작성 |
| `POST` | `/api/comments/{commentId}/like` | 댓글 좋아요 |
| `POST` | `/api/posts/{post_id}/prefer` | 게시글 좋아요 |
| `PUT` | `/api/bookmarks/posts/{post_id}` | 게시글 북마크 |
| `POST` | `/api/categories` | 카테고리 생성 |
| `GET` | `/api/users/me/custom-components` | 사용자 커스텀 컴포넌트 통합 조회 |

### Admin Seed

| Method | Path | 설명 |
| --- | --- | --- |
| `PUT` | `/api/component-types/seed` | 컴포넌트 타입 seed 반영 |
| `PUT` | `/api/color-styles/seed` | 색상 스타일 seed 반영 |
| `PUT` | `/api/platform-component-types/seeds` | 플랫폼별 컴포넌트 타입 seed 반영 |
| `PUT` | `/api/platform-color-styles/seeds` | 플랫폼별 색상 스타일 seed 반영 |

### Swagger 미노출 API

다음 API는 호출 기능은 유지하지만, `@Hidden`을 적용해 Swagger/OpenAPI 문서에서는 제외합니다.

| 영역 | 미노출 API |
| --- | --- |
| Color Style | `POST /api/color-styles`<br>`GET, PUT /api/color-styles/{colorStyleId}`<br>`PUT /api/color-styles/seed` |
| Component Type | `POST /api/component-types`<br>`GET, PUT /api/component-types/{componentTypeId}`<br>`PUT /api/component-types/seed` |
| Platform Seed | `PUT /api/platform-color-styles/seeds`<br>`PUT /api/platform-component-types/seeds` |
| Comment / Prefer | `GET /api/posts/comments/{commentId}`<br>`GET /api/comments/{commentId}/like`<br>`GET /api/posts/{postId}/prefer` |
| Tag | `GET /api/posts/{postId}/tags`<br>`PUT, DELETE /api/posts/tags/{tagId}` |
| Category | `GET, POST /api/categories`<br>`PATCH, DELETE /api/categories/{categoryId}`<br>`PUT, DELETE /api/categories/{categoryId}/posts/{postId}` |
| Bookmark | `PUT, DELETE /api/bookmarks/posts/{postId}`<br>`GET /api/users/me/bookmarked-posts`<br>`GET /api/design-components/bookmarked`<br>`GET /api/themes/bookmarked` |
| User | `PATCH /api/users/me/gender`<br>`PATCH /api/users/me/birth` |

## 디자인 에셋 삭제 정책

디자인 에셋 삭제는 비활성화 처리입니다. 기존 참조를 위해 DB 행과 이미지 파일을 보존하며,
이미 저장된 테마는 완성 여부와 관계없이 아래 정책을 적용합니다.
표는 비활성 상태에 따른 제약을 설명하며, 기존 인증·권한·요청 검증 조건은 별도로 적용됩니다.

| 대상 | 핵심 정책 |
| --- | --- |
| 디자인 에셋 | 비활성 에셋은 직접 조회·수정 시 404, 목록에서 제외. 수정 권한이 없으면 활성 여부 검사 전에 403. 삭제·재삭제는 소유자·관리자 권한 검사 후 204 |
| 디자인 게시글 조회 | 활성 에셋의 정보만 표시. 선택한 대분류에 활성 에셋이 없으면 목록·상세 목록에서 제외. 단건은 게시글 전체에 활성 에셋이 없으면 404 |
| 게시글 전체 대표 이미지 | 디자인 게시글 생성·수정 응답과 사용자별 글·북마크·좋아요 목록에서 사용. 일부 에셋이 비활성이면 가장 작은 ID의 활성 에셋 이미지로 대체 |
| 디자인 게시글 생성·수정 | 비활성 에셋 신규 연결·제거 후 재연결은 404. 기존 비활성 연결 유지는 허용하지만 수정 결과에 활성 에셋이 하나 이상 남아야 함 |
| 기존 테마 | 조회·미리보기·Android/iOS 빌드·이름·색상 수정 허용. 파일을 보내지 않으면 기존 비활성 에셋 유지·inset 수정 허용. 연결 제거는 deleteTypeCodes로 요청 |
| 테마의 에셋 변경 | 에셋 ID 대신 TypeCode 이름의 이미지 파일 part로 교체·새 연결. 새 활성 에셋을 생성하며 기존 에셋과 원본 파일은 보존 |
| 테마 생성·복제 | 기본 테마 복사 대상이나 복제 요청에 비활성 에셋이 포함되면 404로 전체 실패 |
| 테마 게시글·통합 목록 | 기존 테마 게시글은 유지. 통합 목록에서 DESIGN은 비활성 제외, THEME은 유지 |

FE 참고 사항:

- 테마 수정은 multipart 요청으로 request JSON과 TypeCode별 이미지 파일을 전달합니다. typeCodes는 inset 정보이며, 연결 제거는 null 대신 deleteTypeCodes를 사용합니다.
- 기존 테마 이미지는 테마 조회 응답으로 표시하며, 에셋 단건 API로 재조회하면 404가 될 수 있습니다.
- 테마 조회 성공이 복제 가능을 의미하지 않습니다. 복제 요청에 비활성 에셋이 포함되면 실패합니다.

## 운영 및 보안 메모

- JWT secret, Kakao OAuth client secret, AWS access key, DB password는 코드와 README에 직접 기록하지 않습니다.
- 운영 환경에서는 Swagger UI와 개발용 인증 API 노출 여부를 별도로 제한해야 합니다.
- 파일 저장소를 `local`로 사용할 때는 정적 리소스 URL prefix와 실제 업로드 경로가 일치해야 합니다.
- S3 저장소를 사용할 때는 bucket, region, CloudFront 도메인, IAM 권한을 환경별로 분리합니다.
- refresh token rotation은 Redis 저장값을 기준으로 처리되므로 Redis 장애 또는 데이터 초기화가 로그인 세션에 영향을 줄 수 있습니다.
- Android 테마 패키징은 Docker socket과 임시 디렉터리를 사용하므로 배포 환경에서 컨테이너 권한을 신중하게 제한해야 합니다.
