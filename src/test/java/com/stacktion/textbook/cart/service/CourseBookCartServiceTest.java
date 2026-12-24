package com.stacktion.textbook.cart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.cart.dto.CourseBookCartResponse;
import com.stacktion.textbook.cart.entity.Cart;
import com.stacktion.textbook.cart.entity.CartItem;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.course.entity.Course;
import com.stacktion.textbook.course.entity.CourseBook;
import com.stacktion.textbook.course.repository.CourseBookRepository;
import com.stacktion.textbook.course.repository.CourseRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;

@ExtendWith(MockitoExtension.class)
class CourseBookCartServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private CourseBookRepository courseBookRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;

    @InjectMocks
    private CourseBookCartService courseBookCartService;

    // 테스트용 데이터
    private Member createMember() {

        Member member = Member.builder().email("test@stacktion.com").password("pw").name("홍길동").build();
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;

    }

    private Course createCourse() {

        Course course = new Course("백엔드 과정", "BACKEND", null, true);
        ReflectionTestUtils.setField(course, "id", 10L);

        return course;

    }

    private Book createBook(Long id, int stock, Book.Status status) {

        Book book = new Book("교재" + id, "저자", null, null, "BACKEND", null, 20000, stock, null, status);
        ReflectionTestUtils.setField(book, "id", id);
        return book;

    }

    private Cart createCart(Member member) {

        Cart cart = Cart.createCart(member);
        ReflectionTestUtils.setField(cart, "id", 100L);

        return cart;

    }

    // 테스트
    // 1. 판매 중인 교재를 모두 담고 bookId 목록을 돌려줌
    @Test
    @DisplayName("판매 중인 교재를 모두 담고 bookId 목록을 돌려줌")
    void addAllOnSaleBooks() {

        // given
        Member member = createMember();
        Course course = createCourse();
        Cart cart = createCart(member);
        Book book1 = createBook(1L, 10, Book.Status.ON_SALE);
        Book book2 = createBook(2L, 10, Book.Status.ON_SALE);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(courseBookRepository.findPublicByCourseId(10L, Book.Status.INACTIVE))
                .thenReturn(List.of(new CourseBook(course, book1, true), new CourseBook(course, book2, true)));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(any(), any())).thenReturn(Optional.empty());

        // when
        CourseBookCartResponse result = courseBookCartService.addCourseBooks(1L, 10L);

        // then
        assertThat(result.getAddedBookIds()).containsExactly(1L, 2L);
        assertThat(result.getSoldOutBookIds()).isEmpty();
        assertThat(result.getAlreadyInCartBookIds()).isEmpty();
        verify(cartItemRepository, times(2)).saveAndFlush(any(CartItem.class));

    }

    // 2. 품절 교재가 있다면 넘기고 장바구니에 담음
    @Test
    @DisplayName("품절 교재가 있다면 넘기고 장바구니에 담음")
    void skipsSoldOutBooks() {

        // given
        Member member = createMember();
        Course course = createCourse();
        Cart cart = createCart(member);
        Book book1 = createBook(1L, 10, Book.Status.ON_SALE);
        Book book2 = createBook(2L, 0, Book.Status.SOLD_OUT);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(courseBookRepository.findPublicByCourseId(10L, Book.Status.INACTIVE))
                .thenReturn(List.of(new CourseBook(course, book1, true), new CourseBook(course, book2, true)));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(any(), any())).thenReturn(Optional.empty());

        // when
        CourseBookCartResponse result = courseBookCartService.addCourseBooks(1L, 10L);

        // then
        assertThat(result.getAddedBookIds()).containsExactly(1L);
        assertThat(result.getSoldOutBookIds()).containsExactly(2L);
        assertThat(result.getAlreadyInCartBookIds()).isEmpty();
        verify(cartItemRepository, times(1)).saveAndFlush(any(CartItem.class));

    }

    // 3. 장바구니에 이미 있는 교재라면 넘김
    @Test
    @DisplayName("이미 장바구니에 있는 교재라면 넘김")
    void skipsPresentBooks() {

        // given
        Member member = createMember();
        Course course = createCourse();
        Cart cart = createCart(member);
        Book book1 = createBook(1L, 10, Book.Status.ON_SALE);
        Book book2 = createBook(2L, 10, Book.Status.ON_SALE);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(courseBookRepository.findPublicByCourseId(10L, Book.Status.INACTIVE))
                .thenReturn(List.of(new CourseBook(course, book1, true), new CourseBook(course, book2, true)));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(100L, 1L)).thenReturn(Optional.empty());
        when(cartItemRepository.findByCartIdAndBookId(100L, 2L))
                .thenReturn(Optional.of(CartItem.createCartItem(cart, book2, 1)));

        // when
        CourseBookCartResponse result = courseBookCartService.addCourseBooks(1L, 10L);

        // then
        assertThat(result.getAddedBookIds()).containsExactly(1L);
        assertThat(result.getSoldOutBookIds()).isEmpty();
        assertThat(result.getAlreadyInCartBookIds()).containsExactly(2L);
        verify(cartItemRepository, times(1)).saveAndFlush(any(CartItem.class));

    }

    // 4. 과정이 없으면 COURSE_NOT_FOUND 반환
    @Test
    @DisplayName("과정이 없으면 COURSE_NOT_FOUND 반환")
    void findNotCourse() {

        // given
        Member member = createMember();

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(999L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> courseBookCartService.addCourseBooks(1L, 999L)).isInstanceOfSatisfying(
                CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_FOUND));
        verify(cartItemRepository, never()).saveAndFlush(any());

    }

    // 5. 장바구니가 없다면 장바구니 생성
    @Test
    @DisplayName("장바구니가 없다면 장바구니 생성")
    void createCartWhenAbsent() {

        // given
        Member member = createMember();
        Course course = createCourse();
        Cart cart = createCart(member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());
        when(cartRepository.saveAndFlush(any(Cart.class))).thenReturn(cart);

        // when
        courseBookCartService.addCourseBooks(1L, 10L);

        // then
        verify(cartRepository, times(1)).saveAndFlush(any(Cart.class));
    }

    // 6. 회원이 없으면 MEMBER_NOT_FOUND 반환
    @Test
    @DisplayName("회원이 없으면 MEMBER_NOT_FOUND 반환")
    void findNotMember() {

        // given
        when(memberRepository.findById(999L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> courseBookCartService.addCourseBooks(999L, 10L)).isInstanceOfSatisfying(
                CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND));
        verify(cartItemRepository, never()).saveAndFlush(any());
    }

    // 7. 장바구니를 동시에 처음 만들다 충돌하면 CONCURRENT_UPDATE
    @Test
    @DisplayName("장바구니를 동시에 처음 만들다 unique 제약에 걸리면 CONCURRENT_UPDATE")
    void createCartConflict() {

        // given
        Member member = createMember();
        Course course = createCourse();

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());
        when(cartRepository.saveAndFlush(any(Cart.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        // when & then
        assertThatThrownBy(() -> courseBookCartService.addCourseBooks(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(ErrorCode.CONCURRENT_UPDATE));
    }

    // 8. 같은 교재를 동시에 처음 담다 충돌하면 CONCURRENT_UPDATE
    @Test
    @DisplayName("같은 교재를 동시에 처음 담다 충돌하면 CONCURRENT_UPDATE")
    void addCartItemConflict() {

        // given
        Member member = createMember();
        Course course = createCourse();
        Cart cart = createCart(member);
        Book book = createBook(1L, 10, Book.Status.ON_SALE);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(courseRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(course));
        when(courseBookRepository.findPublicByCourseId(10L, Book.Status.INACTIVE)).thenReturn(List.of(new CourseBook(course, book, true)));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(any(), any())).thenReturn(Optional.empty());
        when(cartItemRepository.saveAndFlush(any(CartItem.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        // when & then
        assertThatThrownBy(() -> courseBookCartService.addCourseBooks(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode())
                        .isEqualTo(ErrorCode.CONCURRENT_UPDATE));
    }
}