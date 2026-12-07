package com.stacktion.textbook.course.entity;

import com.stacktion.textbook.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "courses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Course extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_id")
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(length = 4000)
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    // 과정 생성
    public Course(String name, String category,
                  String description, boolean active) {

        update(name, category, description);
        this.active = active;
    }

    // 과정 정보 수정
    public void update(String name, String category,
                       String description) {

        validate(name, category);

        this.name = name.strip();
        this.category = category.strip();
        this.description = description;
    }

    // 과정 비활성화
    public void deactivate() {
        this.active = false;
    }

    // 과정 활성화
    public void activate() {
        this.active = true;
    }

    // 과정 필수값 검증
    private static void validate(String name, String category) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("과정명은 필수입니다.");
        }

        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("과정 분류는 필수입니다.");
        }
    }
}