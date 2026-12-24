# 📑 API 명세

STACKTION 교재 판매 서비스 백엔드 API 명세

- Swagger UI: `http://localhost:8080/swagger-ui/index.html` 

---

## 공통 규칙

### 인증
- 로그인이 필요한 API(아래 표의 `로그인` 열이 O)는 요청 헤더에 토큰을 넣어요.
  ```
  Authorization: Bearer {accessToken}
  ```
- 토큰은 로그인 API의 응답(`accessToken`)으로 받아요.
- `/api/admin/**` 주소는 **관리자(ADMIN)** 계정만 쓸 수 있어요. 일반 회원이 요청하면 `403 FORBIDDEN`이에요.

### 응답 형식
모든 응답은 같은 모양이에요.

```json
// 성공
{ "success": true, "data": { ... }, "message": null }

// 실패
{ "success": false, "data": { "code": "BOOK_NOT_FOUND" }, "message": "교재를 찾을 수 없습니다." }
```

- 입력값 검증에 실패하면 `message`가 `필드명: 메시지` 형식. 예: `"addQuantity: 수량은 최소 1개 이상이어야 합니다."`
- 리뷰 삭제처럼 `204 No Content`인 API는 응답 본문 X
- 🚧 표시는 설계에 포함된 API로, 추후 제공 예정.

---

## 🔐 회원

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 회원가입 | POST | `/api/members/signup` | X | email, password, name | id, email, name, role | 400 INVALID_INPUT, 409 DUPLICATE_EMAIL | 진형민 |
| 로그인 | POST | `/api/members/login` | X | email, password | accessToken, tokenType | 400 INVALID_INPUT, 401 LOGIN_FAILED | 진형민 |
| 내 정보 조회 | GET | `/api/members/me` | O | 없음 | id, email, name, role | 401 UNAUTHORIZED, 404 MEMBER_NOT_FOUND | 진형민 |

## 📖 교재

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 교재 목록 조회 | GET | `/api/books` | X | keyword, category, page, size, sort | content, page, size, totalElements, totalPages, first, last | 400 INVALID_INPUT | 유하진 |
| 교재 상세 조회 | GET | `/api/books/{bookId}` | X | bookId | bookId, title, author, publisher, isbn, category, description, price, stockQuantity, imageUrl, status, createdAt, updatedAt | 400 INVALID_INPUT, 404 BOOK_NOT_FOUND | 유하진 |
| 교재 등록 | POST | `/api/admin/books` | O | title, author, publisher, isbn, category, description, price, stockQuantity, imageUrl, status | bookId | 400 INVALID_INPUT, 400 INVALID_STOCK_STATUS, 401 UNAUTHORIZED, 403 FORBIDDEN, 409 DUPLICATE_ISBN | 유하진 |
| 교재 수정 | PATCH | `/api/admin/books/{bookId}` | O | bookId, (바꿀 필드만 title, author, publisher, isbn, category, description, price, imageUrl) | bookId | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 BOOK_NOT_FOUND, 409 DUPLICATE_ISBN, 409 CONCURRENT_UPDATE | 유하진 |
| 판매 상태 변경 | PATCH | `/api/admin/books/{bookId}/status` | O | bookId, status | bookId, status | 400 INVALID_INPUT, 400 INVALID_STOCK_STATUS, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 BOOK_NOT_FOUND, 409 CONCURRENT_UPDATE | 유하진 |
| 재고 추가 | PATCH | `/api/admin/books/{bookId}/stock` | O | bookId, addQuantity (1 이상) | bookId, stockQuantity, status | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 BOOK_NOT_FOUND, 409 CONCURRENT_UPDATE | 구용진 |
| 재고 수정 | PUT | `/api/admin/books/{bookId}/stock` | O | bookId, stockQuantity (0 이상) | bookId, stockQuantity, status | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 BOOK_NOT_FOUND, 409 CONCURRENT_UPDATE | 구용진 |

