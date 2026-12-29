# STACKTION 요구사항 명세서

> 작성: 진형민 · 2026-12-21 (수정 2026-12-29) · 기준: 계획서(12/7), 중간발표(12/16), 12/17·12/23 팀 회의, develop(12/24)

수강생이 과정별 교재를 한 번에 담고, 주문이 몰려도 재고가 정확한 교재 판매 백엔드의 요구사항이에요.

## 개요

수강생은 과정마다 필요한 교재를 하나씩 찾아야 하고, 운영자는 주문이 몰릴 때 재고가 맞지 않는 문제를 겪어요. STACKTION BOOKS는 교재를 '책 한 권'이 아니라 '과정' 단위로 찾고 주문하게 하고, 동시 주문에도 초과 판매가 없는 백엔드 API를 만들어요.

| 구분 | 내용 |
| --- | --- |
| 사용자 | 수강생(USER): 교재 조회, 장바구니, 주문·결제·취소, 리뷰 / 관리자(ADMIN): 교재 등록·수정, 판매 상태, 재고 관리 |
| 차별화 | 과정별 교재 세트 한 번에 담기, 과정별 필수 교재 표시, 구매자 전용 리뷰·별점 |
| 핵심 품질 목표 | 동시 주문에도 재고 초과 판매 0건, 주문·결제·취소 후 재고와 장바구니가 항상 맞음 |
| 범위 안 | 회원·인증, 교재·과정, 장바구니, 주문·재고, 모의 결제·취소, 배송 상태, 리뷰 |
| 범위 밖 | 실제 PG 결제 연동, 반품·부분 환불, 쿠폰·찜하기, Redis 캐싱, 교재 추천, 프런트 화면(시연용 화면만 있음) |
| 기준 자료 | 프로젝트 계획서(12/7), 중간 발표(12/16), 12/17·12/23 팀 회의, `docs/API.md`(12/23 develop) |

상태는 완료(develop 머지), 진행 중, 예정 세 가지로 적어요. 우선순위는 계획서의 MVP 분류를 따라요: 필수(과제 명세·MVP), 차별화(우리 팀 핵심 기능), 선택(여유 있을 때).

## 기능 요구사항

30개 중 29개 완료, 1개 예정(관리자 과정 관리)이에요. 배송 상태와 결제·환불 기록은 12/22에 완료했고, 결제대기 자동 취소는 12/23에 추가했어요.

