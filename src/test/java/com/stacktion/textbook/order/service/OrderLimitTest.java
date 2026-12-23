package com.stacktion.textbook.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import com.stacktion.textbook.order.dto.OrderCreateRequest;
import com.stacktion.textbook.order.dto.OrderItemRequest;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 한계 찾기 테스트: 교재 1권에 1,000 → 3,000 → 5,000 → 10,000명이 "동시에" 주문하면 어디서 실패할까?
 * (실제 API 가 쓰는 🔒 비관적 락 주문으로 확인해요)
 *
 * OrderLoadTest 와 다른 점
 *  - OrderLoadTest: 스레드 32개가 나눠서 주문 (두 방식의 속도 비교용)
 *  - 이 테스트: 사람 수만큼 스레드를 만들어 한꺼번에 출발 (한계 찾기용)
 *
 * 무엇을 확인하나
 *  - 일부 주문이 시간 초과로 실패하는 것은 "한계"라서 테스트 실패로 보지 않고 숫자로 기록해요.
 *  - 대신 사람이 아무리 몰려도 재고는 정확해야 해요. (초과 판매 0건, 줄어든 재고 = 성공한 주문 수)
 *
 * 측정 결과 (12/23, 로컬 MySQL 8.0.46, DB 연결 10개, 연결 대기 최대 30초, 3회 측정)
 *  - 재고 충분: 성공한 주문 수 (1회 / 2회 / 3회)
 *       1,000명 →  1,000 /  1,000 /  1,000  (매번 전원 성공)
 *       3,000명 →  1,879 /  3,000 /  3,000  (1회차만 일부 실패)
 *       5,000명 →  1,922 /  5,000 /  5,000  (1회차만 일부 실패, 2·3회차는 약 28초로 30초 제한에 가까움)
 *      10,000명 →  1,540 /  2,420 /  3,993  (매번 일부 실패)
 *  - 실패는 모두 DB 연결 대기 30초 초과. 노트북 1대로 쟀고, 처리 속도에 따라 한계가 달라져요.
 *  - 품절 몰림(재고 100): 10,000명까지 매번 100명만 성공, 나머지는 재고 부족
 *  - 24번(8개 상황 × 3회) 모두 초과 판매 0건, 락 시간 초과 0건, 예상하지 못한 에러 0건
 *
 * ⚠️ 서버(Tomcat)를 거치지 않고 주문 서비스를 직접 불러요. API 전체 부하는 k6 로 따로 확인해요.
 * ⚠️ @Tag("load"): 오래 걸려서 GitHub CI 에서는 빼고, 이클립스에서 직접 실행해요.
 */
