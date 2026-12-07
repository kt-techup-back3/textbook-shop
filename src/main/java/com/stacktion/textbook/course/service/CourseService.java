package com.stacktion.textbook.course.service;

import java.util.List;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.course.dto.CourseBookResponse;
import com.stacktion.textbook.course.dto.CourseResponse;
import com.stacktion.textbook.course.repository.CourseBookRepository;
import com.stacktion.textbook.course.repository.CourseRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseService {

    private final CourseRepository courseRepository;
    private final CourseBookRepository courseBookRepository;

    // 공개 과정 목록 조회
    public List<CourseResponse> getCourses() {

        return courseRepository.findAllByActiveTrueOrderByIdAsc()
                .stream()
                .map(CourseResponse::from)
                .toList();
    }

    // 공개 과정별 교재 목록 조회
    public List<CourseBookResponse> getCourseBooks(Long courseId) {

        // 활성 과정 존재 여부 확인
        courseRepository.findByIdAndActiveTrue(courseId)
                .orElseThrow(
                        () -> new CustomException(
                                ErrorCode.COURSE_NOT_FOUND
                        )
                );

        // 판매 중지 교재를 제외하고 DTO로 변환
        return courseBookRepository.findPublicByCourseId(
                        courseId,
                        Book.Status.INACTIVE
                )
                .stream()
                .map(CourseBookResponse::from)
                .toList();
    }
}