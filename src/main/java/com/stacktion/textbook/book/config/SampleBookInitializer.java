package com.stacktion.textbook.book.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 서버가 켜질 때 STACKTION 샘플 교재 4권을 자동으로 넣어 줍니다.
 *
 * - 팀원 모두의 로컬 DB에 같은 교재가 보이도록 하기 위한 코드예요. (화면 시연용)
 * - 표지 이미지는 static/images 폴더에 있는 파일을 사용해요.
 * - 같은 제목의 교재가 이미 있으면 다시 넣지 않아요. (서버를 여러 번 켜도 중복 X)
 * - AdminAccountInitializer(관리자 계정 자동 생성)와 같은 방식이에요.
 */
@Slf4j
@Component                    // 스프링이 서버 켤 때 이 클래스를 자동으로 만들어요
@RequiredArgsConstructor      // final 필드(bookRepository)를 생성자로 자동 주입
public class SampleBookInitializer implements ApplicationRunner {
    // ApplicationRunner = "서버가 다 켜진 직후에 run()을 한 번 실행해 줘"라는 약속

    private final BookRepository bookRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        // Book 생성자 순서: 제목, 저자, 출판사, ISBN, 카테고리, 설명, 가격, 재고, 이미지, 상태
        // 설명의 """ ... """ 는 자바 텍스트 블록 = 여러 줄 글자를 그대로 쓰는 문법 (Java 15+)
        List<Book> samples = List.of(

                new Book("STACKTION INTRO - 웹 개발 첫걸음", "STACKTION", "STACKTION BOOKS",
                        null, "웹 개발",
                        """
                        코딩을 처음 시작하는 분을 위한 웹 개발 입문서입니다.

                        브라우저에 주소를 입력하면 어떤 일이 일어나는지, HTML·CSS·JavaScript가 각각 무슨 역할을 하는지 그림과 예제로 쉽게 설명합니다.

                        📌 이런 분께 추천해요
                        - 개발 공부를 어디서부터 시작할지 막막한 분
                        - 웹사이트가 어떻게 만들어지는지 궁금한 분""",
                        18000, 30, "/images/image_stacktion1.jpg", Book.Status.ON_SALE),

                new Book("STACKTION DB - 데이터베이스 설계 & SQL", "STACKTION", "STACKTION BOOKS",
                        null, "데이터베이스",
                        """
                        데이터베이스를 처음 배우는 분을 위한 DB 설계 & SQL 입문서입니다.

                        표(테이블)로 데이터를 정리하는 법부터 ERD 그리기, SELECT·JOIN 같은 SQL 문법까지 실제 쇼핑몰 예제로 한 단계씩 따라 합니다.

                        📌 이런 분께 추천해요
                        - SQL이 어렵게 느껴지는 분
                        - 내 서비스의 데이터 구조를 직접 설계해 보고 싶은 분""",
                        25000, 30, "/images/image_stacktion2.jpg", Book.Status.ON_SALE),

                new Book("STACKTION PROGRAMMING - 백엔드 개발 핵심 원리", "STACKTION", "STACKTION BOOKS",
                        null, "백엔드",
                        """
                        문법은 배웠지만 "좋은 코드"가 뭔지 궁금한 분을 위한 백엔드 기본기 교재입니다.

                        객체지향, 계층 구조(Controller·Service·Repository), 예외 처리, 테스트 코드까지 실무에서 꼭 쓰는 원리를 쉬운 비유로 풀어냅니다.

                        📌 이런 분께 추천해요
                        - 코드는 돌아가는데 왜 이렇게 짜야 하는지 모르겠는 분
                        - 백엔드 개발자를 목표로 기본기를 다지고 싶은 분""",
                        28000, 30, "/images/image_stacktion3.jpg", Book.Status.ON_SALE),

                new Book("스프링 부트 입문", "STACKTION", "STACKTION BOOKS",
                        null, "백엔드",
                        """
                        자바를 조금 아는 분이 스프링 부트로 첫 API 서버를 만들어 보는 입문서입니다.

                        프로젝트 생성부터 회원가입·로그인, 게시판 CRUD API까지 직접 만들며 스프링의 핵심 개념(의존성 주입, JPA)을 자연스럽게 익힙니다.

                        📌 이런 분께 추천해요
                        - 자바 문법 다음에 무엇을 공부할지 고민인 분
                        - 내 손으로 동작하는 서버를 만들어 보고 싶은 분""",
                        15000, 30, null, Book.Status.ON_SALE)   // 전용 표지 없음 → 화면에서 기본 표지 사용
        );

        // 지금 DB에 있는 교재 제목들 (중복 확인용)
        List<String> existingTitles = bookRepository.findAll().stream()
                .map(Book::getTitle)
                .toList();

        for (Book sample : samples) {
            if (existingTitles.contains(sample.getTitle())) {
                continue;   // 이미 있으면 건너뛰기
            }
            bookRepository.save(sample);
            log.info("[샘플 교재] '{}' 등록", sample.getTitle());
        }
    }
}