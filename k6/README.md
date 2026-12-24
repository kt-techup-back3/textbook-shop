# k6 주문 API 부하 테스트

같은 교재에 주문이 짧은 순간에 몰릴 때, 실제 HTTP API(`POST /api/orders`)에서도 아래 두 가지가 지켜지는지 확인하는 스크립트예요.

- **NFR-01**: 초과 판매 0건
- **NFR-02**: 재고 락 대기 최대 3초

## 1. 준비

### k6 설치

```
winget install k6 --source winget
```

다른 OS는 [k6 설치 문서](https://grafana.com/docs/k6/latest/set-up/install-k6/)를 참고하세요. `k6 version`으로 설치를 확인해요.

### 측정용 서버 설정

`application-local.yml`의 이미 있는 `spring:`, `app:` 아래에 아래 설정을 합쳐 넣고 서버를 실행해요. 그대로 붙여 넣으면 키가 중복돼 서버가 켜지지 않아요. 측정이 끝나면 지우세요.

```yaml
spring:
  jpa:
    show-sql: false            # SQL 로그가 응답 시간에 섞이지 않게
    properties:
      hibernate:
        format_sql: false
app:
  order:
    auto-cancel-enabled: false # 측정 중 결제대기 주문이 자동 취소돼 재고가 돌아오지 않게
server:
  tomcat:
    accept-count: 1000         # 측정 때 사용한 값 (기본 100과 결과 차이는 없었음)
```

> 자동 취소를 다시 켜기 전에 k6 주문을 정리하세요. 남아 있는 결제대기 주문이 한꺼번에 취소되면서 재고가 돌아와요.

### 테스트 계정과 교재

1. 서버를 켠 상태에서 테스트 계정을 가입시켜요. Swagger UI(`/swagger-ui.html`)의 회원가입 API를 써도 돼요.
   ```
   curl -X POST http://localhost:8080/api/members/signup -H "Content-Type: application/json" -d "{\"email\":\"k6@test.com\",\"password\":\"test1234\",\"name\":\"k6\"}"
   ```
2. [`setup.sql`](setup.sql)의 **① 테스트 교재 만들기**를 실행하고, 마지막 SELECT로 교재 ID를 확인해요.

## 2. 실행
- Windows cmd 기준

```
k6 run -e VUS=1000 -e BOOK_ID=<교재ID> -e SPREAD=3 k6/order-load.js
```

| 옵션 | 뜻 | 기본값 |
|---|---|---|
| `VUS` | 주문할 사람 수 (한 사람당 주문 1건) | 100 |
| `BOOK_ID` | 주문할 교재 ID. setup.sql ①의 마지막 SELECT로 확인 | 없음 (필수) |
| `SPREAD` | 0~N초 사이 무작위 시점에 주문. 0이면 전원이 같은 순간에 주문 | 0 |
| `BASE_URL` | 서버 주소 | `http://localhost:8080` |

### 왜 SPREAD를 쓰나

서버·DB·k6를 한 PC에서 돌리면, 1,000명이 **같은 순간에** 접속할 때 일부가 서버에 닿기 전에 OS 연결 단계에서 거부돼요 (`connection refused`). 서버 문제가 아니라 측정 환경의 한계라서, 실제 사용자처럼 **몇 초 안에 나눠 접속**하도록 `SPREAD=3`으로 측정했어요.

### 결과 읽는 법

| 지표 | 뜻 |
|---|---|
| `order_success` | 주문 성공 (201) |
| `order_out_of_stock` | 재고부족으로 거절 (409, 의도된 거절) |
| `order_lock_timeout` | 재고 락 대기 3초 초과 (`CONCURRENT_UPDATE`) |
| `order_other_error` | 그 외 오류. 상태 0이면 연결 거부 |
| `order_time` | 주문 요청 응답 시간. **응답 시간은 이 값을 봐요** |

- 0건인 지표는 결과에 나오지 않아요.
- `iteration_duration`에는 SPREAD로 기다린 시간이 섞여 있어요.
- 재고부족(409)도 `http_req_failed`에 실패로 잡혀요.
- `order_other_error`가 전부 401이면 테스트 계정 가입을 확인하세요.
- 1만 명처럼 동시 연결이 8,192개를 넘으면 Tomcat 기본 한도에 걸려 일부가 연결 거부(상태 0)돼요. 한도를 확인하려면 측정용 설정에 `server.tomcat.max-connections: 12000`을 넣으세요.

### 오류 원인 세기 (선택)

오류가 많으면 `--console-output`으로 오류 로그를 파일에 모아서 상태 코드별로 세요. 같은 파일에 이어 쓰니까 실행 전에 지우세요.

```
del k6-errors.log
k6 run --console-output=k6-errors.log -e VUS=10000 -e BOOK_ID=<교재ID> -e SPREAD=3 k6/order-load.js
find /c "기타 에러 0 " k6-errors.log
find /c "기타 에러 500" k6-errors.log
```

로그 파일은 커밋하지 마세요.

## 3. 실행 사이 정리

같은 조건으로 다시 재려면 매번 아래 순서를 지켜요. 바로 연달아 돌리면 연결 거부가 늘어나요.

1. [`setup.sql`](setup.sql)의 **② k6 주문 삭제** 실행 (주문을 지워도 재고는 돌아오지 않아요)
2. [`setup.sql`](setup.sql)의 **③ 재고 복구** 실행
3. 1~2분 대기
4. 실행 후 남은 재고 확인: `남은 재고 = 처음 재고 − order_success`이면 초과 판매 0건

서버를 새로 켰으면 결과를 기록하기 전에 `VUS=300`으로 한 번 돌려서 예열하세요.
