package com.stacktion.textbook.cart.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CourseBookCartResponseTest {

    @Test
    @DisplayName("강좌에 등록된 교재가 없는지 확인")
    void absentBooksInCourse() {

        // given
        CourseBookCartResponse response = new CourseBookCartResponse(List.of(), List.of(), List.of());

        // when
        String message = response.createMessage();

        // then
        assertEquals("이 강좌에 등록된 교재가 없습니다.", message);
    }

    @Test
    @DisplayName("제외된 교재 없이 모두 담았을 때, 담은 권수 메시지만 나오는지")
    void addCartOnlyActiveBooks() {

        // given
        CourseBookCartResponse response = new CourseBookCartResponse(List.of(1L, 2L), List.of(), List.of());

        // when
        String message = response.createMessage();

        // then
        assertEquals("2권의 교재를 장바구니에 담았습니다.", message);
    }

    @Test
    @DisplayName("품절이거나 이미 담겨서 담을 교재가 없을 때")
    void outOfStockOrAlreadyInCart() {

        // given
        CourseBookCartResponse response = new CourseBookCartResponse(List.of(), List.of(1L), List.of(2L, 3L));

        // when
        String message = response.createMessage();

        // then
        assertEquals("담을 수 있는 교재가 없습니다. (품절 1권, 이미 담긴 교재 2권 제외)", message);
    }

    @Test
    @DisplayName("이미 담긴 교재는 없고 품절 교재가 있을 때 메시지가 제대로 나오는지")
    void addSoldOut() {

        // given
        CourseBookCartResponse response = new CourseBookCartResponse(List.of(1L, 2L), List.of(3L), List.of());

        // when
        String message = response.createMessage();

        // then
        assertEquals("2권의 교재를 장바구니에 담았습니다. (품절 1권, 이미 담긴 교재 0권 제외)", message);
    }

    @Test
    @DisplayName("품절 교재는 없고 이미 담긴 교재가 있을 때 메시지가 제대로 나오는지")
    void addAlreadyInCart() {

        // given
        CourseBookCartResponse response = new CourseBookCartResponse(List.of(1L, 2L), List.of(), List.of(3L));

        // when
        String message = response.createMessage();

        // then
        assertEquals("2권의 교재를 장바구니에 담았습니다. (품절 0권, 이미 담긴 교재 1권 제외)", message);
    }
}