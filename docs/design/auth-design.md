# STACKTION 인증·권한 설계

> 작성: 진형민 · 2026-12-21 (수정 2026-12-29) · 기준: develop 610b15f

로그인은 JWT, 비밀번호는 BCrypt로 저장하고, 역할은 USER와 ADMIN 두 가지예요. 관리자 API는 URL 단위로, 남의 주문·리뷰는 서비스에서 본인 확인으로 막아요.

## 한눈에 보기

```mermaid
flowchart TD
    A["요청<br/>Authorization: Bearer 토큰"] --> B["JwtAuthenticationFilter<br/>서명·만료가 맞으면 회원 ID·역할 등록"]
    B --> C{"1겹: URL 규칙<br/>(SecurityConfig)"}
    C -- "로그인 필요한데 인증 없음" --> E1["401 UNAUTHORIZED<br/>토큰 없음 · 위조 · 만료"]
    C -- "USER가 /api/admin/** 호출" --> E2["403 FORBIDDEN"]
    C -- "허용됨 (공개 조회는 토큰 없이도 통과)" --> D{"2겹: 서비스 본인 확인<br/>토큰의 회원 ID = 자원 주인?"}
    D -- "남의 주문·장바구니·리뷰" --> E3["403 FORBIDDEN"]
    D -- "내 것" --> OK["컨트롤러·서비스 처리<br/>200 · 201"]
```

토큰 검사기가 누구인지 확인하고, URL 규칙이 로그인·관리자 여부를, 서비스가 내 것인지를 확인해요. 세 곳 중 하나라도 막히면 401 또는 403이 나가요.

## 인증: 누구인지 확인하기

로그인하면 서버가 1시간짜리 JWT를 발급하고, 이후 요청은 이 토큰으로 누구인지 확인해요. 서버는 세션을 저장하지 않아요(STATELESS).

| 단계 | 하는 일 | 실패하면 |
| --- | --- | --- |
| 회원가입 `POST /api/members/signup` | 이메일 중복 확인 → 비밀번호를 BCrypt로 암호화해 저장. 역할은 항상 USER | 409 DUPLICATE\_EMAIL, 400 INVALID\_INPUT |
| 로그인 `POST /api/members/login` | 이메일로 회원 조회 → `passwordEncoder.matches`로 비밀번호 비교 → JWT 발급 | 401 LOGIN\_FAILED (이메일·비밀번호 어느 쪽이 틀렸는지 알려주지 않음) |
| 이후 모든 요청 | `JwtAuthenticationFilter`가 `Authorization: Bearer {토큰}` 헤더를 읽고, 서명·만료를 검사한 뒤 회원 ID와 역할을 Spring Security에 등록 | 토큰이 없거나 틀리면 인증 정보 없이 다음 단계로 → 로그인 필요한 API에서 401 |

**토큰에 담기는 것** (`JwtTokenProvider`)

| 항목 | 값 | 쓰이는 곳 |
| --- | --- | --- |
| subject | 회원 ID | 컨트롤러에서 `@AuthenticationPrincipal Long memberId`로 받음 |
| email | 이메일 | 참고용 |
| role | USER 또는 ADMIN | `ROLE_USER` / `ROLE_ADMIN` 권한으로 변환 |
| 만료 | 발급 후 1시간 (`jwt.expiration-ms`로 변경 가능) | 지나면 토큰 무효 → 401 |
| 서명 | HMAC-SHA, 서명키는 `jwt.secret` | 위조된 토큰 거부 |

비밀번호는 원문을 저장하지 않아요. BCrypt는 같은 비밀번호도 매번 다른 값으로 저장되고(salt), 계산이 일부러 느려서 DB가 유출돼도 원래 비밀번호를 알아내기 어려워요.

## 권한: 무엇을 할 수 있는지 정하기

권한은 두 겹으로 검사해요. 1겹은 URL 규칙(`SecurityConfig`)이 "로그인했는지, 관리자인지"를 보고, 2겹은 각 서비스가 "내 것인지"를 봐요.

