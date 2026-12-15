# 🤝 3조 협업 가이드

처음 합류했다면 이 문서를 위에서부터 한 번 읽어 주세요. 우리 팀의 모든 약속이 여기 있어요.

---

## 1. 처음 시작하기

```bash
# 1) 저장소 받기
git clone https://github.com/kt-techup-back3/textbook-shop.git
cd textbook-shop

# 2) develop 브랜치로 이동
git checkout develop

# 3) 내 작업 브랜치 만들기
git checkout -b feature/cart-add
```

- Eclipse(eGovFrame)에서는 `File > Import > Git > Projects from Git > Clone URI`로 받아도 돼요.
- **인코딩은 UTF-8**로 통일해요: `Window > Preferences > General > Workspace > Text file encoding > UTF-8`
- DB 비밀번호는 `application-local.yml`에만 적어요. 이 파일은 `.gitignore`에 있어서 GitHub에 올라가지 않아요.

---

## 2. 브랜치 규칙

```
main        발표·제출용 최종본 (직접 push 금지)
 └ develop  팀 전체 코드가 모이는 곳 (직접 push 금지, PR로만)
    └ feature/기능명   각자 작업하는 곳
```

| 브랜치 이름 | 예시 |
| --- | --- |
| `feature/기능` | `feature/member-login`, `feature/cart-add`, `feature/order-cancel` |
| `fix/내용` | `fix/cart-quantity` |
| `docs/내용` | `docs/readme-erd` |

---

## 3. 커밋 메시지 규칙

`타입: 무엇을 했는지` 형식으로 한국어로 써요.

| 타입 | 언제 | 예시 |
| --- | --- | --- |
| `feat` | 새 기능 | `feat: 장바구니 담기 API 추가` |
| `fix` | 버그 수정 | `fix: 주문 취소 시 재고 복구 오류 수정` |
| `refactor` | 동작은 같고 코드만 정리 | `refactor: 주문 서비스 메서드 분리` |
| `docs` | 문서 | `docs: README에 ERD 추가` |
| `test` | 테스트 | `test: 재고 동시성 테스트 추가` |
| `chore` | 설정, 빌드 | `chore: Swagger 의존성 추가` |

---

## 4. PR 규칙

1. 기능 **하나**가 끝나면 바로 PR을 올려요. 며칠씩 모아두지 않아요.
2. PR은 `feature/...` → **`develop`** 으로 올려요. (main 아님!)
3. PR 양식을 채우고, **부팀장 또는 팀원 1명 이상**의 확인을 받은 뒤 합쳐요.
4. 합쳐진 브랜치는 지워도 돼요.

### 매일 작업 순서
```bash
git checkout develop
git pull origin develop          # 아침: 최신 코드 받기
git checkout feature/내브랜치
git merge develop                # 내 브랜치에 최신 코드 반영

# ... 작업 ...

git add .
git commit -m "feat: 무엇을 했는지"
git push origin feature/내브랜치   # 퇴근 전: 올리기
```

---

## 5. 코드 규칙

### 패키지 구조 (도메인별)
```
com.stacktion.textbook
 ├─ member   (controller / service / repository / dto / entity)
 ├─ book
 ├─ course
 ├─ cart
 ├─ order
 ├─ review
 └─ global   (response / exception / config / security)
```
- **자기 도메인 폴더만** 수정해요.
- `global`, `build.gradle`, `application.yml`처럼 **다 같이 쓰는 파일은 부팀장에게 요청**해요.

### 응답과 에러
- 모든 API는 `ApiResponse`로 감싸서 응답해요: `{ "success": true, "data": {...}, "message": null }`
- 에러는 `throw new CustomException(ErrorCode.XXX)`로 던져요. 새 에러 코드가 필요하면 부팀장에게 요청해요.

### 이름 짓기
| 대상 | 규칙 | 예시 |
| --- | --- | --- |
| 클래스 | PascalCase | `CartService`, `OrderCreateRequest` |
| 메서드·변수 | camelCase | `addToCart()`, `totalPrice` |
| API 주소 | 소문자, 복수형 명사, 하이픈 | `/api/cart-items`, `/api/orders/{orderId}/cancel` |
| DB 테이블·컬럼 | snake_case | `order_items`, `created_at` |

---

## 6. 🤖 AI 사용 규칙

AI(Claude, Gemini, ChatGPT 등)를 써도 좋아요. 대신 아래 두 가지를 꼭 지켜요.

1. **AI가 만든 코드도 반드시 PR로** 올리고 리뷰를 받아요.
2. **내가 올린 코드는 내가 설명할 수 있어야** 해요. 발표 질의응답에서 직접 설명해야 해요.

### AI에게 질문할 때 맨 앞에 붙여 넣을 팀 규칙
4명이 각자 AI를 써도 코드 모양이 같아지도록, 질문할 때마다 아래 글을 먼저 붙여 넣어요.

```text
[우리 팀 개발 규칙]
- Java 21, Spring Boot 4.1, Gradle, Spring Data JPA, MySQL, Spring Security + JWT, springdoc-openapi(Swagger)
- 패키지: com.stacktion.textbook.{도메인}.{controller|service|repository|dto|entity}
- 계층: Controller(요청·검증) → Service(로직·@Transactional) → Repository(JPA)
- Controller는 Entity를 직접 반환하지 않고 DTO를 반환한다
- 요청 DTO는 jakarta.validation(@NotBlank, @Min 등)으로 검증하고 Controller에서 @Valid를 쓴다
- 모든 응답은 global.response.ApiResponse<T>로 감싼다 (success, data, message)
- 예외는 global.exception.CustomException(ErrorCode)로 던지고 GlobalExceptionHandler가 처리한다
- Entity는 @Getter, @NoArgsConstructor(access = PROTECTED)를 쓰고 @Setter는 쓰지 않는다
- 연관관계는 기본 FetchType.LAZY
- 의존성 주입은 생성자 주입(@RequiredArgsConstructor)
- API 주소는 /api/복수형-명사 (예: /api/cart-items)
- 설명은 한국어로, 코드에는 짧은 한국어 주석
```
