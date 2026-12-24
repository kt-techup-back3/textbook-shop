# STACKTION BOOKS 주문 상태 전환 다이어그램

| 항목 | 내용 |
|---|---|
| 프로젝트 | 수강생용 교재 판매 서비스 백엔드 API |
| 작성자 | 유하진 |
| 작성일 | 2026.12.18 |
| 수정일 | 2026.12.24 |
| 버전 | v1.4 |
| 문서 상태 | 최종 제출용 (회귀 검증 완료) |

12/18 확정 정책 및 PR #54·#55·#58에 이어 12/22 병합된 PR #73의 배송·결제 정보 조회 구현을 반영한다. 12/23 소스를 정적 대조했으며 추가 API 검증 근거는 4장에 기록한다. 12/23 병합된 PR #77의 자동 취소 구현을 12/24 소스로 추가 대조했다. PR #81·#85의 장바구니 동시성 및 취소 복원 처리, PR #81의 취소 사유 반환을 추가 반영한다. PR #83의 주문 내역 결제 경로는 기존 결제 API를 사용하므로 상태 전환 구조는 유지한다.

## 상태 전환 다이어그램

```mermaid
stateDiagram-v2
    state "결제대기 (PENDING_PAYMENT / null)" as Pending
    state "결제완료 (OrderStatus = PAID)" as Paid {
        state "배송 대기 (READY)" as Ready
        state "배송 중 (SHIPPING)" as Shipping
        state "배송 완료 (DELIVERED)" as Delivered
        [*] --> Ready
        Ready --> Shipping: 관리자 배송 시작
        Shipping --> Delivered: 관리자 배송 완료
    }
    state "결제 전 취소 (CANCELLED / null)" as CancelUnpaid
    state "결제 후 취소 (CANCELLED / READY)" as CancelPaid
    [*] --> Pending: 주문 생성 / 재고 차감
    Pending --> Paid: 결제 성공 / paidAt 기록
    Pending --> CancelUnpaid: 수동 또는 자동 취소 / 재고 복구
    Ready --> CancelPaid: 취소 / 재고 복구 / 전액 모의 환불
```

주문 상태(status)와 배송 상태(deliveryStatus)는 별도 필드다. 결제 성공 시 PAID와 READY가 동시에 설정되며 배송 전환 중에도 PAID를 유지한다. 결제 전 또는 배송 대기 중에만 취소할 수 있다. 결제 후 취소는 READY가 유지되므로 CANCELLED를 우선 해석한다. 배송 중·배송 완료는 취소 불가(409 INVALID_ORDER_STATUS)이며 반품·부분 환불은 제외한다.

## 1. 상태 정의

| 업무 상태 | OrderStatus | DeliveryStatus | 확인 수준 |
|---|---|---|---|
| 결제대기 | PENDING_PAYMENT | null | 구현 확인(정적 대조) |
| 결제완료·배송 대기 | PAID | READY | 구현 확인(정적 대조) |
| 결제완료·배송 중 | PAID | SHIPPING | 구현 확인(정적 대조) |
| 결제완료·배송 완료 | PAID | DELIVERED | 구현 확인(정적 대조) |
| 결제 전 취소 | CANCELLED | null | 구현 확인(정적 대조) |
| 결제 후 취소 | CANCELLED | READY | 구현 확인(정적 대조) |

## 2. 상태 전환 조건

| 전환 | 조건 및 처리 |
|---|---|
| 생성 → PENDING_PAYMENT / null | 동일 교재 합산 최대 10권 검증 후 주문 생성 성공, 재고 차감 |
| PENDING_PAYMENT / null → PAID / READY | 본인 주문, 양수 결제 금액과 총액 일치. paidAt 기록 및 구매 교재 장바구니 제거 |
| PENDING_PAYMENT / null → CANCELLED / null | 본인 주문 취소, 재고 복구. 환불 및 장바구니 재등록 없음 |
| PENDING_PAYMENT / null → CANCELLED / null (자동) | 기준 시각 이전 생성, 잠금 후 재검증, 재고 복구 및 자동 취소 사유 저장. 환불·장바구니 변경 없음 |
| PAID / READY → PAID / SHIPPING | 관리자 배송 시작. 주문 상태 및 재고 유지 |
| PAID / SHIPPING → PAID / DELIVERED | 관리자 배송 완료. 주문 상태 및 재고 유지 |
| PAID / READY → CANCELLED / READY | 본인 주문 취소, 재고 복구, 전액 모의 환불 및 조건부 장바구니 복원 |