**역할**

| 역할 | 만드는 방법 | 할 수 있는 것 |
| --- | --- | --- |
| 비로그인 | - | 교재·과정·리뷰 조회(GET), 회원가입, 로그인 |
| USER | 회원가입 API (항상 USER로 저장) | 장바구니, 주문·결제·취소, 리뷰 작성·수정·삭제, 내 정보·내 리뷰 조회 |
| ADMIN | 서버 시작 시 `AdminAccountInitializer`가 설정값으로 1개 생성. 회원가입으로는 만들 수 없음 | USER 기능 + `/api/admin/**` (교재 등록·수정·판매 상태·재고, 배송 상태) + 남의 리뷰 삭제 |

**1겹: URL 규칙** (위에서부터 먼저 맞는 규칙이 적용)

| URL | 규칙 |
| --- | --- |
| 정적 화면, Swagger, `/error` | 누구나 |
| `/api/members/signup`, `/api/members/login` | 누구나 |
| `GET /api/books/**`, `GET /api/courses/**`, `GET /api/reviews/**` | 누구나 (조회만. 같은 주소라도 POST·PATCH·DELETE는 로그인 필요) |
| `/api/admin/**` | ADMIN만 (`hasRole("ADMIN")`) |
| 그 밖의 모든 요청 | 로그인 필요 (`authenticated`) |

**2겹: 내 것인지 확인** (서비스에서 토큰의 회원 ID와 자원 주인을 비교)

| 자원 | 확인하는 곳 | 남의 것이면 |
| --- | --- | --- |
| 주문 상세 조회 | `OrderQueryService` | 403 FORBIDDEN |
| 주문 결제·취소 | `OrderPaymentService.findMyOrder` (주문 행을 잠그면서 확인) | 403 FORBIDDEN |
| 결제 기록 조회 | `OrderPaymentService` | 403 FORBIDDEN |
| 장바구니 항목 수정·삭제·금액 요약·체크아웃 | `CartService` | 403 FORBIDDEN |
| 리뷰 작성 | `ReviewService` (내가 산 주문 상품인지, 결제완료인지) | 403 FORBIDDEN, 403 PURCHASE\_REQUIRED |
| 리뷰 수정 | `ReviewService` (작성자 본인만) | 403 FORBIDDEN |
| 리뷰 삭제 | `ReviewService` (작성자 본인 또는 ADMIN) | 403 FORBIDDEN |

주문 목록, 장바구니 조회, 내 리뷰 목록은 처음부터 토큰의 회원 ID로만 조회해서, 남의 것이 섞일 수 없어요. 요청 본문이나 URL로 회원 ID를 받지 않는 것도 같은 이유예요.

## API별 권한 표

팀 전체 구현 API 37개 중 누구나 9개, 로그인 21개, 관리자 7개예요. 기준은 `docs/API.md`(12/24 develop)이고, 표에는 인증·권한 관련 오류만 적었어요.

