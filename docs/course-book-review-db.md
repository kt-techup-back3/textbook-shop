# 과정·교재·리뷰 DB 컬럼 설계 초안

수강생용 교재 판매 서비스 | KT Cloud TECH UP 백엔드 3조

## 개발 환경

- Java 21 / Spring Boot / Gradle
- DBMS: MySQL 및 H2 Database
- MySQL은 서비스용, H2는 개발·테스트용으로 사용하는 것을 가정한다. 실제 환경별 사용 목적은 팀 협의 후 확정한다.
- 아래 컬럼은 공통 논리 타입 기준이며 물리 스키마는 DB별로 검증한다.

API는 camelCase, DB 및 CSV는 snake_case를 사용한다. 아래 정책은 팀 검토용 제안이다.

PK: 기본키, FK: 외래키, AI: 자동 증가, NN: NOT NULL, UQ: UNIQUE.

## courses (과정)

| 컬럼 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| course_id | BIGINT | PK, AI | 과정 ID |
| name | VARCHAR(100) | NN | 과정명 |
| category | VARCHAR(50) | NN | 과정 분류 |
| description | VARCHAR(4000) | NULL 허용 | 과정 설명 |
| is_active | BOOLEAN | NN, DEFAULT TRUE | 활성 여부 |
| created_at | TIMESTAMP | NN | 생성 일시 |
| updated_at | TIMESTAMP | NN | 수정 일시 |

## books (교재)

| 컬럼 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| book_id | BIGINT | PK, AI | 교재 ID |
| title | VARCHAR(200) | NN | 교재명 |
| author | VARCHAR(100) | NN | 저자 |
| publisher | VARCHAR(100) | NULL 허용 | 출판사 |
| isbn | VARCHAR(13) | UQ, NULL 허용 | ISBN-13 (하이픈 제외 13자리, 체크디지트 검증) |
| category | VARCHAR(50) | NN | 교재 분류 |
| description | VARCHAR(4000) | NULL 허용 | 교재 설명 |
| price | INT | NN, CHECK >= 0 | 원화 판매 가격 |
| stock_quantity | INT | NN, CHECK >= 0 | 재고 수량 |
| image_url | VARCHAR(500) | NULL 허용 | 표지 이미지 URL |
| status | VARCHAR(20) | NN | 판매 상태 |
| created_at | TIMESTAMP | NN | 생성 일시 |
| updated_at | TIMESTAMP | NN | 수정 일시 |

판매 상태: ON_SALE(판매 중), SOLD_OUT(품절), INACTIVE(판매 중지). 재고 0이면 활성 교재는 SOLD_OUT, 재고가 양수이면 ON_SALE로 동기화한다. INACTIVE는 재고와 별개로 유지한다.

## course_books (과정·교재 연결)

| 컬럼 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| course_id | BIGINT | PK 일부, FK → courses.course_id | 과정 ID |
| book_id | BIGINT | PK 일부, FK → books.book_id | 교재 ID |
| is_required | BOOLEAN | NN, DEFAULT FALSE | 필수 교재 여부 |

복합 PK: (course_id, book_id). 하나의 교재를 여러 과정에서 활용할 수 있다. 교재 기준 역방향 조회를 위해 `INDEX(book_id)`를 권장한다(기존 FK 인덱스와 중복 생성하지 않음).

## reviews (리뷰)

| 컬럼 | 타입 | 제약조건 | 설명 |
|---|---|---|---|
| review_id | BIGINT | PK, AI | 리뷰 ID |
| book_id | BIGINT | FK, NN | 교재 ID |
| member_id | BIGINT | FK, NN | 회원 ID (회원 담당자와 협의) |
| rating | TINYINT | NN, CHECK 1~5 | 평점 |
| content | VARCHAR(4000) | NN | 리뷰 내용 |
| created_at | TIMESTAMP | NN | 작성 일시 |
| updated_at | TIMESTAMP | NN | 수정 일시 |

FK: book_id → books.book_id, member_id → members.member_id (가칭). UQ(book_id, member_id)는 회원당 교재별 리뷰 1개 정책을 가정한다.

## MySQL·H2 호환성 및 구현 기준