결제완료 주문 취소 시 기존 장바구니 수량과 취소 수량을 합산하되 최종 수량은 재고와 10권 중 작은 값 이하로 제한한다. 기존 항목이 없으면 취소 수량에 같은 상한을 적용한다. 교재가 없거나 판매 중이 아니거나 재고가 0이면 복구 대상에서 제외한다. 결제대기 취소는 장바구니를 변경하지 않는다. 기존 장바구니 항목은 ID 조회 후 비관적 락을 획득하여 수량을 갱신한다. 장바구니 또는 신규 항목의 saveAndFlush 중 DataIntegrityViolationException이 발생하면 CONCURRENT_UPDATE로 변환한다(유니크 제약 위반에만 한정하지 않음). 결제 후 취소 과정에서 이 예외가 전파되면 주문 상태·재고·장바구니 변경 전체가 롤백되는 것을 기대한다. 이는 트랜잭션 구현 기준이며 직접 롤백 검증 결과는 아니다.

### 2.1 결제·환불 정보 및 배송 API

| 기능 | Method | Endpoint | 권한 |
|---|---|---|---|
| 결제·환불 정보 조회 | GET | /api/orders/{orderId}/payment | 본인 주문 |
| 배송 시작 | POST | /api/admin/orders/{orderId}/delivery/start | 관리자 |
| 배송 완료 | POST | /api/admin/orders/{orderId}/delivery/complete | 관리자 |

결제 정보 조회는 orderId, status, deliveryStatus, paidAmount, refundAmount, paidAt, cancelReason을 반환한다. cancelReason은 취소하지 않았거나 사유 없이 취소한 경우 null이며, 자동 취소 시 "결제 시간 초과로 자동 취소"를 반환한다. paidAt이 존재하면 paidAmount는 주문 총액이며, 그렇지 않으면 0원이다. refundAmount는 paidAt이 존재하고 status가 CANCELLED일 때만 주문 총액이며, 나머지는 0원이다. 확인한 구현은 Order의 필드에서 금액을 산정하며 별도 환불 일시는 반환하지 않는다.

### 2.2 결제대기 자동 취소

자동 취소는 기본 활성화되며 주문 생성 시각이 현재 시각에서 15분을 뺀 기준 시각보다 이전인 결제대기 주문을 대상으로 한다. 최초 실행 지연 및 이전 실행 종료 후 대기 간격은 기본 60초(fixed delay)다. 대상 ID를 조회한 후 주문별 트랜잭션에서 주문 행을 잠그고 상태와 생성 시각을 재검증한다. 기존 취소 로직으로 재고를 복구하고 취소 사유를 "결제 시간 초과로 자동 취소"로 저장한다. 장바구니는 변경하지 않으며 환불은 발생하지 않는다. 개별 처리 실패 시 로그를 남기고 다음 주문을 처리하며, 여전히 대상인 주문은 다음 실행에서 재시도한다. 결제 요청 자체에는 경과 시간 검사가 없으므로 자동 취소 전에 결제가 성공할 수 있다. 정확한 취소 시각이나 최대 16분 이내 처리를 보장하지 않는다.

## 3. 금지 전환 및 예외