| 영역 | API | 접근 | 권한 오류 | 담당 |
| --- | --- | --- | --- | --- |
| 회원 | `POST /api/members/signup` 회원가입 | 누구나 | - | 진형민 |
| 회원 | `POST /api/members/login` 로그인 | 누구나 | 401 LOGIN\_FAILED | 진형민 |
| 회원 | `GET /api/members/me` 내 정보 | 로그인 | 401 | 진형민 |
| 교재 | `GET /api/books` 목록, `GET /api/books/{id}` 상세 | 누구나 | - | 유하진 |
| 교재(관리자) | `POST /api/admin/books` 등록, `PATCH /api/admin/books/{id}` 수정, `PATCH .../status` 판매 상태 | 관리자 | 401, 403 | 유하진 |
| 재고(관리자) | `PATCH /api/admin/books/{id}/stock` 추가, `PUT .../stock` 수정 | 관리자 | 401, 403 | 구용진 |
| 과정 | `GET /api/courses` 목록, `GET /api/courses/{id}/books` 과정별 교재 | 누구나 | - | 유하진 |
| 장바구니 | `GET /api/cart-items` 조회, `POST` 담기, `DELETE /unavailable` 품절 삭제, `DELETE /payment-complete` 결제 항목 삭제 | 로그인 | 401 | 박제민 |
| 장바구니 | `GET /summary` 금액 요약, `PATCH /{id}` 수량, `DELETE /{id}` 개별, `DELETE` 선택, `POST /checkout` | 로그인 + 본인 항목 | 401, 403 | 박제민 |
| 장바구니 | `POST /api/cart-items/courses/{id}` 교재 세트 담기 | 로그인 | 401 | 구용진 |
| 주문 | `POST /api/orders` 주문 생성 | 로그인 | 401 | 진형민 |
| 주문 | `GET /api/orders` 목록 | 로그인 (내 주문만) | 401 | 유하진 |
| 주문 | `GET /api/orders/{id}` 상세 | 로그인 + 본인 주문 | 401, 403 | 유하진 |
| 주문 | `POST /api/orders/{id}/payment` 결제, `POST .../cancel` 취소, `GET .../payment` 결제 기록 | 로그인 + 본인 주문 | 401, 403 | 박제민 |
| 배송(관리자) | `POST /api/admin/orders/{id}/delivery/start` 배송 시작, `POST .../complete` 배송 완료 | 관리자 | 401, 403 | 박제민 |
| 리뷰 | `GET /api/books/{id}/reviews` 목록, `GET /api/reviews/{id}` 상세, `GET /api/books/{id}/ratings` 별점 | 누구나 | - | 유하진 |
| 리뷰 | `POST /api/books/{id}/reviews` 작성 | 로그인 + 구매한 본인 | 401, 403, 403 PURCHASE\_REQUIRED | 유하진 |
| 리뷰 | `PATCH /api/reviews/{id}` 수정 | 로그인 + 작성자 | 401, 403 | 유하진 |
| 리뷰 | `DELETE /api/reviews/{id}` 삭제 | 로그인 + 작성자 또는 관리자 | 401, 403 | 유하진 |
| 리뷰 | `GET /api/members/me/reviews` 내 리뷰 | 로그인 (내 리뷰만) | 401 | 유하진 |

관리자 과정 관리 API(등록·수정·비활성화·교재 연결)는 아직 구현 전이에요. `/api/admin/**` 아래에 만들면 추가 설정 없이 관리자 전용이 돼요.

## 오류 응답: 401과 403

로그인 문제는 401, 로그인은 했지만 허락되지 않은 요청은 403이에요. 모든 오류는 팀 공통 모양 `{ success: false, data: { code }, message }`로 나가요.

| 상황 | 누가 막나 | 응답 |
| --- | --- | --- |
| 토큰 없음, 만료, 위조 | `SecurityConfig`의 authenticationEntryPoint | 401 UNAUTHORIZED "로그인이 필요합니다." |
| 이메일·비밀번호 틀림 | `MemberService.login` | 401 LOGIN\_FAILED "이메일 또는 비밀번호가 올바르지 않습니다." |
| USER가 `/api/admin/**` 호출 | `SecurityConfig`의 accessDeniedHandler | 403 FORBIDDEN "접근 권한이 없습니다." |
| 남의 주문·장바구니·리뷰 | 각 서비스의 본인 확인 | 403 FORBIDDEN |
| 사지 않은 교재에 리뷰 | `ReviewService` | 403 PURCHASE\_REQUIRED |

```json
{
  "success": false,
  "data": { "code": "UNAUTHORIZED" },
  "message": "로그인이 필요합니다."
}
```

Spring Security가 막는 401·403은 컨트롤러에 닿기 전에 나가서 `GlobalExceptionHandler`를 거치지 않아요. 그래서 `SecurityConfig.writeError`가 같은 모양의 JSON을 직접 써서, 프런트와 Postman이 오류를 한 가지 방식으로 읽을 수 있어요.

