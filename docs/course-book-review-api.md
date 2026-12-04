# 과정·교재·리뷰 API 설계 초안

수강생용 교재 판매 서비스 | KT Cloud TECH UP 백엔드 3조

개발 환경: Java 21 / Spring Boot / Gradle / MySQL 및 H2 Database. DB별 사용 목적은 팀 협의 예정.

공통 경로: `/api/v1` (협의 예정). 공개 조회, 관리자 관리, 구매 회원 리뷰 작성을 가정한다. 아래 세부 정책은 팀 검토용 제안이며 확정 사항이 아니다. API JSON 및 쿼리 필드는 camelCase, DB·CSV 컬럼은 snake_case를 사용한다.

## 과정 API

| Method | URL | 기능 | 권한 |
|---|---|---|---|
| GET | /api/v1/courses | 과정 목록 | 전체 |
| GET | /api/v1/courses/{courseId} | 과정 상세 | 전체 |
| GET | /api/v1/courses/{courseId}/books | 과정별 교재 목록 | 전체 |
| POST | /api/v1/courses | 과정 등록 | 관리자 |
| PATCH | /api/v1/courses/{courseId} | 과정 수정 | 관리자 |
| DELETE | /api/v1/courses/{courseId} | 과정 비활성화 | 관리자 |
| PUT | /api/v1/courses/{courseId}/books/{bookId} | 과정에 교재 연결 및 필수 여부 설정 | 관리자 |
| DELETE | /api/v1/courses/{courseId}/books/{bookId} | 교재 연결 해제 | 관리자 |

공개 목록은 활성 과정만 반환한다. 비활성 과정의 상세 및 연결 교재 목록은 404로 처리한다. 관리자는 동일 조회 API에서 비활성 과정도 조회할 수 있으며 목록의 `isActive=true|false` 필터는 관리자 전용이다(미지정 시 전체). 해당 필터를 요청한 비로그인 사용자는 401, 로그인한 일반 회원은 403을 반환한다.

## 교재 API

| Method | URL | 기능 | 권한 |
|---|---|---|---|
| GET | /api/v1/books | 교재 목록·검색·필터·정렬 | 전체 |
| GET | /api/v1/books/{bookId} | 교재 상세 | 전체 |
| POST | /api/v1/books | 교재 등록 | 관리자 |
| PATCH | /api/v1/books/{bookId} | 교재 수정 | 관리자 |
| DELETE | /api/v1/books/{bookId} | 판매 중지 | 관리자 |
| PATCH | /api/v1/books/{bookId}/stock | 재고 수정 | 관리자 |

목록 조회 예시: `/api/v1/books?keyword=Java&category=BACKEND&page=0&size=20&sort=price,asc`

검색은 제목·저자·설명의 대소문자 무시 부분 일치(OR)이며 category 필터와는 AND로 결합한다. `page`는 0부터, `size`는 1~100(기본 20). 정렬은 price, createdAt, title의 asc/desc만 허용하며 기본 createdAt,desc, 동일 값은 bookId 오름차순으로 처리한다. 잘못된 파라미터는 400. `status` 필터는 관리자 전용이며 비로그인 요청은 401, 로그인한 일반 회원 요청은 403. 공개 목록(과정별 목록 포함)은 INACTIVE를 제외하고, 공개 상세는 404로 처리한다. 관리자는 동일 API에서 모든 상태를 조회할 수 있다. 품절 교재는 공개 조회 가능하나 구매 불가이다.

## 리뷰 API

| Method | URL | 기능 | 권한 |
|---|---|---|---|
| GET | /api/v1/books/{bookId}/reviews | 교재별 리뷰 목록 | 전체 |
| GET | /api/v1/reviews/{reviewId} | 리뷰 상세 | 전체 |
| GET | /api/v1/books/{bookId}/ratings | 평균 평점 및 리뷰 수 | 전체 |
| POST | /api/v1/books/{bookId}/reviews | 리뷰 작성 | 구매 회원 |
| PATCH | /api/v1/reviews/{reviewId} | 리뷰 수정 | 작성자 |
| DELETE | /api/v1/reviews/{reviewId} | 리뷰 삭제 | 작성자·관리자 |
| GET | /api/v1/members/me/reviews | 내 리뷰 목록 | 로그인 회원 |

판매 중지 교재의 공개 리뷰 목록·상세·평점 조회도 404로 처리한다. 작성자는 내 리뷰 목록에서 기존 리뷰를 확인할 수 있다. 판매 중지 교재 신규 리뷰 작성은 404로 처리하되 기존 리뷰 수정·삭제는 작성자 권한 정책을 유지한다.

## 요청 데이터 예시

- 과정 등록: `name`, `category`, `description`, `isActive`
- 교재 등록: `title`, `author`, `publisher`, `isbn`, `category`, `description`, `price`, `stockQuantity`, `imageUrl`, `status`
- 교재 연결: `isRequired`
- 재고 수정: `stockQuantity` (절대 수량, 주문 처리와 동시성 정책 협의 필요)
- 리뷰 작성: `rating`, `content` (회원 ID는 인증 정보에서 추출)

## 응답 및 검증 기준

| 상태 코드 | 의미 |
|---|---|
| 200 | 조회·수정·교재 연결 성공 |
| 201 | 등록 성공 |
| 204 | 삭제·비활성화·연결 해제 성공 (본문 없음) |
| 400 | 잘못된 입력값 |
| 401 | 인증 필요 |
| 403 | 권한 부족 또는 구매 조건 미충족 |
| 404 | 대상 없음 |
| 409 | 중복 등록 등 상태 충돌 |

