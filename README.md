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

## ✨ 핵심 기능

```
회원가입 → 로그인 → 과정별 교재 조회·검색 → 장바구니(+ 교재 세트 담기) → 주문 → 모의 결제 → 주문 취소
                                                                         + 리뷰·별점
```

| 기능 | 설명 |
| --- | --- |
| 🔐 회원 | 회원가입, 로그인(JWT), 관리자/일반 회원 권한 |
| 📖 교재 | 과정별 교재 목록, 상세 조회, 제목·저자·설명 검색, 페이징 |
| 🛒 장바구니 | 담기, 조회, 수량 변경, 삭제, 품절 상품 정리 |
| 🎁 교재 세트 | **과정별 교재 세트를 한 번의 요청으로 장바구니에 담기** |
| 📦 주문·결제 | 주문 생성, 재고 차감, 모의 결제, 주문 취소(재고 복구) |
| ⭐ 리뷰 | 별점 1~5, 평균 별점, **결제한 주문 상품에만 작성 가능** |
| 🛠️ 관리자 | 교재 등록·수정, 판매 상태 변경, 재고 추가·수정 |

## 👥 팀원

| 이름 | 역할 | 담당 |
| :---: | :---: | --- |
| [진형민](https://github.com/jinhyeongmin907-art) | 팀장 · PM | 회원가입 · 로그인(JWT) · 권한 · 입력값 검증 · 주문 생성 · 재고 차감 · 재고 동시성 / 일정 관리 · 기록 |
| 구용진 | 부팀장 · 아키텍처 | 공통 모듈 · ERD · GitHub 관리 · 교재 세트 담기 · 관리자 재고 추가·수정 |
| 박제민 | 장바구니 · 결제 | 장바구니 담기 · 조회 · 수량 변경 · 삭제 · 품절 상품 정리 · 모의 결제 · 주문 취소 |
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

## 📑 API 문서

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- 전체 API 명세: [docs/API.md](docs/API.md)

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
| 12/08 ~ 12/15 | 1차 개발: 회원·로그인, 교재, 장바구니 |
| 12/16 ~ 12/24 | 2차 개발: 주문·결제·취소, 리뷰, 교재 세트 |
| 01/04 ~ 01/07 | 통합 테스트, 문서 정리, 최종 발표 |