## 보안 설정과 결정

비밀값은 코드와 GitHub에 두지 않고, 서버가 세션을 저장하지 않는 구조를 골랐어요.

| 결정 | 이유 |
| --- | --- |
| JWT + STATELESS (세션 없음) | 서버가 로그인 상태를 기억하지 않아도 되고, 프런트·Postman·테스트에서 헤더 하나로 같은 방식으로 인증할 수 있어요 |
| CSRF·httpBasic·formLogin 끔 | 쿠키가 아니라 Authorization 헤더로 토큰을 보내서 CSRF 공격 대상이 아니고, 로그인은 JSON API로만 받아요 |
| BCrypt로 비밀번호 저장 | Spring Security 기본 제공, salt가 자동으로 붙고 일부러 느려서 무차별 대입에 강해요 |
| 서명키 `jwt.secret` 필수, 기본값 없음 (#45) | 예전에는 코드에 기본 서명키가 있어 누구나 토큰을 위조할 수 있었어요. 지금은 각자 `application-local.yml`(Git 제외)에 넣고, 없으면 서버가 켜지지 않아요. 테스트·CI는 전용 키를 따로 써요 |
| 관리자 계정은 서버 시작 시 1개만 생성 | 회원가입으로는 항상 USER만 만들어져서, 누가 스스로 관리자가 될 수 없어요. 비밀번호는 `app.admin.password`에서 읽고, 없으면 만들지 않아요 |
| 로그인 실패 메시지를 하나로 통일 | 이메일이 틀렸는지 비밀번호가 틀렸는지 알려주면, 가입된 이메일을 알아내는 데 쓰일 수 있어요 |
| 회원 ID는 토큰에서만 꺼냄 | 요청 본문이나 URL로 회원 ID를 받으면 남의 ID를 넣는 공격이 가능해요 |

**한계 (이번 범위에서 하지 않은 것)**

- Refresh 토큰이 없어서 1시간이 지나면 다시 로그인해야 해요.
- 로그아웃 시 토큰을 무효화하는 목록(블랙리스트)이 없어서, 발급된 토큰은 만료 전까지 유효해요.
- 역할이 토큰 안에 들어 있어서, 역할을 바꾸면 다시 로그인해야 반영돼요.

## 테스트로 확인한 것

인증·권한 규칙은 아래 테스트가 CI에서 매번 확인해요.

| 테스트 | 확인하는 것 |
| --- | --- |
| `AdminAuthorizationTest` | 관리자 API: 토큰 없음 401, USER 403, ADMIN 200 |
| `JwtForgeryTest` | 권한 변경, 회원 번호 변경, 다른 키, 서명 삭제, none, 만료 토큰 6가지 모두 401 |
| `MemberServiceTest` | 비밀번호가 암호화되어 저장되고 역할은 USER, 가입 안 된 이메일·틀린 비밀번호는 LOGIN\_FAILED 401 + 토큰 발급 안 함 |
| `MemberControllerTest` | 토큰 없음·잘못된 토큰 401, 회원가입 → 로그인 → 받은 토큰으로 내 정보 조회 200 |
| `AdminBookControllerTest`, `AdminBookStockControllerTest` | 교재·재고 관리자 API의 401·403 |
| `OrderQueryServiceTest`, `OrderQueryControllerTest`, `OrderPaymentServiceTest` | 남의 주문 조회·결제·취소 403 |
| `CartServiceTest` | 남의 장바구니 항목 403 |
| `ReviewServiceTest`, `ReviewControllerTest` | 남의 리뷰 수정·삭제 403, 사지 않은 교재 리뷰 403 PURCHASE\_REQUIRED |
| Postman 컬렉션 (`docs/postman`) | 토큰 없이 내 정보·주문 요청 401, 모든 실패 응답의 오류 모양 |
