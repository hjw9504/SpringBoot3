# Auth Server - Spring Boot 3 인증 서버

Spring Boot 3 기반의 인증/소셜 기능 백엔드 서버입니다. JWT 인증, OAuth2/OIDC(카카오) 연동, 게시글·댓글·좋아요·팔로우·실시간 채팅·AI 통합 기능을 제공합니다.

---

## 기술 스택

| 분류 | 기술 |
|------|------|
| Language | Java 21 |
| Framework | Spring Boot 3.1.0 |
| ORM | Spring Data JPA (Hibernate) |
| Database | MySQL |
| Cache | Redis (Lettuce) |
| Message Queue | Apache Kafka |
| HTTP Client | OpenFeign + Apache HttpClient |
| Auth | JWT (JJWT 0.12.3), RSA-2048, RS512 |
| WebAuthn | Yubico webauthn-server-core 2.10.1 |
| OAuth | Kakao OAuth2 / OIDC 1.0 |
| Real-time | WebSocket (STOMP + SockJS) |
| AI | Google Gemini API |
| Build | Gradle |
| Container | Docker (멀티 스테이지 빌드) |
| CI/CD | GitHub Actions + AWS EC2 |

---

## 프로젝트 구조

```
src/main/java/com/example/jdkproject/
├── JdkTestApplication.java          # 메인 진입점
├── client/                          # Feign HTTP 클라이언트
│   ├── GeminiClient.java            # Gemini AI 연동
│   ├── KakaoAuthClient.java         # 카카오 OAuth 인증
│   ├── KakaoOidcClient.java         # 카카오 OIDC 사용자 정보
│   └── OAuth2Client.java            # 범용 OAuth2 클라이언트
├── config/                          # 설정 클래스
│   ├── RedisConfig.java             # Redis/Lettuce 설정
│   ├── SecurityConfig.java          # Spring Security 설정
│   ├── WebAuthnConfig.java          # WebAuthn RelyingParty 설정
│   ├── WebAuthnCredentialRepository.java # WebAuthn CredentialRepository 구현
│   └── WebSocketConfig.java         # WebSocket STOMP 설정
├── controller/                      # REST API 컨트롤러
│   ├── UserController.java          # 사용자/인증 API
│   ├── PasskeyController.java       # 패스키(WebAuthn) API
│   ├── OAuthController.java         # OAuth API
│   ├── PostController.java          # 게시글 API
│   ├── CommentController.java       # 댓글 API
│   ├── FollowController.java        # 팔로우 API
│   ├── ChattingController.java      # 채팅 REST + WebSocket API
│   ├── AiController.java            # AI API
│   └── ControllerAdvice.java        # 전역 예외 처리
├── domain/                          # 도메인 모델 (응답용 객체)
│   ├── Member.java                  # 사용자 정보
│   ├── Posting.java                 # 게시글 정보
│   ├── Response.java                # 공통 응답 래퍼
│   ├── KakaoOAuthRequest/Response   # 카카오 OAuth 모델
│   └── KakaoOIDCResponse.java       # 카카오 OIDC 모델
├── dto/                             # Data Transfer Object
├── entity/                          # JPA 엔티티 (Vo 접미사)
├── enums/                           # 열거형
├── exception/                       # 예외 처리 (ErrorStatus)
├── repository/                      # 데이터 접근 계층
└── service/                         # 비즈니스 로직
```

---

## 환경 설정

### 애플리케이션 포트
- **dev**: 8081
- **prod**: 8080

### 필수 인프라

| 서비스 | 개발 환경 | 운영 환경 |
|--------|----------|----------|
| MySQL | localhost:3306 / DB: TEST | EC2:3306 / DB: USER |
| Redis | 127.0.0.1:6379 | 127.0.0.1:6379 |
| Kafka | localhost:9092 | localhost:9092 |

### 프로파일 구성
```
application.properties               # 공통 설정
application-dev.properties           # 개발 환경
application-prod.properties          # 운영 환경
application-secret-dev.properties    # 개발 시크릿 (버전 관리 제외)
application-secret-prod.properties   # 운영 시크릿 (버전 관리 제외)
```

### 프로파일 전환
```bash
# 개발 환경
java -jar auth-server.jar --spring.profiles.active=dev

# 운영 환경
java -jar auth-server.jar --spring.profiles.active=prod
```

---

## API 명세

### 학습 글 목록