가격·재고는 0 이상, 평점은 1~5 정수, 제목·과정명·리뷰 내용은 공백 불가. ISBN은 선택값이며 빈 값은 NULL로 정규화한다. 입력 시 하이픈 없는 13자리 숫자(978 또는 979 접두사 및 체크디지트)를 검증하고 오류는 400, 중복은 409로 반환한다. 이미지 URL은 선택값이며 입력 시 HTTP(S) 절대 URL 및 최대 500자를 검증한다. 문자열 길이는 DB 문서의 컬럼 제한을 따른다. 리뷰는 회원당 교재별 1개를 가정한다. 리뷰가 없으면 평균 평점은 null, 리뷰 수는 0으로 반환한다.

### 상태 변경 및 오류 정책

- 등록 시 status 생략은 재고 기준 자동 산정. 수정 시 status 생략은 기존 INACTIVE를 유지하고 나머지는 최종 재고 기준 자동 산정한다.
- status 명시 시 최종 재고와 ON_SALE(양수) 또는 SOLD_OUT(0)이 모순되면 400 `INVALID_STOCK_STATUS`; INACTIVE는 모든 비음수 재고를 허용한다. 명시적 상태 변경으로 판매 재개 가능하다.
- 재고 전용 PATCH는 stockQuantity만 받으며 재고 0은 SOLD_OUT, 양수는 ON_SALE로 자동 동기화한다. INACTIVE는 유지한다. 재고와 상태는 동일 트랜잭션에서 변경한다.
- 과정·교재 DELETE는 soft delete로 204를 반환하며 이미 비활성화된 대상도 204, 존재하지 않는 ID는 404로 처리한다. 리뷰 삭제 및 연결 해제도 성공 시 204를 반환한다. 과정과 교재가 모두 존재하면 이미 연결이 없어도 연결 해제는 204를 반환하며, 과정 또는 교재 ID가 존재하지 않으면 404를 반환한다. 교재 연결 PUT은 신규 연결 및 기존 연결의 필수 여부 변경 모두 200을 반환한다.
- 403은 `ACCESS_DENIED`(권한 부족)와 `PURCHASE_REQUIRED`(구매 조건 미충족)를 구분한다. 409는 `DUPLICATE_ISBN`, `DUPLICATE_REVIEW`로 구분한다. 오류 코드 명칭 및 응답 구조는 팀 협의 대상이다.

## 테스트 항목

- 목록·상세·과정별 교재 조회, 검색·필터·가격 정렬 및 페이지 처리
- 없는 ID 조회(404), 음수 가격·재고 및 범위 밖 평점(400)
- 비로그인 리뷰 작성(401), 타인 리뷰 수정 및 일반 회원 교재 등록(403)
- 중복 리뷰(409), 품절 교재 조회, 판매 중지 처리

### 교재 테스트 데이터 검증 시나리오

`book-test-data.csv`의 정상 교재 20개: 판매 중 17개, 품절 2개, 판매 중지 1개(재고 12권), 판매 중 재고 1~5권 3개. 공개 교재 목록은 필터 없이 19개, 관리자 목록은 20개를 기대한다. 판매 중지 상세 및 공개 리뷰는 404, 품절 상세는 200을 기대한다.

- 동일 가격 36,000원 교재 2개(생성형 AI와 LLM 활용, SQL 쿼리와 성능 최적화)의 2차 정렬을 확인한다. 관리자 목록에서는 32,000원 교재 2개(Java 객체지향 프로그래밍, Docker 컨테이너 입문)도 확인한다. 공개 목록에서는 판매 중지 Docker 교재가 제외된다.
- keyword=Java는 전체 공개 데이터에서 Java 프로그래밍 입문, Java 객체지향 프로그래밍, JavaScript 실전 개발 3개를 기대한다(BACKEND 필터 병행 시 2개).
- 고유 테스트 ISBN 4개는 정상 적재하고, 기존 ISBN 재등록은 409, 잘못된 길이·문자·체크디지트는 400을 기대한다. 중복 데이터는 기본 CSV에 넣지 않는다.
- 이미지 URL은 기본 CSV에서 NULL로 유지한다. 별도 요청으로 정상 HTTP(S) URL, 잘못된 URL, 길이 초과를 검증한다(실제 이미지 접근성 검증과 별개).
- 재고 0→양수 및 양수→0 변경, INACTIVE 재고 변경, 명시적 상태 충돌(400), 비활성 과정 조회(404), 관리자 조회 및 필터 권한(비로그인 401, 일반 회원 403)을 검증한다.
- 구매 조건 미충족과 권한 부족의 403 오류 코드 구분, soft delete 204 및 응답 본문 없음도 확인한다. 교재 연결 PUT 신규·변경 200, 연결 해제 반복 요청 204, 존재하지 않는 과정·교재 ID 404를 검증한다.

## 협의 필요

공통 URL·응답 형식, 회원/주문 테이블 연동, 구매 완료 기준, 관리자 권한, 리뷰 중복 정책, 조회·삭제·검색·정렬 정책, 재고 동시성 정책, MySQL 버전 및 DB별 사용 목적은 팀 공통 설계에 맞춰 확정한다. 본 문서는 구현 또는 테스트 완료 보고서가 아니다.