| 항목 | 공통 구현 기준 |
|---|---|
| 자동 증가 ID | BIGINT, JPA 사용 시 `@GeneratedValue(strategy = GenerationType.IDENTITY)`; MySQL은 AUTO_INCREMENT, H2는 IDENTITY 문법 사용 |
| 날짜·시간 | Java `LocalDateTime`과 TIMESTAMP 매핑을 기본안으로 사용; 시간대 및 정밀도는 팀 협의 |
| 논리값 | Java Boolean / SQL BOOLEAN (MySQL에서는 TINYINT(1) 별칭) |
| 설명·리뷰 | VARCHAR(4000), 최대 길이 4000자 가정 |
| 판매 상태·분류 | VARCHAR, JPA 사용 시 EnumType.STRING 고려 |
| 평점 | TINYINT (MySQL·H2 지원), Java Integer 및 1~5 검증; 실제 매핑 확인 |
| 제약조건 | PK, FK, UNIQUE, CHECK 및 애플리케이션 입력 검증 병행 |

MySQL CHECK 제약의 실제 적용은 8.0.16 이상 기준이며 팀 버전을 확인한다. JPA 사용 시 Java 필드는 `active`, `required`로 두고 `@Column(name = "is_active")`, `@Column(name = "is_required")`로 명시하는 방안을 권장한다. DTO의 isActive/isRequired JSON 이름은 명시적으로 매핑하고 직렬화 테스트를 수행한다. 상태 허용값 및 재고와 상태의 일관성은 애플리케이션과 DB CHECK로 검증하며 INACTIVE는 예외로 허용한다. ISBN 빈 문자열은 NULL로 변환하고 고유성은 DB에서 보장한다.

재고 및 판매 상태 CHECK 제약조건 예시 (books 테이블 정의에 적용):

```sql
CHECK (stock_quantity >= 0),
CHECK (
    status = 'INACTIVE'
    OR (status = 'ON_SALE' AND stock_quantity > 0)
    OR (status = 'SOLD_OUT' AND stock_quantity = 0)
)
```

위 제약은 stock_quantity와 status의 NOT NULL 조건과 함께 적용한다. INACTIVE도 음수 재고는 허용하지 않는다.

H2의 MySQL 호환 모드는 선택 사항이며 완전한 MySQL 호환성을 보장하지 않는다. JPA 사용 여부와 스키마 생성 방식은 팀 설정에 따른다. 실제 MySQL 및 H2에서 스키마 생성, 데이터 적재, CRUD, 제약조건 테스트를 각각 수행해야 한다. 본 문서는 설계 초안이며 DB 실행 검증은 수행하지 않았다.

## ERD

```mermaid
erDiagram
    courses {
        BIGINT course_id PK
    }
    books {
        BIGINT book_id PK
    }
    course_books {
        BIGINT course_id PK,FK
        BIGINT book_id PK,FK
    }
    reviews {
        BIGINT review_id PK
        BIGINT book_id FK
        BIGINT member_id FK
    }
    members {
        BIGINT member_id PK
    }
    courses ||--o{ course_books : contains
    books ||--o{ course_books : assigned
    books ||--o{ reviews : receives
    members ||--o{ reviews : writes
```

## 분류 코드 예시

BACKEND, CLOUD, AI, FRONTEND, DATABASE, DEVOPS. 실제 교육과정 및 카테고리 정책에 맞춰 변경한다.

## 테스트 데이터 사용 안내

`book-test-data.csv`는 가상 교재 20개이며 자동 증가 ID와 생성·수정 일시는 DB 또는 애플리케이션에서 부여한다. 고유 테스트용 ISBN 4개는 체크디지트가 유효한 합성 값이며 실제 도서에 배정되지 않았음을 보장하지 않는다. 외부 도서 조회나 상용 데이터로 사용하지 않는다. 빈 ISBN 및 이미지 URL은 NULL로 변환한다. 중복·형식 오류 ISBN은 별도 API 요청으로 검증한다. 36,000원 교재 2개로 공개 목록의 동일 가격 정렬을 검증한다. 관리자 목록에서는 32,000원 교재 2개(Java 객체지향 프로그래밍, Docker 컨테이너 입문)도 검증한다. CSV는 직접 실행 가능한 SQL이 아니며 실제 테이블 확정 후 적재 방식에 맞춰 변환한다.

## 협의 필요

MySQL 버전(CHECK 적용 여부), 회원 PK 및 테이블명, 주문 연동, 리뷰 작성 조건, 삭제 정책, 카테고리 관리 방식, 재고 동시성 처리, 시간대 및 일시 자동 기록 방식은 공통 설계에 맞춰 확정한다.

교재명·저자·출판사는 모두 시연용 가상 설정이다. 판매 중 17개(재고 1~5권 3개 포함), 품절 2개, 판매 중지 1개(재고 12권)를 포함한다.
