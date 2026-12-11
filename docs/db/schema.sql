-- 교재 판매 서비스 DB 스키마 
-- KT Cloud TECH UP 백엔드 3조
-- MySQL 8.0.16 이상 (CHECK 제약 적용 기준)
--
-- 주의: 아래 DROP 문은 기존 테이블과 데이터를 모두 삭제합니다.
--       로컬 개발 DB에서만 실행하세요.

CREATE DATABASE IF NOT EXISTS textbook_shop
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE textbook_shop;

-- 재실행용 (FK 참조 순서의 역순으로 삭제)
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS reviews;
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_items;
DROP TABLE IF EXISTS carts;
DROP TABLE IF EXISTS course_books;
DROP TABLE IF EXISTS books;
DROP TABLE IF EXISTS courses;
DROP TABLE IF EXISTS members;

-- 회원
CREATE TABLE members (
    id         BIGINT       NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '회원 ID',
    email      VARCHAR(100) NOT NULL UNIQUE COMMENT '이메일 (로그인 ID)',
    password   VARCHAR(255) NOT NULL COMMENT '비밀번호 (BCrypt 암호화)',
    name       VARCHAR(50)  NOT NULL COMMENT '이름',
    role       VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '권한 (USER, ADMIN)',
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '가입 일시',
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시'
);

-- 과정
CREATE TABLE courses (
    course_id   BIGINT        NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '과정 ID',
    name        VARCHAR(100)  NOT NULL COMMENT '과정명',
    category    VARCHAR(50)   NOT NULL COMMENT '과정 분류 (BACKEND, CLOUD, AI, FRONTEND, DATABASE, DEVOPS)',
    description VARCHAR(4000) COMMENT '과정 설명',
    is_active   BOOLEAN       NOT NULL DEFAULT TRUE COMMENT '활성 여부',
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시'
);

-- 교재
CREATE TABLE books (
    book_id        BIGINT        NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '교재 ID',
    title          VARCHAR(200)  NOT NULL COMMENT '교재명',
    author         VARCHAR(100)  NOT NULL COMMENT '저자',
    publisher      VARCHAR(100)  COMMENT '출판사',
    isbn           VARCHAR(13)   UNIQUE COMMENT 'ISBN-13, 하이픈 제외 13자리, 체크디지트 검증',
    category       VARCHAR(50)   NOT NULL COMMENT '교재 분류',
    description    VARCHAR(4000) COMMENT '교재 설명',
    price          INT           NOT NULL CHECK (price >= 0) COMMENT '원화 판매 가격',
    stock_quantity INT           NOT NULL CHECK (stock_quantity >= 0) COMMENT '재고 수량',
    image_url      VARCHAR(500)  COMMENT '표지 이미지 URL',
    status         VARCHAR(20)   NOT NULL COMMENT '판매 상태 (ON_SALE, SOLD_OUT, INACTIVE)',
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    version        BIGINT        NOT NULL DEFAULT 0 COMMENT '낙관적 락 버전',
    CONSTRAINT chk_books_status_stock CHECK (
        status = 'INACTIVE'
        OR (status = 'ON_SALE' AND stock_quantity > 0)
        OR (status = 'SOLD_OUT' AND stock_quantity = 0)
    )
);

-- 과정·교재 연결 (N:M)
CREATE TABLE course_books (
    course_id   BIGINT  NOT NULL COMMENT '과정 ID',
    book_id     BIGINT  NOT NULL COMMENT '교재 ID',
    is_required BOOLEAN NOT NULL DEFAULT FALSE COMMENT '필수 교재 여부',
    PRIMARY KEY (course_id, book_id),
    INDEX idx_course_books_book_id (book_id),
    CONSTRAINT fk_course_books_course FOREIGN KEY (course_id) REFERENCES courses (course_id),
    CONSTRAINT fk_course_books_book   FOREIGN KEY (book_id)   REFERENCES books (book_id)
);


-- 장바구니 (회원당 1개)
CREATE TABLE carts (
    cart_id    BIGINT    NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '장바구니 ID',
    member_id  BIGINT    NOT NULL UNIQUE COMMENT '회원 ID (1인 1장바구니)',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    CONSTRAINT fk_cart_member FOREIGN KEY (member_id) REFERENCES members (id)
);

-- 장바구니 상품
CREATE TABLE cart_items (
    cart_item_id BIGINT    NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '장바구니 상품 ID',
    cart_id      BIGINT    NOT NULL COMMENT '장바구니 ID',
    book_id      BIGINT    NOT NULL COMMENT '교재 ID',
    quantity     INT       NOT NULL CHECK (quantity >= 1) COMMENT '담은 수량',
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '담은 일시',
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    CONSTRAINT uq_cart_item_cart_book UNIQUE (cart_id, book_id),
    CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES carts (cart_id),
    CONSTRAINT fk_cart_item_book FOREIGN KEY (book_id) REFERENCES books (book_id)
);

-- 주문
CREATE TABLE orders (
    order_id    BIGINT      NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '주문 ID',
    member_id   BIGINT      NOT NULL COMMENT '회원 ID',
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING_PAYMENT' COMMENT '주문 상태 (PENDING_PAYMENT, PAID, CANCELLED)',
    total_price BIGINT      NOT NULL CHECK (total_price >= 0) COMMENT '총 금액',
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '주문 일시',
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '상태 변경 일시',
    CONSTRAINT fk_orders_member FOREIGN KEY (member_id) REFERENCES members (id)
);

-- 주문 상품
CREATE TABLE order_items (
    order_item_id BIGINT       NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '주문 상품 ID',
    order_id      BIGINT       NOT NULL COMMENT '주문 ID',
    book_id       BIGINT       NOT NULL COMMENT '교재 ID',
    quantity      INT          NOT NULL CHECK (quantity > 0) COMMENT '교재 수량',
    order_price   INT          NOT NULL CHECK (order_price >= 0) COMMENT '교재 가격',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (order_id),
    CONSTRAINT fk_order_items_book  FOREIGN KEY (book_id) REFERENCES books (book_id)
);

-- 리뷰
CREATE TABLE reviews (
    review_id     BIGINT        NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '리뷰 ID',
    book_id       BIGINT        NOT NULL COMMENT '교재 ID',
    member_id     BIGINT        NOT NULL COMMENT '회원 ID',
    order_item_id BIGINT        NOT NULL COMMENT '주문 상품 ID',
    rating        TINYINT       NOT NULL CHECK (rating BETWEEN 1 AND 5) COMMENT '평점 1~5',
    content       VARCHAR(4000) NOT NULL COMMENT '리뷰 내용',
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 일시',
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    CONSTRAINT uq_reviews_order_item UNIQUE (order_item_id),
    CONSTRAINT fk_reviews_book       FOREIGN KEY (book_id)       REFERENCES books (book_id),
    CONSTRAINT fk_reviews_member     FOREIGN KEY (member_id)     REFERENCES members (id),
    CONSTRAINT fk_reviews_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (order_item_id)
);


-- 결제
CREATE TABLE payments (
    payment_id BIGINT      NOT NULL PRIMARY KEY AUTO_INCREMENT COMMENT '결제 ID',
    order_id   BIGINT      NOT NULL UNIQUE COMMENT '주문 ID',
    amount     BIGINT      NOT NULL CHECK (amount >= 0) COMMENT '결제 금액',
    status     VARCHAR(20) NOT NULL DEFAULT 'PAID' COMMENT '결제 상태 (PAID, CANCELLED)',
    paid_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '결제 일시',
    updated_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (order_id)
);