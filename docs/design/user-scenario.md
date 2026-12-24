# STACKTION BOOKS 사용자 시나리오

| 항목 | 내용 |
|---|---|
| 프로젝트 | 수강생용 교재 판매 서비스 백엔드 API |
| 작성자 | 유하진 |
| 작성일 | 2026.12.18 |
| 수정일 | 2026.12.24 |
| 버전 | v1.5 |
| 문서 상태 | 최종 제출용 (회귀 검증 완료) |

## 1. 목적

수강생이 교육 과정에 필요한 교재를 조회하고 장바구니에 담은 후 주문, 결제 및 배송 상태 확인까지 진행하는 사용자 흐름을 정의한다.

구매 이후 리뷰 작성 및 별점 조회 흐름을 포함하며, 기능별 API의 연계 관계를 명확히 하여 통합 테스트 및 최종 시연의 기준으로 활용한다.

12/18 확정 정책 및 PR #54·#55·#58에 이어 12/22 병합된 PR #73의 배송·결제 정보 조회 구현을 반영한다. 12/23 최신 소스를 정적 대조했으며 추가 API 검증 근거는 8장에 기록한다. 12/23 병합된 PR #77의 자동 취소 구현을 12/24 소스로 추가 대조했다. PR #81·#83·#85의 장바구니 동시성, 취소 사유 및 결제 재시도 구현을 추가 반영한다. 12/24 병합된 PR #87(57879de)의 교재 세트 담기 충돌 처리 및 Swagger 명세를 소스와 테스트 코드 기준으로 추가 반영한다.

## 2. 사용자 및 사전 조건