## 🎓 과정

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 과정 목록 조회 | GET | `/api/courses` | X | 없음 | courseId, name, category, description, isActive | - | 유하진 |
| 🚧 과정 상세 조회 | GET | `/api/courses/{courseId}` | X | courseId | courseId, name, category, description, isActive | 400 INVALID_INPUT, 404 COURSE_NOT_FOUND | 유하진 |
| 과정별 교재 목록 | GET | `/api/courses/{courseId}/books` | X | courseId | bookId, title, author, publisher, category, price, stockQuantity, imageUrl, status, isRequired | 400 INVALID_INPUT, 404 COURSE_NOT_FOUND | 유하진 |
| 🚧 과정 등록 | POST | `/api/admin/courses` | O | name, category, description, isActive | courseId | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN | 유하진 |
| 🚧 과정 수정 | PATCH | `/api/admin/courses/{courseId}` | O | courseId, (바꿀 필드만 name, category, description, isActive) | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 COURSE_NOT_FOUND | 유하진 |
| 🚧 과정 비활성화 | DELETE | `/api/admin/courses/{courseId}` | O | courseId | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 COURSE_NOT_FOUND | 미정 |
| 🚧 과정에 교재 연결 | PUT | `/api/admin/courses/{courseId}/books/{bookId}` | O | courseId, bookId, isRequired | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 COURSE_NOT_FOUND, 404 BOOK_NOT_FOUND | 유하진 |
| 🚧 교재 연결 해제 | DELETE | `/api/admin/courses/{courseId}/books/{bookId}` | O | courseId, bookId | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 COURSE_NOT_FOUND, 404 BOOK_NOT_FOUND | 유하진 |

## 🛒 장바구니

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 장바구니 조회 | GET | `/api/cart-items` | O | 없음 | cartId, items[{cartItemId, bookId, bookTitle, imageUrl, price, quantity, totalPrice, available, statusMessage}], totalCartPrice, summary{itemCount, totalProductPrice, paymentPrice} | 401 UNAUTHORIZED | 박제민 |
| 금액 요약 | GET | `/api/cart-items/summary` | O | cartItemIds (쿼리 `?cartItemIds=1,2`, 없으면 0원) | itemCount, totalProductPrice, paymentPrice | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 CART_ITEM_NOT_FOUND | 박제민 |
| 상품 담기 | POST | `/api/cart-items` | O | bookId, quantity (1~10) | cartItemId (숫자 하나) | 400 INVALID_INPUT, 400 CART_QUANTITY_EXCEEDED, 401 UNAUTHORIZED, 404 MEMBER_NOT_FOUND, 404 BOOK_NOT_FOUND, 409 BOOK_NOT_ON_SALE, 409 OUT_OF_STOCK, 409 CONCURRENT_UPDATE | 박제민 |
| 수량 변경 | PATCH | `/api/cart-items/{cartItemId}` | O | cartItemId, quantity (1~10) | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 CART_ITEM_NOT_FOUND, 409 OUT_OF_STOCK, 409 BOOK_NOT_ON_SALE | 박제민 |
| 개별 삭제 | DELETE | `/api/cart-items/{cartItemId}` | O | cartItemId | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 CART_ITEM_NOT_FOUND | 박제민 |
| 선택 삭제 | DELETE | `/api/cart-items` | O | cartItemIds (쿼리 `?cartItemIds=1,2`) | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 CART_ITEM_NOT_FOUND | 박제민 |
| 품절·판매종료 삭제 | DELETE | `/api/cart-items/unavailable` | O | 없음 | 없음 (성공 메시지) | 401 UNAUTHORIZED | 박제민 |
| 교재 세트 담기 | POST | `/api/cart-items/courses/{courseId}` | O | courseId | addedBookIds, soldOutBookIds, alreadyInCartBookIds | 400 INVALID_INPUT, 401 UNAUTHORIZED, 404 COURSE_NOT_FOUND, 404 MEMBER_NOT_FOUND, 409 CONCURRENT_UPDATE | 구용진 |
| 체크아웃 | POST | `/api/cart-items/checkout` | O | cartItemIds (쿼리 `?cartItemIds=1,2`) | [{cartItemId, bookId, bookTitle, imageUrl, price, quantity, totalPrice, available, statusMessage}] (주문할 수 있는지 확인된 항목 목록) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 CART_ITEM_NOT_FOUND, 409 OUT_OF_STOCK, 409 BOOK_NOT_ON_SALE | 박제민 |
| 결제 완료 항목 삭제 | DELETE | `/api/cart-items/payment-complete` | O | bookIds (쿼리 `?bookIds=1,2`) | 없음 (성공 메시지) | 400 INVALID_INPUT, 401 UNAUTHORIZED | 박제민 |