| 요청 | 응답 |
| --- | --- |
| `GET /study-page` | 기존 요약 배열 |
| `GET /study-page?categoryId=20` | 해당 카테고리의 요약 배열 |
| `GET /study-page?page=0&size=8` | 전체 공개 글 중 첫 8건과 페이지 정보 |
| `GET /study-page?categoryId=20&page=1&size=8` | 해당 카테고리의 두 번째 페이지 |
| `GET /study-page/274` | 본문을 포함한 상세 정보 |

`page` 또는 `size`를 보내면 서버에서 페이징합니다. 페이지는 0부터 시작하며 기본값은 `page=0`, `size=8`입니다. `size`는 1~100까지 허용합니다. 잘못된 범위나 형식은 HTTP 400과 오류 코드 108을 반환합니다.

페이징 응답의 `result_data`에는 요약 배열 `content`, `page`, `size`, `total_elements`, `total_pages`, `first`, `last`, `has_next`, `has_previous`가 들어갑니다. 등록 시각 내림차순으로 정렬하고 동률이면 페이지 ID가 큰 글을 먼저 반환합니다. 마지막 페이지를 넘기면 요약 배열은 비어 있고 전체 건수는 유지됩니다.


### 공통 응답 포맷

모든 REST 응답은 아래 포맷을 사용합니다. 필드명은 snake_case로 직렬화됩니다.

```json
{
  "result_data": {},
  "status": "OK",
  "error_code": 0,
  "message": null
}
```

- `result_data`: 응답 데이터 (null이면 필드 생략)
- `status`: HTTP 상태 (`"OK"`, `"BAD_REQUEST"`, `"NOT_FOUND"` 등)
- `error_code`: 0 = 성공, 그 외 = 에러 코드
- `message`: 에러 메시지 (성공 시 필드 생략)

### 인증 헤더

보호된 엔드포인트는 요청 헤더에 JWT 토큰이 필요합니다.
```
token: <JWT_TOKEN>
```

---

### 사용자 API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/` | - | 헬스체크 |
| POST | `/user/register` | - | 회원가입 |
| POST | `/user/login` | - | 로그인 (JWT 발급) |
| POST | `/user/idp/register` | - | IDP(카카오) 회원가입 |
| POST | `/user/idp/login` | - | IDP(카카오) 로그인 |
| POST | `/user/login/verify` | - | 2차 인증 로그인 (이메일 인증 코드 검증) |
| GET | `/user/info` | O | 사용자 정보 조회 |
| GET | `/check/userId` | - | 아이디 중복 확인 |
| POST | `/user/token/verify` | O | JWT 토큰 검증 |
| POST | `/reset/password` | - | 비밀번호 초기화 |
| POST | `/update/nickname` | O | 닉네임 변경 (1일 1회 제한) |

#### 회원가입 요청
```http
POST /user/register
Content-Type: application/json

{
  "userId": "user1",
  "userPw": "password123",
  "name": "홍길동",
  "email": "user@example.com",
  "phone": "01012345678",
  "nickname": "길동이"
}
```

#### 회원가입 응답
```json
{
  "result_data": "success",
  "status": "OK",
  "error_code": 0
}
```

#### 로그인 요청
```http
POST /user/login
Content-Type: application/json

{
  "userId": "user1",
  "userPw": "password123"
}
```

#### 로그인 응답 (일반 사용자)
```json
{
  "result_data": {
    "memberId": "550e8400-e29b-41d4-a716-446655440000",
    "userId": "user1",
    "name": "홍길동",
    "nickName": "길동이",
    "email": "암호화된_이메일",
    "phone": "암호화된_전화번호",
    "role": "USER",
    "token": "<JWT_TOKEN>"
  },
  "status": "OK",
  "error_code": 0
}
```

#### 로그인 응답 (ADMIN - 2차 인증 필요)

ADMIN 역할인 경우 토큰이 발급되지 않고 `emailVerifyToken`이 반환됩니다. 클라이언트는 이메일 인증 코드를 받은 후 `/user/login/verify`로 2차 인증을 완료해야 합니다.

```json
{
  "result_data": {
    "memberId": "550e8400-e29b-41d4-a716-446655440000",
    "userId": "admin1",
    "name": "관리자",
    "nickName": "관리자",
    "role": "ADMIN",
    "emailVerifyToken": "<EMAIL_VERIFY_TOKEN>"
  },
  "status": "OK",
  "error_code": 0
}
```

#### 2차 인증 로그인 요청