| 상황 | 기대 처리 |
|---|---|
| 결제 금액 누락·0원·음수 | 400 INVALID_INPUT, 상태 유지 |
| 결제대기 주문 금액 불일치 | 402 PAYMENT_AMOUNT_MISMATCH, 결제대기 유지 |
| 결제완료·취소 주문 결제 | 409 INVALID_ORDER_STATUS |
| 취소 주문 재취소 | 409 INVALID_ORDER_STATUS, 추가 재고 복구 없음 |
| 배송 중·배송 완료 주문 취소 (EX-11) | 409 INVALID_ORDER_STATUS, 재고·결제·배송 상태 유지 |
| PAID / READY가 아닌 주문의 배송 시작 | 409 INVALID_ORDER_STATUS, 상태 유지 |
| PAID / SHIPPING이 아닌 주문의 배송 완료 | 409 INVALID_ORDER_STATUS, 상태 유지 |
| 일반 회원의 관리자 배송 요청 | 403 FORBIDDEN |
| 인증 없이 보호된 API 요청 | 401 UNAUTHORIZED |
| 타인 주문 결제·취소·결제 정보 조회 | 403 FORBIDDEN |
| 미존재 주문 결제·취소·결제 정보 조회·배송 변경 | 404 ORDER_NOT_FOUND |
| 자동 취소 대상이 아니거나 이미 결제·취소된 주문 | 내부 처리 건너뜀, 상태 및 재고 유지 |
| 자동 취소가 완료되어 CANCELLED로 전환된 이후의 결제 요청 (EX-22) | 409 INVALID_ORDER_STATUS |
| 결제 후 취소 중 장바구니 생성·항목 등록 충돌 (EX-24) | 409 CONCURRENT_UPDATE, 취소 전체 롤백 및 재시도 안내 (구현 기준 기대 결과, 직접 미검증) |

## 4. 구현 확인 및 후속 검증 사항

| 대상 | 확인 사항 |
|---|---|
| Order / OrderPaymentService | 취소 상태 및 배송 시작 여부를 재고 복구 전에 검사하며 엔티티에서도 재검증 |
| OrderDeliveryService | 결제·취소와 동일한 주문 비관적 락 조회 사용, 엔티티에서 배송 전환 조건 검증 |
| ReviewService / ReviewRepository | PAID 기준 유지. 배송 상태와 무관하게 기존 구매 자격 유지(기타 작성 조건 적용). 취소 주문·판매 중지 교재의 기존 리뷰는 공개 조회 및 별점 집계에서 제외하고 본인 목록에 보존 |
| PaymentInfoResponse | Order 기반 결제·환불 금액 및 결제 일시·배송 상태·취소 사유 반환 |
| OrderQueryController | 확인한 소스 기준 DTO에 orderItemId 포함, 12/24 최신 Controller 재확인 결과 Swagger 예시 누락 유지(후속 보완) |
| 추가 확인 범위 | 배송 전환의 추가 예외 응답, 환불 금액 및 배송 시작과 취소의 경합 검증 |
| CartService / CartItemRepository | 기존 항목 비관적 락, 신규 저장 예외 변환 및 취소 트랜잭션 연계 확인 |
| 자동 취소 | PR #77 구현 정적 대조 완료. 팀장 로컬 서버 자동 취소 상태 확인 2건. 정확한 시간 경계 및 실행 간격 별도 검증 |

배송 시작과 취소가 동일한 PAID / READY 주문에 동시에 요청되는 경우, 먼저 성공한 전환만 허용되고 후속 요청은 상태 검사 실패 시 409 INVALID_ORDER_STATUS, 락 충돌 시 409 CONCURRENT_UPDATE로 거부되는 것을 기대한다. 이는 소스의 락 및 상태 검사에 근거한 검증 기준이며 이번 문서 갱신에서 실제 동시성 테스트를 수행한 결과가 아니다.

12/24 오전 develop 전체 회귀 테스트 913건 통과(실패 0, 제외 0, 18.763초). OrderAutoCancelTest는 5개 메서드, 반복 포함 14건으로 구성되며 16분 경과 취소·재고·사유, 생성 후 13분인 주문 유지, 결제완료 유지, 동시 자동 취소 10회 중 1회 성공, 결제와 자동 취소 경합 10회 반복의 상태·재고 정합성을 검증한다. 테스트는 스케줄러를 비활성화하고 서비스를 직접 호출하므로 이 테스트 자체는 실제 주기 실행 및 정확한 15분 경계를 검증하지 않는다.