@Tag("load")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class OrderLimitTest {

    private static final String EMAIL_PREFIX = "orderlimit";
    private static final List<String> SUMMARY = new ArrayList<>();   // 마지막에 표로 한 번에 출력

    @Autowired
    private OrderService orderService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    private Long bookId;
    private final List<Long> memberIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        deleteTestData();   // 지난번 실행이 중간에 멈춰서 남은 데이터가 있으면 먼저 지워요
    }

    @AfterEach
    void cleanUp() {
        deleteTestData();
    }

    @AfterAll
    static void printSummary() {
        System.out.println();
        System.out.println("[한계] ===== 결과 모음 =====");
        SUMMARY.forEach(System.out::println);
        System.out.println("[한계] =====================");
    }

    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {1000, 3000, 5000, 10000})
    @Order(1)
    @DisplayName("📦 재고 충분 (재고 = 사람 수): 몇 명까지 전원 성공할까?")
    void enoughStock(int userCount) throws Exception {
        run("재고 충분", userCount, userCount);
    }

    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {1000, 3000, 5000, 10000})
    @Order(2)
    @DisplayName("🔥 품절 몰림 (재고 100): 아무리 몰려도 100권만 팔릴까?")
    void soldOutRush(int userCount) throws Exception {
        run("품절 몰림", 100, userCount);
    }

    /** 준비 → 동시에 주문 → 결과 기록 → 재고 정확성 확인 */
    private void run(String title, int stock, int userCount) throws Exception {
        prepare(stock, userCount);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        AtomicInteger connectionTimeout = new AtomicInteger();   // DB 연결을 기다리다 시간 초과
        AtomicInteger lockTimeout = new AtomicInteger();         // 재고 락을 기다리다 시간 초과
        AtomicInteger otherError = new AtomicInteger();
        ConcurrentLinkedQueue<Long> successMillis = new ConcurrentLinkedQueue<>();

        CountDownLatch ready = new CountDownLatch(userCount);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(userCount);

        List<Thread> threads = new ArrayList<>();
        for (Long memberId : memberIds) {
            Thread thread = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();   // 모두 준비될 때까지 출발선에서 기다려요
                    long begin = System.nanoTime();
                    orderService.createOrder(memberId,
                            new OrderCreateRequest(List.of(new OrderItemRequest(bookId, 1))));
                    successMillis.add((System.nanoTime() - begin) / 1_000_000);
                    success.incrementAndGet();
                } catch (CustomException e) {
                    if (e.getErrorCode() == ErrorCode.OUT_OF_STOCK) {
                        outOfStock.incrementAndGet();
                    } else {
                        countOther(otherError, e);
                    }
                } catch (PessimisticLockingFailureException e) {
                    lockTimeout.incrementAndGet();
                } catch (Throwable e) {
                    if (isConnectionTimeout(e)) {
                        connectionTimeout.incrementAndGet();
                    } else {
                        countOther(otherError, e);
                    }
                } finally {
                    done.countDown();
                }
            });
            thread.setDaemon(true);
            threads.add(thread);
        }

        long totalMillis;
        try {
            threads.forEach(Thread::start);
            assertThat(ready.await(120, TimeUnit.SECONDS)).as("모든 사람이 출발선에 섰는지").isTrue();
            long startedAt = System.nanoTime();
            start.countDown();   // 🏁 동시에 출발!
            assertThat(done.await(10, TimeUnit.MINUTES)).as("10분 안에 모든 주문이 끝났는지").isTrue();
            totalMillis = (System.nanoTime() - startedAt) / 1_000_000;
        } finally {
            // 시간 초과로 테스트가 실패해도, 남은 스레드를 멈춘 뒤에 데이터를 지우러 가요
            stopThreads(threads);
        }

        int leftStock = bookRepository.findById(bookId).orElseThrow().getStockQuantity();
        int savedOrders = countSavedOrders();
        int oversold = Math.max(0, savedOrders - stock);

        List<Long> sorted = new ArrayList<>(successMillis);
        sorted.sort(null);
        String line = String.format(
                "[한계] %s | %,d명 | 재고 %,d | 성공 %,d | 재고부족 %,d | DB연결 시간초과 %,d | 락 시간초과 %,d | 기타 %,d"
                        + " | 남은 재고 %,d | 초과 판매 %,d | 전체 %.1f초 | 성공 주문 대기: 중간 %.1f초, 최대 %.1f초",
                title, userCount, stock, success.get(), outOfStock.get(), connectionTimeout.get(),
                lockTimeout.get(), otherError.get(), leftStock, oversold, totalMillis / 1000.0,
                sorted.isEmpty() ? 0 : sorted.get(sorted.size() / 2) / 1000.0,
                sorted.isEmpty() ? 0 : sorted.get(sorted.size() - 1) / 1000.0);
        SUMMARY.add(line);
        System.out.println(line);

        // 시간 초과(한계)가 아닌, 예상하지 못한 에러는 없어야 해요
        assertThat(otherError.get()).as("예상하지 못한 에러").isZero();

        // 재고 정확성: 실패한 주문이 있어도 이 세 가지는 꼭 맞아야 해요
        assertThat(oversold).as("초과 판매").isZero();
        assertThat(savedOrders).as("DB에 저장된 주문 = 성공한 주문").isEqualTo(success.get());
        assertThat(leftStock).as("남은 재고 = 처음 재고 - 성공한 주문").isEqualTo(stock - success.get());
    }

    /** 아직 끝나지 않은 스레드에 중단 신호를 보내고, 모두 합쳐 최대 60초까지 끝나기를 기다려요 */
    private void stopThreads(List<Thread> threads) throws InterruptedException {
        threads.forEach(Thread::interrupt);   // 이미 끝난 스레드에는 아무 영향이 없어요
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        for (Thread thread : threads) {
            long leftMillis = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (leftMillis <= 0) {
                break;
            }
            thread.join(leftMillis);
        }
    }

    private void countOther(AtomicInteger otherError, Throwable e) {
        if (otherError.incrementAndGet() <= 3) {   // 처음 3개만 출력
            System.out.println("[한계-에러] " + e.getClass().getName() + " : " + e.getMessage());
        }
    }

    /** DB 연결(커넥션 풀)을 기다리다가 시간이 초과된 실패인지 */
    private boolean isConnectionTimeout(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLTransientConnectionException) {
                return true;
            }
        }
        return false;
    }

    /** 재고 stock개인 교재 1권 + 회원 userCount명 준비 */
    private void prepare(int stock, int userCount) throws Exception {
        if (SUMMARY.isEmpty()) {
            SUMMARY.add(environment());
        }
        bookId = bookRepository.save(new Book("한계 테스트 교재", "저자", "출판사", null,
                "IT", "설명", 10000, stock, null, null)).getId();

        List<Member> members = new ArrayList<>();
        for (int i = 0; i < userCount; i++) {
            members.add(Member.builder()
                    .email(EMAIL_PREFIX + i + "@test.com")
                    .password("pw")
                    .name("한계" + i)
                    .build());
        }
        memberRepository.saveAll(members).forEach(member -> memberIds.add(member.getId()));
    }

    /** 어떤 DB와 설정으로 쟀는지 (MySQL 인지 꼭 확인!) */
    private String environment() throws Exception {
        HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
        try (Connection connection = dataSource.getConnection()) {
            return String.format("[한계] 환경: %s %s | DB 연결 %d개 | 연결 대기 최대 %d초",
                    connection.getMetaData().getDatabaseProductName(),
                    connection.getMetaData().getDatabaseProductVersion(),
                    hikari.getMaximumPoolSize(), hikari.getConnectionTimeout() / 1000);
        }
    }

    private int countSavedOrders() {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from order_items where book_id = ?", Integer.class, bookId);
        return count == null ? 0 : count;
    }

    /** 이 테스트가 만든 데이터만 지워요 (내 DB에 있는 다른 데이터는 그대로!) */
    private void deleteTestData() {
        String testMembers = "(select id from members where email like '" + EMAIL_PREFIX + "%@test.com')";
        jdbcTemplate.update("delete from order_items where order_id in "
                + "(select order_id from orders where member_id in " + testMembers + ")");
        jdbcTemplate.update("delete from orders where member_id in " + testMembers);
        jdbcTemplate.update("delete from members where email like '" + EMAIL_PREFIX + "%@test.com'");
        if (bookId != null) {
            bookRepository.deleteById(bookId);
            bookId = null;
        }
        memberIds.clear();
    }
}
