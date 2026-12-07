package com.stacktion.textbook.course.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.stacktion.textbook.course.entity.Course;
import com.stacktion.textbook.global.config.JpaAuditingConfig;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:coursetest;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(JpaAuditingConfig.class)
class CourseRepositoryTest {

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EntityManager entityManager;

    // 테스트용 과정 생성
    private Course createCourse(
            String name,
            String category,
            boolean active
    ) {
        return new Course(
                name,
                category,
                "테스트 과정 설명",
                active
        );
    }

    // 01. 과정 저장 및 ID 생성
    @Test
    @DisplayName("과정 저장 및 ID 생성")
    void saveCourse() {

        Course course = createCourse(
                "백엔드 개발 과정", "BACKEND", true
        );

        Course savedCourse =
                courseRepository.saveAndFlush(course);

        Long courseId = savedCourse.getId();

        assertThat(courseId).isNotNull();

        entityManager.clear();

        Course foundCourse = courseRepository.findById(courseId)
                .orElseThrow();

        assertThat(foundCourse.getName())
                .isEqualTo("백엔드 개발 과정");

        assertThat(foundCourse.getCategory())
                .isEqualTo("BACKEND");

        assertThat(foundCourse.getDescription())
                .isEqualTo("테스트 과정 설명");

        assertThat(foundCourse.isActive()).isTrue();
    }

    // 02. 생성 및 수정 시간 자동 기록
    @Test
    @DisplayName("과정 생성 및 수정 시간 자동 기록")
    void auditingFields() {

        Course savedCourse = courseRepository.saveAndFlush(
                createCourse(
                        "클라우드 과정", "CLOUD", true
                )
        );

        assertThat(savedCourse.getCreatedAt()).isNotNull();
        assertThat(savedCourse.getUpdatedAt()).isNotNull();
    }

    // 03. 활성 과정 목록 조회 및 ID 정렬
    @Test
    @DisplayName("활성 과정만 ID 오름차순으로 조회")
    void findsActiveCoursesOrderedById() {

        Course first = courseRepository.saveAndFlush(
                createCourse("백엔드 과정", "BACKEND", true)
        );

        courseRepository.saveAndFlush(
                createCourse("종료된 과정", "BACKEND", false)
        );

        Course second = courseRepository.saveAndFlush(
                createCourse("클라우드 과정", "CLOUD", true)
        );

        Course third = courseRepository.saveAndFlush(
                createCourse("인공지능 과정", "AI", true)
        );

        entityManager.clear();

        assertThat(
                courseRepository.findAllByActiveTrueOrderByIdAsc()
        )
                .extracting(Course::getId)
                .containsExactly(
                        first.getId(),
                        second.getId(),
                        third.getId()
                );
    }

    // 04. 활성 과정이 없으면 빈 목록 반환
    @Test
    @DisplayName("활성 과정이 없으면 빈 목록 반환")
    void returnsEmptyWhenAllCoursesInactive() {

        courseRepository.saveAndFlush(
                createCourse("종료 과정 A", "BACKEND", false)
        );

        courseRepository.saveAndFlush(
                createCourse("종료 과정 B", "CLOUD", false)
        );

        entityManager.clear();

        assertThat(
                courseRepository.findAllByActiveTrueOrderByIdAsc()
        ).isEmpty();
    }

    // 05. 활성 과정 ID 조회
    @Test
    @DisplayName("활성 과정은 ID로 조회 가능")
    void findsActiveCourseById() {

        Course savedCourse = courseRepository.saveAndFlush(
                createCourse("백엔드 과정", "BACKEND", true)
        );

        Long courseId = savedCourse.getId();

        entityManager.clear();

        assertThat(
                courseRepository.findByIdAndActiveTrue(courseId)
        ).isPresent();
    }

    // 06. 비활성 과정 조회 제외
    @Test
    @DisplayName("비활성 과정은 ID 조회에서 제외")
    void excludesInactiveCourseById() {

        Course savedCourse = courseRepository.saveAndFlush(
                createCourse("종료 과정", "BACKEND", false)
        );

        Long courseId = savedCourse.getId();

        entityManager.clear();

        assertThat(
                courseRepository.findByIdAndActiveTrue(courseId)
        ).isEmpty();
    }

    // 07. 존재하지 않는 과정 조회
    @Test
    @DisplayName("존재하지 않는 과정 ID는 빈 결과 반환")
    void returnsEmptyForMissingCourse() {

        assertThat(
                courseRepository.findByIdAndActiveTrue(
                        Long.MAX_VALUE
                )
        ).isEmpty();
    }

    // 08. 과정 비활성화 및 재활성화 반영
    @Test
    @DisplayName("과정 활성 상태 변경이 조회 결과에 반영")
    void reflectsCourseActiveStatusChanges() {

        Course course = courseRepository.saveAndFlush(
                createCourse("백엔드 과정", "BACKEND", true)
        );

        Long courseId = course.getId();

        course.deactivate();

        courseRepository.saveAndFlush(course);

        entityManager.clear();

        assertThat(
                courseRepository.findByIdAndActiveTrue(courseId)
        ).isEmpty();

        Course inactiveCourse = courseRepository.findById(courseId)
                .orElseThrow();

        inactiveCourse.activate();

        courseRepository.saveAndFlush(inactiveCourse);

        entityManager.clear();

        assertThat(
                courseRepository.findByIdAndActiveTrue(courseId)
        ).isPresent();
    }
}