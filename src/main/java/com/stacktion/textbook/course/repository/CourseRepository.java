package com.stacktion.textbook.course.repository;

import com.stacktion.textbook.course.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    // 활성 과정 목록 조회
    List<Course> findAllByActiveTrueOrderByIdAsc();

    // 활성 과정 단건 조회
    Optional<Course> findByIdAndActiveTrue(Long id);
}