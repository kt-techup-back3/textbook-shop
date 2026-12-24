-- k6 주문 부하 테스트용 SQL (로컬 DB 전용)
-- 테스트 계정 k6@test.com 은 회원가입 API로 먼저 만들어 주세요 (k6/README.md 참고).
-- 테스트 교재는 author = 'k6' 로 구분해요.
-- MySQL Workbench는 Safe Updates 때문에 ②·③이 막힐 수 있어요. 먼저 SET SQL_SAFE_UPDATES = 0; 을 실행하세요.

-- ============================================================
-- ① 테스트 교재 만들기 (처음 한 번)
-- ============================================================
INSERT INTO books (title, author, category, price, stock_quantity, status, created_at, updated_at)
VALUES ('k6-재고충분-1', 'k6', '부하테스트', 10000, 10000, 'ON_SALE', NOW(), NOW()),
       ('k6-재고충분-2', 'k6', '부하테스트', 10000, 10000, 'ON_SALE', NOW(), NOW()),
       ('k6-재고충분-3', 'k6', '부하테스트', 10000, 10000, 'ON_SALE', NOW(), NOW()),
       ('k6-재고충분-4', 'k6', '부하테스트', 10000, 10000, 'ON_SALE', NOW(), NOW()),
       ('k6-재고충분-5', 'k6', '부하테스트', 10000, 10000, 'ON_SALE', NOW(), NOW()),
       ('k6-재고100-1',  'k6', '부하테스트', 10000, 100,   'ON_SALE', NOW(), NOW()),
       ('k6-재고100-2',  'k6', '부하테스트', 10000, 100,   'ON_SALE', NOW(), NOW()),
       ('k6-재고100-3',  'k6', '부하테스트', 10000, 100,   'ON_SALE', NOW(), NOW());

-- 교재 ID 확인 (k6 실행 때 BOOK_ID 로 사용)
SELECT book_id, title, stock_quantity, status FROM books WHERE author = 'k6' ORDER BY book_id;

-- ============================================================
-- ② k6 주문 삭제 (실행 사이마다)
--    주문을 지워도 재고는 돌아오지 않아요. ③도 같이 실행하세요.
-- ============================================================
START TRANSACTION;

DELETE r FROM reviews r
JOIN members m ON r.member_id = m.id
WHERE m.email = 'k6@test.com';

DELETE oi FROM order_items oi
JOIN orders o ON oi.order_id = o.order_id
JOIN members m ON o.member_id = m.id
WHERE m.email = 'k6@test.com';

DELETE o FROM orders o
JOIN members m ON o.member_id = m.id
WHERE m.email = 'k6@test.com';

COMMIT;

-- ============================================================
-- ③ 재고 복구 (실행 사이마다)
-- ============================================================
UPDATE books SET stock_quantity = 10000, status = 'ON_SALE'
WHERE author = 'k6' AND title LIKE 'k6-재고충분-%';

UPDATE books SET stock_quantity = 100, status = 'ON_SALE'
WHERE author = 'k6' AND title LIKE 'k6-재고100-%';

-- ============================================================
-- ④ 남은 재고 확인 (실행 후)
--    남은 재고 = 처음 재고 - order_success 이면 초과 판매 0건
-- ============================================================
SELECT book_id, title, stock_quantity, status FROM books WHERE author = 'k6' ORDER BY book_id;

-- ============================================================
-- ⑤ 측정을 마친 뒤 (선택)
--    교재를 지우지 않고 판매 중지로 바꿔서 목록에서 숨겨요.
--    결제대기 자동 취소를 다시 켜기 전에 ②를 먼저 실행하세요.
-- ============================================================
-- UPDATE books SET status = 'INACTIVE' WHERE author = 'k6';
