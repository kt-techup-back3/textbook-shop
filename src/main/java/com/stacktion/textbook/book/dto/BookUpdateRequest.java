package com.stacktion.textbook.book.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

import com.stacktion.textbook.book.validation.HttpUrl;
import com.stacktion.textbook.book.validation.Isbn13;
import com.stacktion.textbook.book.validation.ValidBookUpdate;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.Getter;

// PATCH 요청에서 필드 생략과 명시적 null을 구분하기 위해
// 일반 클래스와 입력 여부 플래그를 사용한다.
@Getter
@ValidBookUpdate
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.NONE,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE,
        setterVisibility = JsonAutoDetect.Visibility.NONE
)
public class BookUpdateRequest {

    @Size(max = 200, message = "교재명은 200자 이하여야 합니다.")
    private String title;

    @Size(max = 100, message = "저자는 100자 이하여야 합니다.")
    private String author;

    @Size(max = 100, message = "출판사는 100자 이하여야 합니다.")
    private String publisher;

    @Isbn13
    private String isbn;

    @Size(max = 50, message = "카테고리는 50자 이하여야 합니다.")
    private String category;

    @Size(max = 4000, message = "설명은 4000자 이하여야 합니다.")
    private String description;

    @Min(value = 0, message = "가격은 0 이상이어야 합니다.")
    private Integer price;

    @HttpUrl
    @Size(max = 500, message = "이미지 URL은 500자 이하여야 합니다.")
    private String imageUrl;

    // 내부 입력 여부 추적 필드
    @Schema(hidden = true)
    private boolean titleProvided;

    @Schema(hidden = true)
    private boolean authorProvided;

    @Schema(hidden = true)
    private boolean publisherProvided;

    @Schema(hidden = true)
    private boolean isbnProvided;

    @Schema(hidden = true)
    private boolean categoryProvided;

    @Schema(hidden = true)
    private boolean descriptionProvided;

    @Schema(hidden = true)
    private boolean priceProvided;

    @Schema(hidden = true)
    private boolean imageUrlProvided;

    @JsonSetter(value = "title", nulls = Nulls.SET)
    public void setTitle(String title) {
        this.title = title;
        this.titleProvided = true;
    }

    @JsonSetter(value = "author", nulls = Nulls.SET)
    public void setAuthor(String author) {
        this.author = author;
        this.authorProvided = true;
    }

    @JsonSetter(value = "publisher", nulls = Nulls.SET)
    public void setPublisher(String publisher) {
        this.publisher = publisher;
        this.publisherProvided = true;
    }

    @JsonSetter(value = "isbn", nulls = Nulls.SET)
    public void setIsbn(String isbn) {
        this.isbn = isbn;
        this.isbnProvided = true;
    }

    @JsonSetter(value = "category", nulls = Nulls.SET)
    public void setCategory(String category) {
        this.category = category;
        this.categoryProvided = true;
    }

    @JsonSetter(value = "description", nulls = Nulls.SET)
    public void setDescription(String description) {
        this.description = description;
        this.descriptionProvided = true;
    }

    @JsonSetter(value = "price", nulls = Nulls.SET)
    public void setPrice(Integer price) {
        this.price = price;
        this.priceProvided = true;
    }

    @JsonSetter(value = "imageUrl", nulls = Nulls.SET)
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
        this.imageUrlProvided = true;
    }

    // 수정 대상이 아닌 필드 및 내부 플래그 입력 차단
    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {

        throw new IllegalArgumentException(
                "수정할 수 없는 필드입니다: " + name
        );
    }

    // 하나 이상의 수정 항목이 입력되었는지 확인
    public boolean hasUpdate() {

        return titleProvided
                || authorProvided
                || publisherProvided
                || isbnProvided
                || categoryProvided
                || descriptionProvided
                || priceProvided
                || imageUrlProvided;
    }
}