`/email/verify` API를 통해 인증 코드를 받은 후, 아래 API로 2차 인증을 완료합니다.

```http
POST /user/login/verify
Content-Type: application/json

{
  "userId": "admin1",
  "emailVerifyToken": "<EMAIL_VERIFY_TOKEN>",
  "authCode": "123456"
}
```

#### 2차 인증 로그인 응답
```json
{
  "result_data": {
    "memberId": "550e8400-e29b-41d4-a716-446655440000",
    "userId": "admin1",
    "name": "관리자",
    "nickName": "관리자",
    "role": "ADMIN",
    "token": "<JWT_TOKEN>"
  },
  "status": "OK",
  "error_code": 0
}
```

#### 사용자 정보 조회 요청
```http
GET /user/info?id=user1&member_id=550e8400-e29b-41d4-a716-446655440000
token: <JWT_TOKEN>
```

#### 사용자 정보 조회 응답
```json
{
  "result_data": [
    {
      "memberId": "550e8400-e29b-41d4-a716-446655440000",
      "userId": "user1",
      "name": "홍길동",
      "nickName": "길동이",
      "role": "USER",
      "profileImage": "https://example.com/image.jpg",
      "registerTime": "2024-01-01T00:00:00",
      "recentLoginTime": "2024-06-01T12:00:00"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

#### 아이디 중복 확인 응답
```json
{
  "result_data": false,
  "status": "OK",
  "error_code": 0
}
```
> `false` = 사용 가능, `true` = 이미 존재

#### IDP 로그인 요청
```http
POST /user/idp/login
Content-Type: application/json

{
  "accessToken": "<IDP_ACCESS_TOKEN>",
  "idpType": "kakao"
}
```

#### 비밀번호 초기화 요청
```http
POST /reset/password
Content-Type: application/json

{
  "userId": "user1",
  "newUserPw": "newPassword123"
}
```

#### 닉네임 변경 요청
```http
POST /update/nickname
token: <JWT_TOKEN>
Content-Type: application/json

{
  "memberId": "550e8400-e29b-41d4-a716-446655440000",
  "nickName": "새닉네임"
}
```

---

### OAuth API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/oauth/{idpType}` | - | OAuth 인증 URL 리다이렉트 |
| GET | `/oauth/callback/{idpType}` | - | OAuth 콜백 처리 후 프론트로 리다이렉트 |
| POST | `/oauth/token/verify/{idpType}` | - | IDP 액세스 토큰 검증 |
| POST | `/oauth/check/idp/register` | - | IDP 사용자 가입 여부 확인 |

- `idpType`: `kakao`, `google`, `oauth2`

#### IDP 토큰 검증 요청
```http
POST /oauth/token/verify/kakao
Content-Type: application/json

{
  "accessToken": "<KAKAO_ACCESS_TOKEN>",
  "idpType": "kakao"
}
```

#### IDP 토큰 검증 응답
```json
{
  "result_data": {
    "idpUserId": "kakao_12345678",
    "idpType": "kakao"
  },
  "status": "OK",
  "error_code": 0
}
```

#### IDP 가입 여부 확인 응답
```json
{
  "result_data": true,
  "status": "OK",
  "error_code": 0
}
```
> `true` = 이미 가입된 IDP 사용자

---

### 패스키 (WebAuthn) API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/passkey` | O | 본인 패스키 목록 조회 |
| DELETE | `/passkey/{id}` | O | 본인 패스키 삭제 |
| GET | `/passkey/register/options` | O | 패스키 등록 옵션 요청 (challenge 생성) |
| POST | `/passkey/register/verify` | O | 패스키 등록 검증 |
| GET | `/passkey/login/options` | - | 패스키 로그인 옵션 요청 (challenge 생성) |
| POST | `/passkey/login/verify` | - | 패스키 로그인 검증 (JWT 발급) |