## 📦 주문·결제

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 주문 생성 | POST | `/api/orders` | O | items[{bookId, quantity}] (같은 교재 합계 1~10) | orderId, status, totalPrice, items[{bookId, title, quantity, orderPrice}] | 400 INVALID_INPUT, 400 CART_QUANTITY_EXCEEDED, 401 UNAUTHORIZED, 404 MEMBER_NOT_FOUND, 404 BOOK_NOT_FOUND, 409 BOOK_NOT_ON_SALE, 409 OUT_OF_STOCK, 409 CONCURRENT_UPDATE | 진형민 |
| 주문 목록 조회 | GET | `/api/orders` | O | page, size | content[{orderId, status, totalPrice, createdAt}], page, size, totalElements, totalPages | 400 INVALID_INPUT, 401 UNAUTHORIZED | 유하진 |
| 주문 상세 조회 | GET | `/api/orders/{orderId}` | O | orderId | orderId, status, totalPrice, createdAt, items[{orderItemId, bookId, title, quantity, orderPrice}] | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 ORDER_NOT_FOUND | 유하진 |
| 주문 결제 | POST | `/api/orders/{orderId}/payment` | O | orderId, amount (1 이상, 주문 총 금액과 같아야 성공) | orderId, status, totalPrice, items[{bookId, title, quantity, orderPrice}] | 400 INVALID_INPUT, 401 UNAUTHORIZED, 402 PAYMENT_AMOUNT_MISMATCH, 403 FORBIDDEN, 404 ORDER_NOT_FOUND, 409 INVALID_ORDER_STATUS, 409 CONCURRENT_UPDATE | 박제민 |
| 주문 취소 | POST | `/api/orders/{orderId}/cancel` | O | orderId, reason (생략 가능, 200자 이하) | orderId, status, totalPrice, items[{bookId, title, quantity, orderPrice}] | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 ORDER_NOT_FOUND, 404 BOOK_NOT_FOUND, 409 INVALID_ORDER_STATUS, 409 CONCURRENT_UPDATE | 박제민 |
| 결제 기록 조회 | GET | `/api/orders/{orderId}/payment` | O | orderId | orderId, status, deliveryStatus, paidAmount, refundAmount, paidAt, cancelReason | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 ORDER_NOT_FOUND | 박제민 |
| 배송 시작 (관리자) | POST | `/api/admin/orders/{orderId}/delivery/start` | O | orderId | orderId, orderStatus, deliveryStatus, paidAt | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 ORDER_NOT_FOUND, 409 INVALID_ORDER_STATUS, 409 CONCURRENT_UPDATE | 박제민 |
| 배송 완료 (관리자) | POST | `/api/admin/orders/{orderId}/delivery/complete` | O | orderId | orderId, orderStatus, deliveryStatus, paidAt | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 ORDER_NOT_FOUND, 409 INVALID_ORDER_STATUS, 409 CONCURRENT_UPDATE | 박제민 |

- 주문 상태(`status`): `PENDING_PAYMENT`(결제대기) → `PAID`(결제완료), 취소하면 `CANCELLED`
- 배송 상태(`deliveryStatus`): `READY`(배송 대기) → `SHIPPING`(배송 중) → `DELIVERED`(배송 완료), 결제 전이면 `null`. 배송 중부터는 취소할 수 없어요.
- 결제대기 주문은 15분이 지나면 서버가 자동으로 취소해요. 이때 `cancelReason`은 `"결제 시간 초과로 자동 취소"`예요.
- `cancelReason`은 취소하지 않았거나 사유 없이 취소하면 `null`이에요.

## ⭐ 리뷰