| ID | 요구사항 | 우선순위 | 상태 | 담당 | 관련 API |
| --- | --- | --- | --- | --- | --- |
| FR-M01 | 이메일·비밀번호·이름으로 회원가입한다. 이메일은 중복될 수 없고, 비밀번호는 암호화해 저장한다 | 필수 | 완료 | 진형민 | `POST /api/members/signup` |
| FR-M02 | 로그인하면 JWT를 발급하고, 이후 요청은 토큰으로 회원을 확인한다 | 필수 | 완료 | 진형민 | `POST /api/members/login` |
| FR-M03 | 로그인한 회원은 내 정보를 조회한다 | 필수 | 완료 | 진형민 | `GET /api/members/me` |
| FR-M04 | 관리자 계정은 회원가입이 아니라 서버 설정으로만 만든다 | 필수 | 완료 | 진형민 | - |
| FR-B01 | 교재 목록을 검색·카테고리 필터·정렬·페이징으로 조회한다 | 필수 | 완료 | 유하진 | `GET /api/books` |
| FR-B02 | 교재 상세(가격, 재고, 판매 상태 등)를 조회한다 | 필수 | 완료 | 유하진 | `GET /api/books/{bookId}` |
| FR-B03 | 관리자는 교재를 등록·수정한다. ISBN은 중복될 수 없다 | 필수 | 완료 | 유하진 | `POST`, `PATCH /api/admin/books` |
| FR-B04 | 관리자는 판매 상태(판매중·품절·판매중지)를 바꾼다 | 필수 | 완료 | 유하진 | `PATCH /api/admin/books/{bookId}/status` |
| FR-B05 | 관리자는 재고를 추가·수정한다. 재고가 0이면 품절, 품절 교재에 재고가 생기면 판매중으로 자동 전환한다 | 필수 | 완료 | 구용진 | `PATCH`, `PUT /api/admin/books/{bookId}/stock` |
| FR-C01 | 활성화된 과정 목록을 조회한다 | 차별화 | 완료 | 유하진 | `GET /api/courses` |
| FR-C02 | 과정별 교재를 조회한다. 필수 교재를 먼저 보여주고 판매중지 교재는 뺀다 | 차별화 | 완료 | 유하진 | `GET /api/courses/{courseId}/books` |
| FR-C03 | 관리자는 과정을 등록·수정·비활성화하고 교재를 연결한다 | 선택 | 예정 | 유하진 | `/api/admin/courses/**` |
| FR-T01 | 교재를 장바구니에 담는다. 교재당 최대 10권 | 필수 | 완료 | 박제민 | `POST /api/cart-items` |
| FR-T02 | 장바구니를 조회하고, 선택 항목의 결제 예정 금액을 계산한다 | 필수 | 완료 | 박제민 | `GET /api/cart-items`, `GET .../summary` |
| FR-T03 | 수량을 바꾸고, 항목을 개별·선택·품절 일괄로 삭제한다 | 필수 | 완료 | 박제민 | `PATCH`, `DELETE /api/cart-items/**` |
| FR-T04 | 주문 전에 선택 항목이 지금도 살 수 있는지(판매중, 재고) 검증한다 | 필수 | 완료 | 박제민 | `POST /api/cart-items/checkout` |
| FR-T05 | 결제가 끝난 교재는 장바구니에서 뺀다 | 필수 | 완료 | 박제민 | 결제 API 안에서 처리 |
| FR-T06 | 과정의 교재 전체를 한 번의 요청으로 장바구니에 담는다. 품절·이미 담긴 교재는 건너뛴다 | 차별화 | 완료 | 구용진 | `POST /api/cart-items/courses/{courseId}` |
| FR-O01 | 주문을 만들면 재고를 함께 차감한다. 하나라도 실패하면 전체를 되돌린다. 교재당 최대 10권 | 필수 | 완료 | 진형민 | `POST /api/orders` |
| FR-O02 | 같은 교재에 주문이 동시에 몰려도 재고보다 많이 팔리지 않는다 | 필수 | 완료 | 진형민 | `POST /api/orders` |
| FR-O03 | 내 주문 목록(페이징)과 상세(주문 상품 ID 포함)를 조회한다 | 필수 | 완료 | 유하진 | `GET /api/orders`, `GET /api/orders/{orderId}` |
| FR-P01 | 모의 결제: 결제 금액이 주문 총액과 같으면 결제완료, 다르면 실패하고 결제대기를 유지한다 | 필수 | 완료 | 박제민 | `POST /api/orders/{orderId}/payment` |
| FR-P02 | 주문을 취소하면 재고를 복구한다. 결제완료 주문은 전액 환불하고 장바구니도 복구한다 | 필수 | 완료 | 박제민 | `POST /api/orders/{orderId}/cancel` |
| FR-P03 | 결제완료 후 배송 대기 → 배송 중 → 배송 완료로 상태를 바꾼다. 관리자만 바꿀 수 있다 | 필수 | 완료 | 박제민 | `POST /api/admin/orders/{orderId}/delivery/start`, `.../complete` |
| FR-P04 | 결제·환불 기록을 남기고 주문 내역에서 금액을 보여준다 | 필수 | 완료 | 박제민 | `GET /api/orders/{orderId}/payment` |
| FR-P05 | 주문하고 15분 안에 결제하지 않으면 자동으로 취소하고 재고를 되돌린다 | 선택 | 완료 | 진형민 (화면 문구: 박제민) | 서버가 1분마다 실행 |
| FR-R01 | 결제완료한 회원만 주문 상품당 1번 리뷰(별점 1\~5, 내용)를 쓴다. 판매중지된 교재에는 새 리뷰를 쓸 수 없다 | 차별화 | 완료 | 유하진 | `POST /api/books/{bookId}/reviews` |
| FR-R02 | 작성자는 리뷰를 수정·삭제한다. 관리자도 삭제할 수 있다 | 차별화 | 완료 | 유하진 | `PATCH`, `DELETE /api/reviews/{reviewId}` |
| FR-R03 | 교재별 리뷰 목록, 리뷰 상세, 평균 별점·리뷰 수를 보여준다. 취소된 주문의 리뷰는 빠진다 | 차별화 | 완료 | 유하진 | `GET /api/books/{bookId}/reviews`, `.../ratings`, `GET /api/reviews/{reviewId}` |
| FR-R04 | 내가 쓴 리뷰 목록을 조회한다 | 차별화 | 완료 | 유하진 | `GET /api/members/me/reviews` |

## 업무 규칙

아래 규칙은 모두 코드와 테스트에 반영돼 있어요. 주문 상태 흐름 그림은 유하진 님의 「주문 상태 전환 다이어그램」(12/18)을 따라요.