| 구분 | 내용 |
|---|---|
| 주요 사용자 | 교육 과정 수강생 |
| 인증 방식 | JWT 기반 회원 인증 |
| 사전 조건 | 활성 교육 과정 및 구매 가능한 교재 존재 |
| 결제 방식 | 모의 결제(Mock Payment) |
| 배송비 정책 | 무료 고정 |
| 구매 수량 | 장바구니 교재당 최대 10권 적용(#49); 주문 생성 시 동일 교재 합산 최대 10권 적용(#55) |
| 자동 취소 | 기본 15분 경과 결제대기 주문, 이전 실행 종료 후 기본 60초 간격으로 확인 |
| 제외 범위 | 반품·부분 환불 |

## 3. 정상 구매 시나리오

| 단계 | 사용자 행동 | 시스템 처리 | 검증 포인트 |
|---|---|---|---|
| 1 | 회원가입 및 로그인 | 회원 등록 및 인증, JWT 발급 | 회원가입 201, 로그인 200 |
| 2 | 교육 과정 선택 | 활성 과정 및 연결 교재 조회 | 판매 중지 교재 제외, 필수 교재 우선 표시 |
| 3 | 교재 검색 및 상세 확인 | 검색·필터·정렬·페이징 및 상세 정보 제공 | 조회 조건에 부합하는 교재 반환 |
| 4 | 장바구니에 교재 담기 | 회원별 장바구니 항목 등록, 기존 항목 잠금 후 수량 증가 | 교재 및 수량 반영 |
| 4-A | 과정별 교재 세트 담기(선택) | 구매 가능한 과정 교재 일괄 등록 | 품절·판매 중지·기등록 교재 제외 |
| 5 | 구매 수량 및 상품 선택 | 수량 변경 및 결제 예정 금액 계산 | 선택 상품의 합계 일치 |
| 6 | 주문 진행 | 선택 상품 검증 및 체크아웃 데이터 제공 | 구매 가능 여부 확인 |
| 6-A | 바로 구매(대체 경로) | 4~6단계를 생략하고 교재·수량을 선택하여 주문 생성 요청 | 동일 교재 합산 최대 10권 제한 |
| 7 | 주문 생성(공통) | 동일 교재 수량 합산, 재고 차감 및 결제대기 주문 생성 (합산 10권 제한) | 201 응답, 재고 차감, PENDING_PAYMENT |
| 8 | 모의 결제 요청 | 주문 총액 검증, 상태 전환 및 구매 교재의 장바구니 제거 | PAID + READY, 결제 금액 일치, paidAt 기록 |
| 8-A | 주문 내역에서 결제대기 주문 결제(대체 경로) | 기존 결제 API에 주문 총액 전달, 처리 중 버튼 비활성화 | 성공 또는 서버 오류 응답 후 목록 갱신, 통신 예외 시 버튼 재활성화 |
| 9 | 주문 내역 확인 | 본인 주문 목록 및 상세 정보 제공 | 주문 상태·금액·orderItemId 확인 |
| 10 | 결제·배송 정보 확인 | 본인 주문의 결제·환불 금액, 결제 일시, 취소 사유 및 배송 상태 조회 | PAID 유지, READY → SHIPPING → DELIVERED |
| 10-A | 관리자 배송 처리 | 배송 시작 및 완료 요청으로 배송 상태 변경 | PAID + READY에서 시작, PAID + SHIPPING에서 완료 |

### 3.1 구매 이후 리뷰 이용 시나리오

리뷰 작성은 배송 상태 확인과 별도로 진행되는 구매 후속 기능이다.

| 단계 | 사용자 행동 | 시스템 처리 | 검증 포인트 |
|---|---|---|---|
| R-01 | 본인 주문 상세 조회 | 주문 상품별 orderItemId 반환 | 주문 상품 식별 가능 |
| R-02 | 구매한 교재의 리뷰 작성 | 구매 자격·교재 일치 여부·중복 작성 여부 검증 | 유효한 구매 건의 리뷰 등록 |
| R-03 | 교재 리뷰 목록 조회 | 공개 조건을 충족하는 리뷰 반환 | 등록 리뷰 조회 |
| R-04 | 교재 별점 조회 | 공개 리뷰의 평균 별점 및 리뷰 수 집계 | 집계 결과 일치 |

리뷰 작성 자격은 결제완료(PAID) 상태를 기준으로 판단한다. 배송 상태는 별도 필드이므로 READY·SHIPPING·DELIVERED 모두 기존 구매 자격을 유지한다. 취소 주문과 판매 중지 교재의 기존 리뷰는 공개 조회·별점 집계에서 제외되며 본인 리뷰 목록에는 보존된다.

### 3.2 결제대기 자동 취소 시나리오

자동 취소는 기본 활성화되며 주문 생성 시각이 현재 시각에서 15분을 뺀 기준 시각보다 이전인 결제대기 주문을 대상으로 한다. 최초 실행 지연 및 이전 실행 종료 후 대기 간격은 기본 60초(fixed delay)다. 대상 ID를 조회한 후 주문별 트랜잭션에서 주문 행을 잠그고 상태와 생성 시각을 재검증한다. 기존 취소 로직으로 재고를 복구하고 취소 사유를 "결제 시간 초과로 자동 취소"로 저장한다. 장바구니는 변경하지 않으며 환불은 발생하지 않는다. 개별 처리 실패 시 로그를 남기고 다음 주문을 처리하며, 여전히 대상인 주문은 다음 실행에서 재시도한다. 결제 요청 자체에는 경과 시간 검사가 없으므로 자동 취소 전에 결제가 성공할 수 있다. 정확한 취소 시각이나 최대 16분 이내 처리를 보장하지 않는다. 주문 내역 화면은 결제대기 주문에 15분 자동 취소 안내를 표시하고, 취소 주문의 cancelReason이 존재하면 해당 사유를 표시한다. 자동 취소 후 결제를 요청하면 서버 오류 안내와 함께 목록을 갱신한다.

## 4. 단계별 연계 API

| 기능 | Method | Endpoint |
|---|---|---|
| 회원가입 | POST | /api/members/signup |
| 로그인 | POST | /api/members/login |
| 과정 조회 | GET | /api/courses |
| 과정별 교재 조회 | GET | /api/courses/{courseId}/books |
| 교재 목록 조회 | GET | /api/books |
| 교재 상세 조회 | GET | /api/books/{bookId} |
| 장바구니 담기 | POST | /api/cart-items |
| 과정 교재 세트 담기 | POST | /api/cart-items/courses/{courseId} |
| 장바구니 조회 | GET | /api/cart-items |
| 수량 변경 | PATCH | /api/cart-items/{cartItemId} |
| 금액 확인 | GET | /api/cart-items/summary |
| 구매 전 검증 | POST | /api/cart-items/checkout |
| 주문 생성(장바구니·바로 구매) | POST | /api/orders |
| 모의 결제 | POST | /api/orders/{orderId}/payment |
| 주문 목록 조회 | GET | /api/orders |
| 주문 상세 조회 | GET | /api/orders/{orderId} |
| 주문 취소 | POST | /api/orders/{orderId}/cancel |
| 리뷰 작성 | POST | /api/books/{bookId}/reviews |
| 리뷰 목록 조회 | GET | /api/books/{bookId}/reviews |
| 본인 리뷰 목록 조회 | GET | /api/members/me/reviews |
| 별점 조회 | GET | /api/books/{bookId}/ratings |
| 결제·환불 정보 조회 | GET | /api/orders/{orderId}/payment |
| 배송 시작(관리자) | POST | /api/admin/orders/{orderId}/delivery/start |
| 배송 완료(관리자) | POST | /api/admin/orders/{orderId}/delivery/complete |

자동 취소는 서버 내부 스케줄러로 실행되며 별도 사용자 요청 API는 없다.

## 5. 예외 및 대체 시나리오

| ID | 상황 | HTTP 상태 | 오류 코드 및 기대 처리 결과 |
|---|---|---|---|
| EX-01 | 인증 없이 주문 요청 | 401 | UNAUTHORIZED |
| EX-02 | 존재하지 않거나 판매 중지된 교재 상세 조회 / 존재하지 않는 교재 주문 | 404 | BOOK_NOT_FOUND |
| EX-03 | 판매 중지 교재 주문 / 재고 부족(품절 포함) 주문 | 409 | 판매 중지: BOOK_NOT_ON_SALE / 재고 부족: OUT_OF_STOCK |
| EX-04 | 주문 총액과 다른 금액으로 결제 요청 | 402 | PAYMENT_AMOUNT_MISMATCH, 결제대기 상태 유지 |
| EX-04-A | 결제 금액 누락·0원·음수 | 400 | INVALID_INPUT |
| EX-05 | 결제대기가 아닌 주문의 결제 요청(결제완료·취소) | 409 | INVALID_ORDER_STATUS |
| EX-06 | 다른 회원의 주문 상세 조회 | 403 | FORBIDDEN |
| EX-07 | 존재하지 않는 주문 상세 조회 | 404 | ORDER_NOT_FOUND |
| EX-08 | 결제대기 주문 취소 | 200 | CANCELLED 상태 전환 및 재고 복구 |
| EX-09 | 결제완료·배송 대기 주문 취소 | 200 | CANCELLED + READY(5장 하단 상태 해석 기준 참조), 재고 복구, 전액 모의 환불 및 조건부 장바구니 복원 |
| EX-10 | 이미 취소된 주문의 재취소 요청 | 409 | INVALID_ORDER_STATUS |
| EX-11 | 배송 중·배송 완료 주문 취소 요청 | 409 | INVALID_ORDER_STATUS, 재고·결제·배송 상태 유지 |
| EX-12 | 주문 상품이 없거나 주문이 PAID 상태가 아닌 경우 | 403 | PURCHASE_REQUIRED (타인 주문 상품은 FORBIDDEN) |
| EX-13 | 동일 주문 상품에 대한 중복 리뷰 작성 | 409 | DUPLICATE_REVIEW |
| EX-14 | 리뷰 작성 후 해당 주문 취소 | 200(취소 요청) | 기존 리뷰 및 본인 리뷰 목록 보존, 공개 목록·상세·별점 집계에서 제외 |
| EX-15 | 주문 생성 시 동일 교재 합산 10권 초과 (바로 구매 포함) | 400 | CART_QUANTITY_EXCEEDED; 단일 항목 및 합산 수량 검증(예: 6+5권), 주문 거부 (#55 구현 확인) |
| EX-16 | 배송 시작·완료 조건 불충족 | 409 | INVALID_ORDER_STATUS, 상태 유지 |
| EX-17 | 일반 회원의 관리자 배송 요청 | 403 | FORBIDDEN |
| EX-18 | 타인 주문 결제 정보 조회 | 403 | FORBIDDEN |
| EX-19 | 미존재 주문 결제 정보 조회 또는 배송 변경 | 404 | ORDER_NOT_FOUND |
| EX-20 | 개별 교재 또는 과정별 교재 세트 담기 중 장바구니 최초 생성·동일 교재 최초 등록 시 저장 충돌(유니크 제약 등 무결성 제약 위반) | 409 | CONCURRENT_UPDATE, 재시도 안내 |
| EX-21 | 기준 시간을 초과한 결제대기 주문의 자동 취소 성공 | 해당 없음 | CANCELLED / null, 재고 복구, 취소 사유 저장, 장바구니 유지 |
| EX-22 | 자동 취소가 완료되어 CANCELLED로 전환된 이후의 결제 요청 | 409 | INVALID_ORDER_STATUS |
| EX-23 | 결제와 자동 취소 경합 | 해당 없음(내부 처리) | 결제가 먼저 성공하면 자동 취소 건너뜀, 자동 취소가 먼저 성공하면 결제 409. 락 충돌 등 예외 발생 시 실제 HTTP 오류 응답은 별도 확인 |
| EX-24 | 결제 후 취소 중 장바구니 생성·항목 등록 충돌 | 409 | CONCURRENT_UPDATE, 취소 트랜잭션 전체 롤백 및 재시도 안내 (구현 기준 기대 결과, 직접 미검증) |

공개 교재 상세 조회에서는 판매 중지 교재를 제외하여 404 BOOK_NOT_FOUND를 반환한다. 주문 생성에서는 존재 여부 확인 후 판매 상태를 검증하므로 판매 중지 교재는 409 BOOK_NOT_ON_SALE을 반환한다.

결제완료 주문 취소 시 기존 장바구니 수량과 취소 수량을 합산하되 최종 수량은 재고와 10권 중 작은 값 이하로 제한한다. 기존 항목이 없으면 취소 수량에 같은 상한을 적용한다. 교재가 없거나 판매 중이 아니거나 재고가 0이면 복구 대상에서 제외한다. 결제대기 취소는 장바구니를 변경하지 않는다. 배송 대기 취소에도 동일한 복원 조건이 적용된다. 기존 장바구니 항목은 비관적 락으로 조회한 후 수량을 변경한다. 장바구니 또는 신규 항목 저장 중 DataIntegrityViolationException이 발생하면 CONCURRENT_UPDATE로 변환하며, 취소와 재고 복구도 동일 트랜잭션에서 롤백되는 것이 기대 처리다.

리뷰 작성 시 URL 교재와 주문 상품 교재가 다르면 400 INVALID_INPUT, 타인 주문 상품은 403 FORBIDDEN, 판매 중지 교재는 404 BOOK_NOT_FOUND를 반환한다. 주문 상품이 존재하지 않는 경우에도 기존 ReviewService의 findDetailById 조회 실패 분기에 따라 403 PURCHASE_REQUIRED를 반환한다. 위 조건은 12/23 확인한 ReviewService 기준으로 배송 상태 추가 후에도 유지된다.

CART_QUANTITY_EXCEEDED는 장바구니와 주문 생성에서 공용으로 사용하는 코드다. DTO 검증에서 먼저 차단되는 요청의 응답은 별도 확인한다. 품절 교재는 장바구니 담기에서 BOOK_NOT_ON_SALE, 주문 생성에서 OUT_OF_STOCK으로 처리된다.

결제 정보 조회는 orderId, status, deliveryStatus, paidAmount, refundAmount, paidAt, cancelReason을 반환한다. cancelReason은 미취소 또는 사유 없는 취소 시 null이며 자동 취소 시 "결제 시간 초과로 자동 취소"이다. 결제 금액은 paidAt이 존재하면 주문 총액, 아니면 0원이며, 환불 금액은 결제 후 취소된 주문에 한해 주문 총액으로 계산한다. 별도 환불 일시는 반환하지 않는다. 결제 전 취소는 배송 상태 null, 결제 후 취소는 READY가 유지되므로 주문 상태 CANCELLED를 우선 해석한다. 결제·취소·배송 변경은 동일 주문 비관적 락 조회를 사용한다.

## 6. 데이터 정합성 검증 기준

아래 수치는 검증 시나리오를 설명하기 위한 예시이며 실제 테스트 실행 결과가 아니다. 자동 취소 및 결제·자동 취소 경합 행은 OrderAutoCancelTest의 테스트 조건을 참고한 예시이며, 실제 검증 결과는 8장에 별도로 기록한다.

| 검증 항목 | 예시 조건 | 기대 결과 |
|---|---|---|
| 주문 생성 | 초기 재고 25권, 주문 수량 2권 | 재고 23권, PENDING_PAYMENT |
| 정상 결제 | 주문 총액 64,000원, 결제 요청 64,000원 | PAID + READY, 재고 23권 유지 |
| 결제 금액 불일치 | 주문 총액 64,000원, 결제 요청 63,000원 | 402 PAYMENT_AMOUNT_MISMATCH, PENDING_PAYMENT 유지 |
| 주문 취소 | 재고 23권, 취소 수량 2권 | 재고 25권 복구, CANCELLED |
| 중복 취소 | 취소 완료 주문 재취소 | 409 INVALID_ORDER_STATUS, 재고 25권 유지 |
| 중복 리뷰 | 동일 orderItemId로 리뷰 재등록 | 409 DUPLICATE_REVIEW |
| 별점 집계 | 유효 리뷰 별점 3점·5점 | 평균 4.0점, 리뷰 수 2건 |
| 취소 후 별점 집계 | 5점 리뷰의 주문 취소 | 평균 3.0점, 공개 리뷰 수 1건 |
| 배송 시작·완료 | PAID + READY → SHIPPING → DELIVERED | 주문 상태 PAID 유지 |
| 결제 후 취소 정보 | 총액 64,000원, PAID + READY 취소 | CANCELLED + READY, 결제·환불 금액 각 64,000원 |
| 배송 시작 후 취소 | PAID + SHIPPING | 409, 재고 및 상태 유지 |
| 배송 시작과 취소 동시 요청(이번 문서 갱신에서 미실행) | 동일 PAID + READY 주문 | 먼저 성공한 전환만 허용, 후속 상태 검사 실패 409 INVALID_ORDER_STATUS 또는 락 충돌 409 CONCURRENT_UPDATE |
| 자동 취소 | 초기 재고 10권, 3권 주문 후 기준 초과 | 재고 10권, CANCELLED, 취소 사유 저장 |
| 결제·자동 취소 경합 | 초기 재고 10권, 3권 주문한 동일 결제대기 주문 | 결제 성공 시 재고 7권, 자동 취소 성공 시 10권 |
| 장바구니 동시 담기 | 기존 1권에 1권씩 9건 동시 요청, 재고 충분 | 9건 성공, 최종 10권 |
| 최초 담기 경합 | 장바구니 없는 회원의 동일 교재 1권씩 10건 요청 | 성공 또는 CONCURRENT_UPDATE, 항목 1건 및 최종 수량 = 성공 건수 |
| 교재 세트 최초 담기 경합 | 동일 회원의 장바구니 최초 생성 또는 동일 교재 최초 등록 중 무결성 제약 위반 | 409 CONCURRENT_UPDATE, 해당 요청의 전체 변경 롤백(구현 기준 기대 결과, 직접 미검증) |
| 취소 복원 충돌 | PAID + READY 주문 취소 중 신규 장바구니 항목 저장 충돌 | 409, 주문 상태·재고·환불 정보 및 장바구니 변경 롤백(기대 결과) |

## 7. 정상 처리 완료 조건

- 과정별 교재 조회 및 일반 교재 조회가 정상적으로 수행된다.
- 개별 교재 및 과정별 교재 세트를 장바구니에 등록할 수 있다.
- 주문 생성 시 구매 수량만큼 재고가 차감된다.
- 주문은 결제대기 상태로 생성된다.
- 모의 결제 성공 시 결제완료 상태로 전환된다.
- 결제 완료된 교재는 장바구니에서 제거된다.
- 회원은 본인의 주문 목록과 상세 정보를 조회할 수 있다.
- 구매 자격을 충족하는 회원은 리뷰를 작성할 수 있다.
- 공개 리뷰 목록과 별점 집계 결과가 일치한다.
- 배송 대기·배송 중·배송 완료 상태를 확인할 수 있다.
- 결제 정보 조회 API로 결제·환불 금액, 결제 일시 및 취소 사유를 제공한다.
- 주문 내역에서 결제대기 주문을 결제할 수 있고, 취소 사유가 존재하면 표시한다.
- 동시 담기 성공 요청의 수량이 유실되지 않으며, 취소 복원 충돌 시 취소 트랜잭션 전체 롤백을 기대한다(직접 미검증).
- 배송 대기까지 취소 가능하며 결제된 주문은 전액 환불한다. 배송 중·배송 완료는 취소 불가(409 INVALID_ORDER_STATUS).
- 주문 생성 시 동일 교재 합산 최대 10권 제한을 적용한다(#55 구현 확인).
- 기준을 초과한 결제대기 주문은 자동 취소 대상이 되며 재고를 복구한다.

## 8. 검증 결과 및 추가 확인 범위

12/24 오전 develop 전체 회귀 테스트 913건 통과(실패 0, 제외 0, 18.763초). OrderAutoCancelTest는 5개 메서드, 반복 포함 14건으로 구성되며 16분 경과 취소·재고·사유, 생성 후 13분인 주문 유지, 결제완료 유지, 동시 자동 취소 10회 중 1회 성공, 결제와 자동 취소 경합 10회 반복의 상태·재고 정합성을 검증한다. 테스트는 스케줄러를 비활성화하고 서비스를 직접 호출하므로 이 테스트 자체는 실제 주기 실행 및 정확한 15분 경계를 검증하지 않는다.

PR #81 및 #85 반영 후 CartConcurrencyTest 4개 메서드는 최초 담기 및 최초 복원 시 성공 건수와 최종 수량의 일치, 기존 1권에 9건 동시 담기·복원 시 최종 10권을 검증한다. 서비스 직접 호출 기반이며 실제 HTTP 응답 검증은 아니다. OrderPaymentServiceTest의 paymentInfo_autoCancelled는 자동 취소 사유 및 결제·환불 금액 0원을 검증한다. 팀 보고(PR #86) 기준 develop 8f4145f 전체 935건 통과, 라인 96.7%, 분기 95%이다. 이 결과는 PR #87 병합 전 기준이다. 

PR #87의 CourseBookCartService는 장바구니 및 신규 항목 저장에 saveAndFlush를 사용하고 DataIntegrityViolationException 전체를 CONCURRENT_UPDATE로 변환한다. CourseBookCartServiceTest의 createCartConflict 및 addCartItemConflict는 Mockito 기반 예외 변환을 검증하며, CourseBookCartApiDocsTest는 Swagger의 409 응답 및 오류 코드 예시를 검증한다. 실제 동시 DB 요청, HTTP 409 응답 및 세트 담기 전체 롤백은 해당 테스트에서 직접 검증하지 않는다. 해당 테스트 코드는 정적 확인했으며 전체 회귀 실행 결과는 아래에 기록한다.

PR #82의 DeliveryCancelApiTest는 @SpringBootTest와 MockMvc 기반 API 통합 테스트 4건으로 구성된다. 배송 중 및 배송 완료 주문 취소 시 409 INVALID_ORDER_STATUS, 주문 PAID 및 재고 8권 유지(초기 10권, 주문 2권)를 검증한다. 배송 대기 취소는 200, CANCELLED 및 재고 10권 복구를 검증한다. 일반 회원의 배송 시작은 403 FORBIDDEN이며 이후 취소 요청은 200임을 검증한다. 팀장 검증 보고 및 테스트 코드 대조에 근거하며, 배송 상태 필드 자체, 환불 금액 및 배송 시작·취소 동시 경합을 직접 검증한 결과는 아니다.

12/24 팀장 로컬 서버 확인 결과, 11:25 생성 주문은 11:41에, 14:33 생성 주문은 14:49에 자동 취소된 상태를 확인했다. 실제 스케줄러 실행 사례 2건이며 정확한 취소 발생 시각, 15분 경계 또는 최대 16분 이내 처리 보장을 검증한 것은 아니다. 작성자 직접 실행 결과와 구분한다.

12/24 오후 작성자 직접 실행한 Gradle clean build 회귀 테스트 결과: 전체 942건 통과, 실패 0건, 제외 0건, 19.502초, 성공률 100%. PR #89 병합 이후 검증으로 기록하며, 병합 기록상 기준 커밋은 a32ebf3이며 로컬 HEAD는 별도로 확인하지 않았다. @Tag("load") 및 k6 별도 부하 테스트는 이 결과에 포함하지 않는다.

- 교재 세트 최초 담기 충돌의 실제 DB 경합·HTTP 응답 및 전체 롤백 확인
- 취소 복원 충돌 시 전체 롤백 및 주문 내역 화면의 실제 동작은 이번 갱신에서 별도 실행하지 않았다.
- 배송 전환의 추가 예외 응답, 결제 정보 조회 API 응답 및 배송 시작과 취소의 경합 검증
- 스케줄러 정확한 15분 경계 및 실행 간격 검증
- 주문 상세 Swagger 응답 예시의 orderItemId 누락 보완 (12/24 최신 OrderQueryController에서 누락 재확인, 기존 DTO 및 최신 API 명세에는 포함)
- 주문 합산 수량 제한 및 결제 금액 검증의 실제 API 응답 확인

## 9. 참고 소스

- MemberController.java
- CourseController.java
- BookController.java
- CartController.java
- CourseBookCartController.java
- OrderController.java
- OrderService.java (12/21 최신본)
- OrderQueryService.java (12/23 확인본)
- SecurityConfig.java (12/23 확인본)
- BookService.java
- OrderPaymentController.java
- OrderQueryController.java
- OrderDetailResponse.java
- OrderPaymentService.java
- ReviewController.java
- ReviewService.java
- ReviewRepository.java
- ErrorCode.java
- 2026.12.17 팀 회의록 및 2026.12.18 팀장 재공유 「후반기 역할 정리 (회의록 기준, 마감 12/24)」.
- PR #49 머지 로그 및 2026.12.18 11:06 팀장 피드백(주문 수량 제한 및 오류 응답).
- 12/21 최신 CartService.java, PaymentRequest.java, OrderStatus.java 및 PR #54·#55·#58 병합 기록.
- 12/23 최신 Order.java, OrderStatus.java, DeliveryStatus.java, OrderPaymentService.java, OrderPaymentController.java, PaymentInfoResponse.java, AdminOrderDeliveryController.java, OrderDeliveryService.java, CartService.java, ErrorCode.java, PaymentRequest.java, ReviewService.java, ReviewRepository.java 및 PR #73 병합 기록.
- 12/24 OrderAutoCancelService.java, OrderAutoCancelScheduler.java, OrderPaymentService.java, OrderRepository.java, OrderAutoCancelTest.java, application.yml 및 PR #77 병합 기록.
- 12/24 작성자 실행 Gradle 전체 회귀 테스트 결과.

- 12/24 CartService.java, CartItemRepository.java, OrderPaymentService.java, PaymentInfoResponse.java, CartConcurrencyTest.java, OrderPaymentServiceTest.java, my-orders.html, docs/API.md, OrderQueryController.java 및 PR #81·#83·#85·#86 기록.
- 12/24 CourseBookCartService.java, CourseBookCartController.java, CourseBookCartApi.java, CourseBookCartResponse.java, CourseBookCartServiceTest.java, CourseBookCartControllerTest.java, CourseBookCartResponseTest.java, CourseBookCartApiDocsTest.java 및 PR #87 병합 기록(57879de).

- 12/24 오후 작성자 실행 Gradle clean build 결과(942건) 및 PR #88·#89 병합 기록.
- PR #82 DeliveryCancelApiTest.java 및 PR #91 팀장 검토 의견(2026.12.24): 배송 취소 API 검증 및 로컬 서버 자동 취소 상태 확인 2건.
