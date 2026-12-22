package com.stacktion.textbook.cart.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.stacktion.textbook.cart.dto.CourseBookCartResponse;
import com.stacktion.textbook.cart.service.CourseBookCartService;
import com.stacktion.textbook.global.security.JwtTokenProvider;

@SpringBootTest
@AutoConfigureMockMvc
class CourseBookCartControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @MockitoBean private CourseBookCartService courseBookCartService;


    @Test
    @DisplayName("강좌에 연결된 교재가 장바구니에 잘 담겼는지 테스트")
    void courseBookCartSuccessfully() throws Exception {

        // given
        CourseBookCartResponse courseBookCartResponse = new CourseBookCartResponse(List.of(1L, 2L, 3L), List.of(4L, 5L), List.of(6L, 7L)); // 정상 3, 품절 2, 이미 담긴 교재 2
        when(courseBookCartService.addCourseBooks(10L, 1L)).thenReturn(courseBookCartResponse);
        String token = jwtTokenProvider.createToken(10L, "user@test.com", "USER");

        // when
        ResultActions result = mockMvc.perform(post("/api/cart-items/courses/1")
                                                .header("Authorization", "Bearer " + token));

        // then
        result.andExpect(status().isOk())
                                 .andExpect(jsonPath("$.success").value(true))
                                 .andExpect(jsonPath("$.message").value("3권의 교재를 장바구니에 담았습니다. (품절 2권, 이미 담긴 교재 2권 제외)"))
                                 .andExpect(jsonPath("$.data.addedBookIds.length()").value(3));
    }
}