| ID | 규칙 | 어기면 |
| --- | --- | --- |
| BR-01 | 장바구니와 주문 모두 교재당 1\~10권. 같은 교재를 여러 줄로 보내도 합산해서 검사 | 400 CART\_QUANTITY\_EXCEEDED |
| BR-02 | 판매중인 교재만 담고 주문할 수 있음. 재고가 0이 되면 자동으로 품절 | 409 BOOK\_NOT\_ON\_SALE, 409 OUT\_OF\_STOCK |
| BR-03 | 배송비는 모두 무료. 결제 금액 = 주문 총액 = 상품 합계 | - |
| BR-04 | 결제 금액은 1원 이상이고 주문 총액과 같아야 함. 실패해도 결제대기로 남아 다시 결제할 수 있음 | 400 INVALID\_INPUT, 402 PAYMENT\_AMOUNT\_MISMATCH |
| BR-05 | 주문 상태는 결제대기 → 결제완료(또는 취소). 결제완료 주문의 배송 상태는 배송 대기 → 배송 중 → 배송 완료 순서로만 바뀜. 결제는 결제대기에서만 가능 | 409 INVALID\_ORDER\_STATUS |
| BR-06 | 취소는 결제대기·결제완료·배송 대기까지 가능, 배송 중부터 불가. 반품·부분 환불은 범위 밖 | 409 INVALID\_ORDER\_STATUS |
| BR-07 | 취소하면 재고를 복구. 결제완료 주문은 전액 환불하고 교재를 장바구니로 되돌림(판매 중이 아니거나 재고가 없는 교재는 제외. 같은 교재가 있으면 수량을 합산하되, 재고와 교재당 최대 10권 중 작은 값까지만 담음). 결제대기 취소는 장바구니를 바꾸지 않음 | 이미 취소된 주문은 409, 재고 추가 복구 없음 |
| BR-08 | 주문 생성, 결제, 취소는 각각 따로의 트랜잭션. 결제가 실패하면 클라이언트가 취소를 불러 재고를 되돌림 (ADR-002) | - |
| BR-09 | 리뷰는 결제완료한 주문 상품에 1번만. 판매중지 교재에는 새로 쓸 수 없음. 주문이 취소되면 리뷰는 남지만 공개 목록·공개 상세·평균 별점에서 빠지고, 내 리뷰 목록에서는 계속 볼 수 있음 | 403 PURCHASE\_REQUIRED, 409 DUPLICATE\_REVIEW, 판매중지 교재는 404 BOOK\_NOT\_FOUND, 취소된 주문의 공개 상세는 404 REVIEW\_NOT\_FOUND |
| BR-10 | 재고 락은 최대 3초까지만 기다림. 넘으면 "다시 시도해 주세요" 응답 (ADR-001) | 409 CONCURRENT\_UPDATE |
| BR-11 | 결제대기 주문은 15분이 지나면 자동 취소(확인 간격 1분, 실제로는 15\~16분 사이). 취소 사유는 "결제 시간 초과로 자동 취소". 결제와 동시에 겹치면 먼저 처리된 쪽만 성공 (ADR-002) | 취소된 뒤 결제하면 409 INVALID\_ORDER\_STATUS |

## 비기능 요구사항

가장 중요한 비기능 요구사항은 "동시 주문에도 초과 판매 0건"이고, 부하 테스트로 확인했어요.