| 기능&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Method | URL | 로그인&nbsp;&nbsp;&nbsp; | 보내는 값 | 돌려받는 값 | 에러 | 담당&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; |
| --- | --- | --- | :---: | --- | --- | --- | :---: |
| 교재별 리뷰 목록 | GET | `/api/books/{bookId}/reviews` | X | bookId, page, size | content, page, size, totalElements | 400 INVALID_INPUT, 404 BOOK_NOT_FOUND | 유하진 |
| 리뷰 상세 조회 | GET | `/api/reviews/{reviewId}` | X | reviewId | reviewId, bookId, authorName, rating, content, createdAt, updatedAt | 404 REVIEW_NOT_FOUND | 유하진 |
| 평균 별점·리뷰 수 | GET | `/api/books/{bookId}/ratings` | X | bookId | averageRating, reviewCount | 400 INVALID_INPUT, 404 BOOK_NOT_FOUND | 유하진 |
| 리뷰 작성 | POST | `/api/books/{bookId}/reviews` | O | bookId, orderItemId, rating, content | reviewId, bookId, rating, content, createdAt, updatedAt | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 403 PURCHASE_REQUIRED, 404 BOOK_NOT_FOUND, 409 DUPLICATE_REVIEW | 유하진 |
| 리뷰 수정 | PATCH | `/api/reviews/{reviewId}` | O | reviewId, rating, content | reviewId, bookId, rating, content, createdAt, updatedAt | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 REVIEW_NOT_FOUND | 유하진 |
| 리뷰 삭제 | DELETE | `/api/reviews/{reviewId}` | O | reviewId | 없음 (204 No Content) | 400 INVALID_INPUT, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 REVIEW_NOT_FOUND | 유하진 |
| 내 리뷰 목록 | GET | `/api/members/me/reviews` | O | page, size | content, page, size, totalElements | 400 INVALID_INPUT, 401 UNAUTHORIZED | 유하진 |


---


## 에러 코드

`global/exception/ErrorCode.java`

| HTTP | 코드 | 메시지 |
| :---: | --- | --- |
| 400 | INVALID_INPUT | 입력값이 올바르지 않습니다. |
| 400 | INVALID_STOCK_STATUS | 재고와 판매 상태가 일치하지 않습니다. |
| 400 | CART_QUANTITY_EXCEEDED | 교재당 최대 10권까지 담거나 주문할 수 있습니다. |
| 401 | UNAUTHORIZED | 로그인이 필요합니다. |
| 401 | LOGIN_FAILED | 이메일 또는 비밀번호가 올바르지 않습니다. |
| 402 | PAYMENT_FAILED | 결제에 실패했습니다. |
| 402 | PAYMENT_AMOUNT_MISMATCH | 결제 금액이 주문 금액과 일치하지 않습니다. |
| 403 | FORBIDDEN | 접근 권한이 없습니다. |
| 403 | PURCHASE_REQUIRED | 구입한 교재만 리뷰를 작성할 수 있습니다. |
| 404 | RESOURCE_NOT_FOUND | 존재하지 않는 URL입니다. |
| 404 | MEMBER_NOT_FOUND | 회원을 찾을 수 없습니다. |
| 404 | BOOK_NOT_FOUND | 교재를 찾을 수 없습니다. |
| 404 | COURSE_NOT_FOUND | 과정을 찾을 수 없습니다. |
| 404 | REVIEW_NOT_FOUND | 리뷰를 찾을 수 없습니다. |
| 404 | CART_ITEM_NOT_FOUND | 장바구니 상품을 찾을 수 없습니다. |
| 404 | ORDER_NOT_FOUND | 주문을 찾을 수 없습니다. |
| 405 | METHOD_NOT_ALLOWED | 지원하지 않는 HTTP Method입니다. |
| 406 | NOT_ACCEPTABLE | 요구하는 응답 형식을 처리할 수 없습니다. |
| 409 | CONCURRENT_UPDATE | 다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요. |
| 409 | DUPLICATE_EMAIL | 이미 사용 중인 이메일입니다. |
| 409 | DUPLICATE_ISBN | 이미 등록된 ISBN입니다. |
| 409 | DUPLICATE_REVIEW | 이미 리뷰를 작성한 주문 상품입니다. |
| 409 | BOOK_NOT_ON_SALE | 판매 중인 교재가 아닙니다. |
| 409 | OUT_OF_STOCK | 재고가 부족합니다. |
| 409 | INVALID_ORDER_STATUS | 현재 주문 상태에서는 처리할 수 없습니다. |
| 415 | UNSUPPORTED_MEDIA_TYPE | 지원하지 않는 요청 형식입니다. |
| 500 | INTERNAL_SERVER_ERROR | 서버 내부 오류가 발생했습니다. |
