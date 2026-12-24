<div align="center">

# 📚 Stacktion Books

**수강생을 위한 교재 판매 서비스 백엔드 API**

과정별 교재를 찾고, 세트로 담고, 주문·결제·리뷰까지 한 번에

<br/>

![Java](https://img.shields.io/badge/Java_21-007396?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white)
![JPA](https://img.shields.io/badge/Spring_Data_JPA-59666C?style=for-the-badge&logo=hibernate&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
<br/>
![JWT](https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white)
![Swagger](https://img.shields.io/badge/Swagger-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)
![Postman](https://img.shields.io/badge/Postman-FF6C37?style=for-the-badge&logo=postman&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-02303A?style=for-the-badge&logo=gradle&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)

<br/>

[![CI](https://github.com/kt-techup-back3/textbook-shop/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/kt-techup-back3/textbook-shop/actions/workflows/ci.yml)

KT cloud TECH UP 백엔드 10월 개강반 · **3조 STACKTION** · 기본 프로젝트 (2026.12.02 ~ 2027.01.07)

</div>

---

## 📌 프로젝트 소개

| 항목 | 내용 |
| --- | --- |
| 한 줄 소개 | 수강생이 과정에 필요한 교재를 쉽게 찾고 주문하는 교재 판매 서비스 백엔드 API |
| 해결하려는 문제 | 주문·결제 과정에서 재고와 결제 데이터가 어긋나지 않는 안정적인 서버 |
| 타깃 사용자 | 교재를 사는 수강생, 교재를 등록·관리하는 관리자, 이 API를 사용하는 프론트엔드 개발자 |
| 차별점 | 과정별 교재 세트 담기 · 구매자만 작성하는 리뷰 · 재고 동시성 보장 · 표준화된 응답과 에러 코드 |

## 🏆 핵심 결과

> 같은 교재에 주문이 몰려도 **재고만큼만** 팔립니다.

| 확인한 것 | 결과 |
| --- | --- |
| 동시 주문 한계 테스트 (1,000 ~ 10,000명, 상황별 3회) | 24번 모두 **초과 판매 0건** |
| k6 API 부하 테스트 (3초 분산 접속, 시나리오별 5회) | 5,000명까지 모두 성공, 교재 1권당 초당 약 370건(로컬 PC 1대 기준), 초과 판매·서버 오류 0건 |
| 자동 테스트 (12/24) | JUnit **942개** 모두 통과 ([#89](https://github.com/kt-techup-back3/textbook-shop/pull/89) 병합 후) |
| 테스트 커버리지 (12/24, `57879de`) | 라인 **96.7%**, 분기 95% |
| E2E (Postman + Newman) | 검증 95개를 PR마다 CI에서 실행 |

측정 환경: 로컬 MySQL, PC 1대. 자세한 조건과 한계는 [ADR-001](docs/adr/ADR-001-stock-concurrency.md)에 있습니다.

## ✨ 핵심 기능

```
회원가입 → 로그인 → 과정별 교재 조회·검색 → 장바구니(+ 교재 세트 담기) → 주문 → 모의 결제 → 배송 → 리뷰·별점
```

| 기능 | 설명 |
| --- | --- |
| 🔐 회원 | 회원가입, 로그인(JWT), 관리자/일반 회원 권한 |
| 📖 교재 | 과정별 교재 목록, 상세 조회, 제목·저자·설명 검색, 페이징 |
| 🛒 장바구니 | 담기, 조회, 수량 변경, 삭제, 품절 상품 정리 |
| 🎁 교재 세트 | **과정별 교재 세트를 한 번의 요청으로 장바구니에 담기** |
| 📦 주문·결제 | 주문 생성, 재고 차감, 모의 결제, 주문 취소(재고·장바구니 복구) |
| ⏱️ 자동 취소 | **15분 안에 결제하지 않은 주문을 자동으로 취소하고 재고 복구** |
| 🚚 배송 | 배송 시작·완료 처리(관리자), 배송이 시작되면 취소 불가 |
| ⭐ 리뷰 | 별점 1~5, 평균 별점, **결제한 주문 상품에만 작성 가능** |
| 🛠️ 관리자 | 교재 등록·수정, 판매 상태 변경, 재고 추가·수정 |

### 주문 상태 흐름

```mermaid
stateDiagram-v2
    direction LR
    [*] --> 결제대기: 주문 (재고 차감)
    결제대기 --> 결제완료: 모의 결제
    결제완료 --> 배송중: 관리자가 배송 시작
    배송중 --> 배송완료
    결제대기 --> 취소: 직접 취소 또는 15분 초과
    결제완료 --> 취소: 환불
```

취소하면 재고가 돌아오고, 순서에 맞지 않는 요청은 409로 막습니다.

## 🧠 기술적 의사결정

### 1. 재고 동시성: 비관적 락

마지막 1권을 두 명이 동시에 주문하면 2권이 팔릴 수 있습니다. 세 방식을 직접 구현해 비교했습니다. (로컬 MySQL, 스레드 32개)

| 방식 | 100명 동시 주문 | 재시도 | 500명 동시 주문 |
| --- | --- | --- | --- |
| **비관적 락 (선택)** | 1.2초 | 0회 | 두 번 모두 약 6초 |
| 조건부 UPDATE | 1.2초 | 0회 | 6.3 ~ 9.8초 |
| 낙관적 락 | 7.9초 | 1,052회 | 재시도가 많아 제외 |

과정 시작 전에 같은 교재로 주문이 몰리는 서비스라, 충돌을 전제로 한 비관적 락을 골랐습니다. 락 대기는 최대 3초로 제한하고, 여러 교재는 ID 순서로 잠가 데드락을 막습니다. → [ADR-001](docs/adr/ADR-001-stock-concurrency.md)

### 2. 주문과 결제 트랜잭션 분리

한 번에 묶으면 결제가 끝날 때까지 재고가 잠깁니다. 주문에서 재고를 차감하고 결제는 따로 처리하며, 결제하지 않은 주문은 15분 뒤 자동으로 취소합니다. → [ADR-002](docs/adr/ADR-002-order-payment-transaction.md)

### 3. 구매자만 쓰는 리뷰

주문 상품 하나에 리뷰 하나를 기준으로 하고, 동시에 들어온 중복 등록은 DB 유니크 제약으로 막습니다.
주문을 취소하면 **보이는 곳에서만 빼고 데이터는 남깁니다.**

| 구분 | 주문을 취소한 뒤 |
| --- | --- |
| 공개 리뷰 목록 · 상세 조회 · 별점 | 제외 (실제로 산 사람의 평가만 반영) |
| 리뷰 데이터 · 본인 리뷰 목록 | 유지 (작성 기록 보존) |

## 🔧 문제 해결 기록

| 문제 | 원인 | 해결 |
| --- | --- | --- |
| 1만 명이 몰리면 일부 주문 실패 (서비스 직접 호출 한계 테스트) | DB 연결 10개를 나눠 써서 30초 대기 초과 | 원인과 한계를 측정해 기록, 빠른 안내(503)와 대기열을 다음 과제로 정함 |
| 장바구니에 동시에 담으면 수량이 사라짐 | 두 요청이 같은 수량을 읽고 덮어씀 | 담긴 항목을 잠근 뒤 수량을 더함 ([#81](https://github.com/kt-techup-back3/textbook-shop/pull/81)) |
| 동시에 처음 담으면 500 오류 | 유니크 제약 위반을 처리하지 않음 | 409와 재시도 안내로 변경 (일반 담기 [#73](https://github.com/kt-techup-back3/textbook-shop/pull/73), 취소 복원 [#81](https://github.com/kt-techup-back3/textbook-shop/pull/81), 세트 담기 [#87](https://github.com/kt-techup-back3/textbook-shop/pull/87)) |
| 결제하지 않은 주문이 재고를 계속 차지 | 주문할 때 재고를 차감하는 구조 | 15분 자동 취소 ([#77](https://github.com/kt-techup-back3/textbook-shop/pull/77)) |

## 👥 팀원

| 이름 | 역할 | 담당 |
| :---: | :---: | --- |
| [진형민](https://github.com/jinhyeongmin907-art) | 팀장 · PM | 회원가입 · 로그인(JWT) · 권한 · 입력값 검증 · 주문 생성 · 재고 차감 · 재고 동시성 · 결제대기 자동 취소 / 일정 관리 · 기록 |
| 구용진 | 부팀장 · 아키텍처 | 공통 모듈 · ERD · GitHub 관리 · 교재 세트 담기 · 관리자 재고 추가·수정 · Swagger 문서 구조 · CI · ArchUnit · JaCoCo · k6 부하 테스트 |
| 박제민 | 장바구니 · 결제 | 장바구니 담기 · 조회 · 수량 변경 · 삭제 · 품절 상품 정리 · 모의 결제 · 주문 취소 · 배송 상태 · 웹 화면(장바구니·주문) |
| 유하진 | 교재 · 리뷰 | 과정·교재 조회 · 검색 · 페이징 · 관리자 교재 등록 · 수정 · 판매 상태 변경 · 주문 조회 · 리뷰·별점 |

## 🏗️ 시스템 구조

```
Client (Postman · Swagger UI · 웹 화면)
        │  HTTP / JSON
        ▼
Controller   요청 받기 · 입력값 검증(@Valid)
        ▼
Service      비즈니스 로직 · 트랜잭션(@Transactional)
        ▼
Repository   Spring Data JPA
        ▼
MySQL
```

- **공통 모듈(global):** 공통 응답 `ApiResponse`, 전역 예외 처리 `GlobalExceptionHandler`, `ErrorCode`, Security·JWT 설정, Swagger 설정

## 🗂️ ERD

> <img src="docs/db/erd.png" alt="ERD"  width="800">

## 📑 문서

| 문서 | 내용 |
| --- | --- |
| Swagger UI | `http://localhost:8080/swagger-ui/index.html` (서버 실행 후) |
| [API 명세](docs/API.md) | 전체 API의 요청·응답·에러 코드 |
| [요구사항 명세서](docs/design/requirements.md) | 기능·비기능 요구사항과 확인 결과 |
| [인증·권한 설계](docs/design/auth-design.md) | JWT, 권한, 접근 규칙 |
| [사용자 시나리오](docs/design/user-scenario.md) | 회원가입부터 주문·결제·배송·리뷰까지 사용자 흐름과 예외 시나리오 |
| [주문 상태 전환](docs/design/order-state-transition.md) | 주문·배송 상태와 전환 조건, 금지 전환 |
| [ADR-001](docs/adr/ADR-001-stock-concurrency.md) | 재고 동시성 제어 방식 비교와 선택 |
| [ADR-002](docs/adr/ADR-002-order-payment-transaction.md) | 주문·결제 트랜잭션 범위와 롤백 기준 |
| [k6 실행 방법](k6/README.md) | 부하 테스트 준비와 실행 |

## ✅ 테스트

```bash
./gradlew test    # JUnit + ArchUnit (부하 테스트는 제외)
```

- **PR마다 CI가 자동 실행:** 빌드, JUnit, ArchUnit 구조 규칙 9개, Postman E2E(Newman)
- **동시성:** 동시 주문, 중복 결제·취소, 결제와 자동 취소가 겹치는 상황
- **리뷰 통합 테스트 6건:** 구매자만 작성, 중복·동시 등록 시 1건만 저장, 주문 취소 후 공개 조회·별점 제외와 원본 보존
- **보안:** 위조하거나 만료된 JWT는 모두 401
- **부하 테스트:** `@Tag("load")`가 붙은 테스트와 k6는 로컬에서 직접 실행

## 📁 폴더 구조

```
src/main/java/com/stacktion/textbook
 ├─ member     회원·인증
 ├─ book       교재·관리자 교재·재고
 ├─ course     과정·과정별 교재
 ├─ cart       장바구니 · 교재 세트 담기
 ├─ order      주문·결제
 ├─ review     리뷰·별점
 └─ global     공통 응답 · 예외 처리 · 설정
```

## 🚀 실행 방법

```bash
# 1. 저장소 받기
git clone https://github.com/kt-techup-back3/textbook-shop.git

# 2. MySQL에 데이터베이스 만들기
CREATE DATABASE textbook_shop;

# 3. src/main/resources/application-local.yml 에 DB 정보 입력 (Git에 올리지 않음)

# 4. 실행
./gradlew bootRun

# 5. 접속
#    웹 화면: http://localhost:8080/my-books.html
#    Swagger: http://localhost:8080/swagger-ui/index.html
```

## 🤝 협업 방식

- 브랜치: `main`(발표용) ← `develop`(통합) ← `feature/기능명`(개인 작업)
- 모든 코드는 **PR로만** develop에 합쳐요. 1명 이상 리뷰 후 병합
- 자세한 규칙은 👉 [docs/GUIDE.md](docs/GUIDE.md)

## 📅 일정

| 기간 | 목표 |
| --- | --- |
| 12/02 ~ 12/07 | 설계: 요구사항, ERD, API 명세, 계획서 제출 |
| 12/08 ~ 12/15 | 개발: 회원·로그인, 교재, 장바구니, 주문·결제·취소, 리뷰, 교재 세트 |
| 12/16 ~ 12/24 | 검증과 보완: 한계 테스트, 자동 취소, 배송 상태, CI·커버리지 |
| 01/04 ~ 01/07 | 최종 점검, 최종 발표 |