| ID | 요구사항 | 기준 | 확인 결과 |
| --- | --- | --- | --- |
| NFR-01 동시성 | 같은 교재에 주문이 몰려도 재고를 넘어 팔지 않는다 | 초과 판매 0건 | 100·300·500명과 1,000\~10,000명 동시 주문 테스트 모두 0건 (비관적 락, ADR-001) |
| NFR-02 성능 | 몰리는 상황에서도 주문을 오래 잡아두지 않는다 | 재고 락 대기 최대 3초 | 부하 테스트(OrderLoadTest, 스레드 32개): 교재 1권당 초당 약 70\~85건 처리, 500명에서 처리 시간 최대 2.3초, 락 대기 실패 0건. 한계 테스트(OrderLimitTest, 3회): 1,000명은 매번 전원 성공, 5,000명은 3번 중 2번 전원 성공, 10,000명은 매번 일부가 DB 연결 대기(30초) 초과로 실패. k6 API 부하 테스트(3초 분산 접속, 시나리오별 5회): 5,000명까지 매번 전원 성공, 교재 1권당 초당 약 370건 처리, 5,000명에서 응답 95%가 약 9.8초 이내. 10,000명은 Tomcat 기본 연결 한도(8,192)로 일부 연결 거부, 12,000으로 올리면 전원 성공(1회). 모든 실행에서 초과 판매·락 대기 초과·서버 오류 0건. 세 테스트는 방법이 달라 숫자를 직접 비교하지 않음 (ADR-001) |
| NFR-03 데이터 정합성 | 주문·결제·취소가 중간에 실패해도 재고와 상태가 어긋나지 않는다 | 실패 시 전체 롤백, 중복 결제·취소 1번만 성공 | 같은 주문 10번 동시 결제·취소 → 1번만 성공, 결제와 자동 취소가 겹쳐도 하나만 성공 (ADR-002) |
| NFR-04 보안 | 비밀번호·서명키를 안전하게 다루고, 남의 자원에 접근할 수 없다 | BCrypt, JWT, 서명키는 코드 밖에, 본인 확인 403 | 「STACKTION 인증·권한 설계」 문서, 권한 테스트, JWT 위조·만료 테스트(모두 401) |
| NFR-05 오류 형식 | 모든 응답은 같은 모양이고, 실패는 상황에 맞는 HTTP 코드와 에러 코드를 준다 | `{ success, data, message }`, ErrorCode 27개 | Postman 공통 테스트가 모든 실패 응답의 모양을 검사 |
| NFR-06 API 문서 | API마다 요청·응답·에러 예시를 문서로 본다 | Swagger(springdoc) + `docs/API.md` | Swagger 공통 오류 구조 적용 (#60). 컨트롤러 12개 모두 설명을 인터페이스로 분리 완료 (#95) |
| NFR-07 테스트 | 기능·흐름을 자동 테스트로 검증한다 | PR마다 CI 테스트 통과 후 머지 | JUnit 단위·통합 테스트, 테스트 942개 통과(부하 테스트 제외, 12/29 develop 610b15f), JaCoCo 라인 커버리지 96.7%·분기 95%(12/24, develop 57879de), Postman E2E 95개를 CI에서 Newman으로 실행 |
| NFR-08 구조 | 팀원이 달라도 같은 구조(도메인형 패키지 + 3계층)를 지킨다 | 계층·도메인 의존 규칙 위반 0건 | ArchUnit 규칙 9개를 CI에서 검사 |

## 요구사항 추적

요구사항마다 어떤 테스트가 확인하는지 연결했어요. 테스트 이름은 `src/test` 기준(12/23)이에요.

| 요구사항 | 확인하는 테스트 |
| --- | --- |
| FR-M01\~M04, NFR-04 | `MemberServiceTest`, `MemberControllerTest`, `AdminAuthorizationTest`, `JwtForgeryTest`, `AdminAccountInitializerTest` |
| FR-B01\~B02 | `BookServiceTest`, `BookRepositoryTest`, `BookTest` |
| FR-B03\~B04 | `AdminBookServiceTest`, `AdminBookControllerTest`, `BookCreateRequestTest`, `BookUpdateRequestTest`, `BookStatusUpdateRequestTest` |
| FR-B05 | `AdminBookStockServiceTest`, `AdminBookStockControllerTest` |
| FR-C01\~C02 | `CourseServiceTest`, `CourseRepositoryTest`, `CourseBookRepositoryTest`, `CourseTest`, `CourseBookTest` |
| FR-T01\~T05, BR-01 | `CartServiceTest`, `CartConcurrencyTest`, `CartOrderFlowTest` |
| FR-T06 | `CourseBookCartServiceTest`, `CourseBookCartControllerTest`, `CourseBookCartResponseTest` |
| FR-O01, BR-01, BR-02 | `OrderServiceTest` (10권 제한, 합산, int 넘침 포함), `OrderRollbackTest` |
| FR-O02, NFR-01, NFR-02, BR-10 | `OrderConcurrencyTest`, `OrderLoadTest`·`OrderLimitTest`·`LockTimeoutTest`(로컬 실행, CI 제외), k6 `k6/order-load.js`(로컬 실행) |
| FR-O03 | `OrderQueryServiceTest`, `OrderQueryControllerTest`, `OrderQueryRepositoryTest` |
| FR-P01\~P04, BR-03\~BR-07, NFR-03 | `OrderPaymentServiceTest`, `OrderPaymentControllerTest`, `OrderPaymentConcurrencyTest`, `OrderTest`, `DeliveryCancelApiTest` |
| FR-P05, BR-11 | `OrderAutoCancelTest` |
| FR-R01\~R04, BR-09 | `ReviewIntegrationTest`, `ReviewServiceTest`, `ReviewControllerTest`, `ReviewRepositoryTest`, `ReviewTest`, `ReviewDtoTest` |
| NFR-05 | `GlobalExceptionHandlerTest`, Postman 컬렉션 공통 테스트 |
| NFR-08 | `ArchitectureTest` |
| 전체 흐름 (가입 → 장바구니 → 주문 → 결제 → 취소) | Postman E2E 컬렉션 `docs/postman` (95개 테스트) |

**남은 일**

- [x] FR-P03 배송 상태, FR-P04 결제·환불 기록 구현 후 상태와 관련 API·테스트 갱신
- [x] 주문 내역 화면에 "자동 취소" 문구 표시 (박제민)
- [x] k6 응답 시간·처리 속도를 반복 측정 후 NFR-02와 ADR-001에 추가 (구용진)
- [ ] 팀원별로 자기 담당 요구사항 줄 확인 (이 문서 PR 리뷰로 확인)