#### 패스키 목록 조회 응답
```json
{
  "result_data": [
    {
      "id": 1,
      "credentialId": "base64url_encoded_credential_id",
      "transports": ["internal", "hybrid"],
      "registerTime": "2024-06-01T12:00:00"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

#### 패스키 삭제 요청
```http
DELETE /passkey/1
token: <JWT_TOKEN>
```

#### 패스키 등록 옵션 요청
```http
GET /passkey/register/options
token: <JWT_TOKEN>
```

#### 패스키 등록 옵션 응답

WebAuthn `navigator.credentials.create()` 호출에 사용할 `PublicKeyCredentialCreationOptions` JSON을 반환합니다.

```json
{
  "result_data": {
    "rp": { "name": "Auth Server", "id": "jungs-auth.dev" },
    "user": { "name": "user1", "displayName": "user1", "id": "base64url_user_handle" },
    "challenge": "base64url_challenge",
    "pubKeyCredParams": [...],
    "excludeCredentials": [...]
  },
  "status": "OK",
  "error_code": 0
}
```

#### 패스키 등록 검증 요청

`navigator.credentials.create()` 응답 JSON을 그대로 전달합니다.

```http
POST /passkey/register/verify
token: <JWT_TOKEN>
Content-Type: application/json

{ ... navigator.credentials.create() 응답 JSON ... }
```

#### 패스키 로그인 옵션 요청
```http
GET /passkey/login/options
GET /passkey/login/options?user_id=user1
```

#### 패스키 로그인 옵션 응답

WebAuthn `navigator.credentials.get()` 호출에 사용할 `PublicKeyCredentialRequestOptions` JSON을 반환합니다.

```json
{
  "result_data": {
    "challenge": "base64url_challenge",
    "rpId": "jungs-auth.dev",
    "allowCredentials": [...],
    "userVerification": "preferred"
  },
  "status": "OK",
  "error_code": 0
}
```

#### 패스키 로그인 검증 요청

`navigator.credentials.get()` 응답 JSON을 그대로 전달합니다.

```http
POST /passkey/login/verify
Content-Type: application/json

{ ... navigator.credentials.get() 응답 JSON ... }
```

#### 패스키 로그인 검증 응답
```json
{
  "result_data": {
    "memberId": "550e8400-e29b-41d4-a716-446655440000",
    "userId": "user1",
    "name": "홍길동",
    "nickName": "길동이",
    "role": "USER",
    "token": "<JWT_TOKEN>"
  },
  "status": "OK",
  "error_code": 0
}
```

---

### 게시글 API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/posting/all` | O | 전체 게시글 목록 조회 (좋아요 여부 포함) |
| GET | `/posting/list` | O | 내 게시글 목록 조회 |
| GET | `/posting/detail/{postingId}` | O | 게시글 상세 조회 |
| POST | `/posting/register` | O | 게시글 등록 (`id=0`) / 수정 (`id!=0`) |
| DELETE | `/posting/{postingId}` | O | 게시글 삭제 |
| GET | `/posting/likes/{postingId}` | O | 게시글 좋아요 목록 조회 |
| POST | `/posting/likes/{type}/{postingId}` | O | 좋아요 추가(`i`) / 삭제(`d`) |

#### 전체 게시글 목록 조회 응답
```json
{
  "result_data": [
    {
      "id": 1,
      "title": "제목",
      "body": "본문 내용",
      "likes": 5,
      "registerTime": "2024-06-01 12:00:00",
      "commentCount": 3,
      "member": {
        "memberId": "550e8400-e29b-41d4-a716-446655440000",
        "name": "홍길동",
        "profileImage": "https://example.com/image.jpg",
        "isLikeTrue": true
      }
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

#### 게시글 상세 조회 응답
```json
{
  "result_data": {
    "id": 1,
    "memberId": "550e8400-e29b-41d4-a716-446655440000",
    "title": "제목",
    "body": "본문 내용",
    "profileImage": "https://example.com/image.jpg",
    "registerTime": "2024-06-01 12:00:00",
    "modTime": "2024-06-02 10:00:00",
    "name": "홍길동",
    "likes": 5
  },
  "status": "OK",
  "error_code": 0
}
```

#### 게시글 등록/수정 요청
```http
POST /posting/register
token: <JWT_TOKEN>
Content-Type: application/json

