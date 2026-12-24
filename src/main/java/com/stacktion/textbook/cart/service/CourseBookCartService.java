package com.stacktion.textbook.cart.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseBookCartService {

    private final CourseRepository courseRepository; // 과정 확인
    private final CourseBookRepository courseBookRepository; // 교재 확인
    private final MemberRepository memberRepository; // 회원 확인
    private final CartRepository cartRepository; // 장바구니 확인
    private final CartItemRepository cartItemRepository; // 장바구니에 담긴 교재 확인

    @Transactional
    public CourseBookCartResponse addCourseBooks(Long memberId, Long courseId) {

        // 회원 ID 확인
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // 과정 ID 확인
        Course course = courseRepository.findByIdAndActiveTrue(courseId)
                .orElseThrow(() -> new CustomException(ErrorCode.COURSE_NOT_FOUND));

        // 과정과 연관된 책 찾기
        List<CourseBook> courseBooks = courseBookRepository.findPublicByCourseId(course.getId(), Book.Status.INACTIVE);

        // 장바구니 조회, 없다면 새로운 장바구니 생성
        Cart cart = findOrCreateCart(member);

        // 장바구니에 교재 추가
        List<Long> addedBookIds = new ArrayList<>();
        List<Long> soldOutBookIds = new ArrayList<>();
        List<Long> alreadyInCartBookIds = new ArrayList<>();

        for (CourseBook courseBook : courseBooks) {
            Book book = courseBook.getBook();

            // 판매 중인 교재가 아니라면 품절 목록에 기록 후 넘김
            if (book.getStatus() != Book.Status.ON_SALE) {
                soldOutBookIds.add(book.getId());
                continue;
            }

            // 이미 장바구니에 존재하는 교재라면 기록 후 넘김
            if (cartItemRepository.findByCartIdAndBookId(cart.getId(), book.getId()).isPresent()) {
                alreadyInCartBookIds.add(book.getId());
                continue;
            }

            CartItem cartItem = CartItem.createCartItem(cart, book, 1);
            saveNewCartItem(cartItem);
            addedBookIds.add(book.getId());

        }

        return new CourseBookCartResponse(addedBookIds, soldOutBookIds, alreadyInCartBookIds);

    }

    // 장바구니 찾기, 없으면 새로 만들기
    // 같은 회원이 동시에 처음 담으면 장바구니가 두 개 만들어지려다 unique 제약에 걸린다 → 409
    private Cart findOrCreateCart(Member member) {
        Cart cart = cartRepository.findByMemberId(member.getId()).orElse(null);
        if (cart != null) {
            return cart;
        }

        try {
            return cartRepository.saveAndFlush(Cart.createCart(member));
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.CONCURRENT_UPDATE);
        }
    }

    // 장바구니 항목 저장
    // 같은 교재를 동시에 처음 담으면 (장바구니, 교재) unique 제약에 걸린다 → 409
    private void saveNewCartItem(CartItem cartItem) {
        try {
            cartItemRepository.saveAndFlush(cartItem);
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.CONCURRENT_UPDATE);
        }
    }
}