PR #81·#85 반영 후 CartConcurrencyTest 4개 메서드는 최초 담기·복원 시 성공 건수와 최종 수량의 일치, 기존 1권에 9건 동시 담기·복원 시 최종 10권을 검증한다. OrderPaymentServiceTest의 paymentInfo_autoCancelled는 자동 취소 사유 및 결제·환불 금액 0원을 검증한다. 서비스 호출 기반 테스트이며 실제 HTTP 응답 및 EX-24 전체 롤백을 직접 검증한 결과는 아니다. 팀 보고(PR #86) 기준 develop 8f4145f 전체 935건 통과, 라인 96.7%, 분기 95%이다. 이 결과는 PR #87 병합 전 기준이다.

PR #82의 DeliveryCancelApiTest는 @SpringBootTest와 MockMvc 기반 API 통합 테스트 4건으로 구성된다. 배송 중 및 배송 완료 주문 취소 시 409 INVALID_ORDER_STATUS, 주문 PAID 및 재고 8권 유지(초기 10권, 주문 2권)를 검증한다. 배송 대기 취소는 200, CANCELLED 및 재고 10권 복구를 검증한다. 일반 회원의 배송 시작은 403 FORBIDDEN이며 이후 취소 요청은 200임을 검증한다. 팀장 검증 보고 및 테스트 코드 대조에 근거하며, 배송 상태 필드 자체, 환불 금액 및 배송 시작·취소 동시 경합을 직접 검증한 결과는 아니다.

12/24 팀장 로컬 서버 확인 결과, 11:25 생성 주문은 11:41에, 14:33 생성 주문은 14:49에 자동 취소된 상태를 확인했다. 실제 스케줄러 실행 사례 2건이며 정확한 취소 발생 시각, 15분 경계 또는 최대 16분 이내 처리 보장을 검증한 것은 아니다. 작성자 직접 실행 결과와 구분한다.

12/24 오후 작성자 직접 실행한 Gradle clean build 회귀 테스트 결과: 전체 942건 통과, 실패 0건, 제외 0건, 19.502초, 성공률 100%. PR #89 병합 이후 검증으로 기록하며, 병합 기록상 기준 커밋은 a32ebf3이며 로컬 HEAD는 별도로 확인하지 않았다. @Tag("load") 및 k6 별도 부하 테스트는 이 결과에 포함하지 않는다.

## 5. 참고 근거

- 2026.12.17 팀 회의록 및 2026.12.18 팀장 재공유 「후반기 역할 정리 (회의록 기준, 마감 12/24)」.
- 12/21 OrderService.java 및 PR #54·#55·#58 병합 기록.
- 12/23 Order.java, OrderStatus.java, DeliveryStatus.java, OrderPaymentService.java, OrderPaymentController.java, PaymentRequest.java, PaymentInfoResponse.java, AdminOrderDeliveryController.java, OrderDeliveryService.java, CartService.java, ErrorCode.java, SecurityConfig.java, ReviewService.java, ReviewRepository.java, OrderQueryController.java, OrderDetailResponse.java 및 PR #73 병합 기록.
- STACKTION BOOKS 사용자 시나리오 v1.5 (2026.12.24).
- 12/24 OrderAutoCancelService.java, OrderAutoCancelScheduler.java, OrderPaymentService.java, OrderRepository.java, OrderAutoCancelTest.java, application.yml 및 PR #77 병합 기록.
- 12/24 작성자 실행 Gradle 전체 회귀 테스트 결과(오전).
- 12/24 CartService.java, CartItemRepository.java, OrderPaymentService.java, PaymentInfoResponse.java, CartConcurrencyTest.java, OrderPaymentServiceTest.java, OrderQueryController.java, my-orders.html, docs/API.md 및 PR #81·#83·#85 병합 기록.
- PR #86 팀 보고 회귀 테스트 결과(작성자 직접 실행과 구분).

- 12/24 오후 작성자 실행 Gradle clean build 결과(942건) 및 PR #88·#89 병합 기록.
- PR #82 DeliveryCancelApiTest.java 및 PR #91 팀장 검토 의견(2026.12.24): 배송 취소 API 검증 및 로컬 서버 자동 취소 상태 확인 2건.