{
  "id": 0,
  "memberId": "550e8400-e29b-41d4-a716-446655440000",
  "title": "새 게시글 제목",
  "body": "게시글 내용입니다."
}
```
> `id=0` → 신규 등록, `id!=0` → 수정

#### 좋아요 목록 조회 응답
```json
{
  "result_data": [
    {
      "memberId": "550e8400-e29b-41d4-a716-446655440000",
      "postingId": 1,
      "userId": "user1",
      "profileImage": "https://example.com/image.jpg"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

---

### 내 경력 API

모든 요청에 액세스 토큰이 필요합니다. 회원 ID는 토큰에서 가져옵니다. 다른 회원의 기록과 존재하지 않는 기록은 모두 HTTP 404를 반환합니다.

| 메서드 | 경로 | 기능 |
|---|---|---|
| POST | `/my-career` | 등록 |
| GET | `/my-career` | 내 기록 전체 조회 (ID 내림차순) |
| GET | `/my-career/{id}` | 상세 조회 |
| PUT | `/my-career/{id}` | 전체 수정 |
| DELETE | `/my-career/{id}` | 삭제 |

제목(`title`)만 필수이며 공백만 입력할 수 없습니다. `status`는 최대 100자, `memo`는 최대 500자, `title`, `link`, `end_date`는 각각 최대 255자입니다. `end_date`는 문자열로 저장합니다. PUT에서 생략한 선택 항목은 비워집니다. 서버는 등록 시 `register_time`과 `mod_time`을 설정하고 수정 시 `mod_time`만 갱신합니다.

#### 개발 서버 curl 예시

```bash
URL='http://localhost:8081/my-career'
TOKEN='발급받은_ACCESS_TOKEN'

# 등록
curl -X POST "$URL" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"백엔드 개발자","status":"지원 예정","link":"https://example.com/jobs/1","memo":"이력서 준비","end_date":"2027-01-31"}'

# 전체 조회
curl "$URL" -H "Authorization: Bearer $TOKEN"

# 상세 조회 (등록 응답의 result_data.id 사용)
ID=4
curl "$URL/$ID" -H "Authorization: Bearer $TOKEN"

# 수정
curl -X PUT "$URL/$ID" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"백엔드 개발자","status":"지원 완료","link":"https://example.com/jobs/1","memo":"이력서 제출","end_date":"2027-01-31"}'

# 삭제
curl -X DELETE "$URL/$ID" -H "Authorization: Bearer $TOKEN"
```

### 메모 API

모든 요청에 `Authorization: Bearer <accessToken>` 헤더를 보냅니다. 서버는 토큰에서 회원 ID를 가져옵니다. 다른 회원의 메모와 존재하지 않는 메모는 모두 HTTP 404를 반환합니다.

| 메서드 | 경로 | 기능 |
|---|---|---|
| POST | `/memo` | 메모 등록 |
| GET | `/memo` | 내 메모 전체 조회 (ID 내림차순) |
| GET | `/memo/{id}` | 내 메모 상세 조회 |
| PUT | `/memo/{id}` | 내 메모 전체 수정 |
| DELETE | `/memo/{id}` | 내 메모 삭제 |

등록과 수정은 `Content-Type: application/json`을 사용합니다. 제목과 본문은 공백만 입력할 수 없는 필수 항목입니다. 카테고리는 선택 항목이며 수정할 때 생략하면 기존 값이 지워집니다. 각 필드는 최대 255자입니다.

```json
{
  "title": "회의 준비",
  "category": "업무",
  "body": "다음 주 일정을 확인하기"
}
```

등록·상세 조회·수정 응답의 `resultData`에는 `id`, `memberId`, `title`, `category`, `body`, `registerTime`, `modTime`이 담깁니다. 서버는 등록 시 두 시간을 같은 값으로 설정하고 수정 시 `modTime`만 갱신합니다. 시간 형식은 `yyyy-MM-dd HH:mm:ss`입니다.

### 댓글 API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/comment/{postingId}` | O | 게시글 댓글 전체 조회 |
| POST | `/comment/{postingId}` | O | 댓글 등록 |

#### 댓글 조회 응답
```json
{
  "result_data": {
    "posting_id": 1,
    "comments": [
      {
        "member_id": "550e8400-e29b-41d4-a716-446655440000",
        "comment": "댓글 내용입니다.",
        "register_time": "2024-06-01 13:00:00",
        "profileImage": "https://example.com/image.jpg"
      }
    ]
  },
  "status": "OK",
  "error_code": 0
}
```

#### 댓글 등록 요청
```http
POST /comment/1
token: <JWT_TOKEN>
Content-Type: application/json

{
  "comment": "댓글 내용입니다."
}
```

---

### 팔로우 API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/follow/friends/list` | O | 팔로워 목록 조회 |
| POST | `/follow` | O | 팔로우 |
| POST | `/follow/unlink` | O | 언팔로우 |

#### 팔로워 목록 조회 응답
```json
{
  "result_data": [
    {
      "member_id": "550e8400-e29b-41d4-a716-446655440000",
      "follow_member_id": "660f9500-f30c-52e5-b827-557766551111",
      "user_id": "user1",
      "follow_user_id": "user2",
      "register_time": "2024-01-01T00:00:00",
      "followed_time": "2024-06-01T12:00:00",
      "profile_image": "https://example.com/image1.jpg",
      "follow_profile_image": "https://example.com/image2.jpg"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

#### 팔로우/언팔로우 요청
```http
POST /follow
token: <JWT_TOKEN>
Content-Type: application/json

{
  "follow_member_id": "660f9500-f30c-52e5-b827-557766551111"
}
```

---

### AI API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| POST | `/ai/chat` | O | Gemini AI 응답 요청 |

#### AI 채팅 요청
```http
POST /ai/chat
token: <JWT_TOKEN>
Content-Type: application/json

{
  "message": "스프링 부트가 뭔가요?"
}
```

#### AI 채팅 응답
```json
{
  "result_data": "스프링 부트는 스프링 프레임워크 기반의 ...",
  "status": "OK",
  "error_code": 0
}
```

---

### 채팅 REST API

| Method | URL | 인증 | 설명 |
|--------|-----|------|------|
| GET | `/chat/room` | O | 채팅방 목록 조회 |
| POST | `/chat/room` | O | 채팅방 생성 |
| GET | `/chat/message` | O | 채팅 메시지 조회 |

#### 채팅방 목록 조회 응답
```json
{
  "result_data": [
    {
      "room_id": 1,
      "name": "채팅방 이름",
      "register_time": "2024-06-01T12:00:00"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

#### 채팅방 생성 요청
```http
POST /chat/room
token: <JWT_TOKEN>
Content-Type: application/json

{
  "room_name": "새 채팅방",
  "member_id": "550e8400-e29b-41d4-a716-446655440000"
}
```

#### 채팅 메시지 조회 요청/응답
```http
GET /chat/message?room_id=1
token: <JWT_TOKEN>
```
```json
{
  "result_data": [
    {
      "roomId": 1,
      "memberId": "550e8400-e29b-41d4-a716-446655440000",
      "message": "안녕하세요!",
      "registerTime": "2024-06-01T12:00:00",
      "userId": "user1",
      "sender": "홍길동"
    }
  ],
  "status": "OK",
  "error_code": 0
}
```

---

### 채팅 WebSocket API

STOMP 프로토콜 기반 실시간 채팅입니다.

#### 연결
```
ws://localhost:8080/ws-chat
```
> SockJS 지원: `http://localhost:8080/ws-chat` (SockJS 클라이언트 사용 시)

#### 메시지 발행 (클라이언트 → 서버)
```
SEND destination:/pub/message
```

#### 메시지 구독 (서버 → 클라이언트)
```
SUBSCRIBE /sub/chat/room/{roomId}
```

#### WebSocket 메시지 포맷
```json
{
  "type": "ENTER",
  "room_id": 1,
  "room_name": "채팅방 이름",
  "member_id": "550e8400-e29b-41d4-a716-446655440000",
  "token": "<JWT_TOKEN>",
  "sender": "홍길동",
  "message": "홍길동님이 입장하셨습니다."
}
```

| type | 설명 |
|------|------|
| `ENTER` | 채팅방 입장 |
| `TALK` | 메시지 전송 |
| `LEAVE` | 채팅방 퇴장 |

---

## 인증 흐름

### 일반 로그인
```
클라이언트 → POST /user/login
         ← JWT 토큰 (RS512, 유효시간 60분)
         → 이후 요청에 token 헤더 첨부
```

### 2차 인증 로그인 (ADMIN)
```
클라이언트 → POST /user/login
         ← role=ADMIN인 경우: emailVerifyToken 반환 (토큰 미발급)
클라이언트 → /email/verify API로 이메일 인증 코드 수신
         → POST /user/login/verify (userId, emailVerifyToken, authCode)
         ← JWT 토큰 발급
```

### 패스키 로그인
```
클라이언트 → GET /passkey/login/options
         ← PublicKeyCredentialRequestOptions (challenge 포함)
         → navigator.credentials.get() 호출
         → POST /passkey/login/verify (WebAuthn 응답 JSON)
         ← JWT 토큰 발급
```

### OAuth (카카오) 로그인
```
클라이언트 → GET /oauth/kakao
         ← 카카오 인증 페이지로 리다이렉트
카카오   → GET /oauth/callback/kakao?code=...
         ← OIDC로 사용자 정보 조회 후 프론트로 리다이렉트
               (access_token, idp_type 쿼리 파라미터 포함)
프론트   → POST /user/idp/login (access_token으로 JWT 발급)
```

---

## 토큰 구조

### Access Token (JWT)

로그인 성공 시 발급되는 JWT입니다. 알고리즘은 **RS512** (RSA-2048 비대칭키)이며 유효시간은 **60분**입니다.

#### JWT 구조

```
Header.Payload.Signature
```

**Header**
```json
{
  "alg": "RS512",
  "typ": "JWT"
}
```

**Payload (Claims)**
```json
{
  "sub": "550e8400-e29b-41d4-a716-446655440000",  
  "jti": "aB3xZ9qR1mN7kP2s",                      
  "iss": "jungs.com",                              
  "iat": 1717228800,                               
  "exp": 1717232400                                
}
```

**Signature**
- 사용자별 RSA-2048 **개인키**(`member_secure.private_key`)로 서명
- 검증 시 동일 사용자의 **공개키**(`member_secure.public_key`)로 확인

---

### Refresh Token

Access Token 재발급에 사용하는 토큰입니다. 유효시간은 **7일**입니다.

- **형식**: 64바이트 난수를 Base64 URL 인코딩 (패딩 없음)
- **예시**: `xK9mP2qR8nZ3vL5aB7cD1eF4gH6iJ0kM...`

---

### Redis 저장 구조

토큰 검증에 필요한 정보를 Redis에 저장합니다.

| Key 형식 | Value | TTL | 설명 |
|----------|-------|-----|------|
| `{jti}` | JtiInfo JSON | 60분 | JWT의 jti claim 값을 키로 사용 |
| `RT:{refreshToken}` | memberId | 7일 | Refresh Token 검증용 |

**JtiInfo JSON** (Redis에 저장되는 값)
```json
{
  "memberId": "550e8400-e29b-41d4-a716-446655440000",
  "name": "홍길동",
  "email": "암호화된_이메일"
}
```

---

### @TokenCheck 동작 흐름

`@TokenCheck` 어노테이션이 붙은 컨트롤러 메서드는 AOP(`TokenCheckAspect`)가 가로채서 아래 순서로 토큰을 검증합니다.

```
1. 요청 헤더에서 토큰 추출
   └─ token: <JWT_TOKEN>

2. JWT Payload Base64 디코딩 → jti 추출 (서명 검증 전)

3. Redis에서 jti로 JtiInfo 조회
   └─ 없으면 → 401 TOKEN_VERIFY_FAIL

4. JtiInfo.memberId로 DB에서 공개키 조회
   └─ member_secure 테이블 (Base64 → PublicKey 객체)

5. RS512 서명 검증 + 만료 시각 확인
   └─ 실패 시 → 401 TOKEN_VERIFY_FAIL

6. 검증 성공 → request.setAttribute("jtiInfo", jtiInfo)
   └─ 컨트롤러에서 request.getAttribute("jtiInfo")로 사용자 정보 접근
```

**컨트롤러에서 사용자 정보 접근 예시**
```java
@TokenCheck
@GetMapping("/user/info")
public Response<?> getInfo(HttpServletRequest request) {
    JtiInfo jtiInfo = (JtiInfo) request.getAttribute("jtiInfo");
    String memberId = jtiInfo.getMemberId(); // 인증된 사용자 ID
    String name     = jtiInfo.getName();
    String email    = jtiInfo.getEmail();
    // ...
}
```

---

### 토큰 발급/검증 전체 흐름

```
[회원가입]
클라이언트 → POST /user/register
           → DB: member 저장 + RSA-2048 키 쌍 생성 → member_secure 저장

[로그인]
클라이언트 → POST /user/login
           → 비밀번호 SHA-256 검증
           → DB: member_secure에서 개인키 로드
           → JWT 생성 (RS512, sub=memberId, jti=랜덤20자)
           → Redis: {jti} → JtiInfo (60분), RT:{refreshToken} → memberId (7일)
           ← Access Token + Refresh Token 반환

[인증이 필요한 API 호출]
클라이언트 → 헤더: token: <ACCESS_TOKEN>
           → @TokenCheck AOP 실행
             1. JWT payload 파싱 → jti 추출
             2. Redis: jti → JtiInfo 조회
             3. DB: memberId → 공개키 조회
             4. RS512 서명 + 만료 검증
           → 컨트롤러 실행 (request에 jtiInfo 주입)
           ← 응답 반환

[Access Token 재발급]
클라이언트 → Refresh Token 제출
           → Redis: RT:{token} → memberId 확인
           → 새 Access Token + Refresh Token 발급
           → 기존 Refresh Token Redis에서 삭제
           ← 새 토큰 반환
```

---

## 데이터베이스 테이블

| 테이블 | 설명 |
|--------|------|
| `member` | 사용자 계정 |
| `member_secure` | 사용자별 RSA 키 쌍 |
| `member_channel` | IDP 계정 연결 정보 |
| `tb_passkey_credential` | 패스키(WebAuthn) 인증 정보 |
| `member_follower` | 팔로우 관계 |
| `posting` | 게시글 |
| `posting_comment` | 댓글 |
| `posting_likes_log` | 좋아요 이력 |
| `idp_oauth` | OAuth 공급자 설정 |
| `tb_chat_room` | 채팅방 |
| `tb_chat_room_member` | 채팅방 멤버 |
| `chat_log` | 채팅 메시지 이력 |

---

## 에러 코드

| HTTP | 에러코드 | 설명 |
|------|----------|------|
| 404 | 101 | 리소스를 찾을 수 없음 |
| 400 | 102 | 이미 존재하는 리소스 |
| 400 | 103 | 필수 파라미터 누락 |
| 400 | 105 | 잘못된 비밀번호 |
| 400 | 106 | 닉네임 변경 불가 (1일 1회 제한) |
| 400 | 107 | 동일한 비밀번호 |
| 400 | 108 | 잘못된 요청 |
| 400 | 110 | 등록되지 않은 IDP 사용자 |
| 400 | 201 | 토큰 검증 실패 |
| 400 | 202 | 토큰 파싱 오류 |
| 400 | 203 | Refresh Token 검증 실패 |
| 400 | 204 | 토큰 만료 |
| 400 | 205 | 이메일 인증 토큰 초과 |
| 400 | 206 | 이메일 인증 토큰 검증 실패 |
| 400 | 401 | 패스키 챌린지 유효하지 않음 |
| 400 | 402 | 패스키 검증 실패 |
| 400 | 403 | 이미 등록된 패스키 |
| 400 | 301 | 게시글 등록 실패 |
| 400 | 310 | 이미 팔로우한 사용자 |
| 500 | 501 | 서버 오류 |

#### 에러 응답 예시
```json
{
  "status": "BAD_REQUEST",
  "error_code": 201,
  "message": "TOKEN VERIFY FAIL"
}
```

---

## Kafka 메시지

로그인 성공 시 `auth_login` 토픽으로 아래 정보를 발행합니다.

```json
{
  "memberId": "550e8400-e29b-41d4-a716-446655440000",
  "name": "홍길동"
}
```

- Consumer Group: `auth_group`
- Auto Offset Reset: `earliest`

---

## 빌드 및 실행

```bash
# 빌드 (테스트 제외)
./gradlew clean build -x test

# 실행 (dev)
java -jar build/libs/auth-server.jar --spring.profiles.active=dev

# 실행 (prod)
java -jar build/libs/auth-server.jar --spring.profiles.active=prod
```

---

## Docker

멀티 스테이지 빌드를 사용합니다.

```bash
# 이미지 빌드
docker build -t auth-server .

# 컨테이너 실행
docker run -p 8080:8080 auth-server
```

**JVM 메모리 설정**: `-Xms512m -Xmx512m`

---

## Vultr 자동 배포

`develop`에 푸시하면 GitHub Actions가 해당 커밋의 Docker 이미지를 빌드해 SSH로 Vultr에 전송합니다. Runner가 저장소의 `compose.yaml`을 사용해 서버의 컨테이너를 교체하고 `/token/public-key` 응답을 확인합니다. 단일 컨테이너를 교체하는 동안 짧은 중단이 발생합니다. 배포나 응답 확인에 실패하면 이 Compose 프로젝트의 직전 컨테이너 이미지로 복구를 시도합니다.

### 배포 확인

푸시 후 GitHub **Actions → Deploy auth-server to Vultr**에서 결과를 확인합니다. 서버에서 실행 상태와 응답를 보려면 아래 명령을 사용합니다.

```bash
docker ps -a --filter label=com.docker.compose.project=vultr-auth
curl -fsS http://127.0.0.1:8080/token/public-key
```
