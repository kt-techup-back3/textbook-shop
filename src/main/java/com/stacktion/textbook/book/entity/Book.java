package com.stacktion.textbook.book.entity;

import com.stacktion.textbook.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "books")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Check(constraints = "price >= 0 AND stock_quantity >= 0 AND "
        + "(status = 'INACTIVE' "
        + "OR (status = 'ON_SALE' AND stock_quantity > 0) "
        + "OR (status = 'SOLD_OUT' AND stock_quantity = 0))")
public class Book extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "book_id")
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 100)
    private String author;

    @Column(length = 100)
    private String publisher;

    @Column(length = 13, unique = true)
    private String isbn;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(length = 4000)
    private String description;

    @Column(nullable = false)
    private int price;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Status status;

    // 낙관적 락용 버전 번호: 수정될 때마다 자동으로 +1 (주문 동시성용, 진형민 추가)
    @Version
    @org.hibernate.annotations.ColumnDefault("0")
    @Column(nullable = false)
    private long version;

    public enum Status {
        ON_SALE,
        SOLD_OUT,
        INACTIVE
    }

    // 교재 생성
    public Book(String title, String author, String publisher,
                String isbn, String category, String description,
                int price, int stockQuantity, String imageUrl,
                Status status) {

        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }

        if (stockQuantity < 0) {
            throw new IllegalArgumentException("재고는 0 이상이어야 합니다.");
        }

        this.title = title;
        this.author = author;
        this.publisher = publisher;
        this.isbn = isbn == null || isbn.isBlank() ? null : isbn;
        this.category = category;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.imageUrl = imageUrl;

        changeStatus(status);
    }

    // 교재 기본 정보 수정
    public void updateDetails(String title, String author, String publisher,
                              String isbn, String category, String description,
                              int price, String imageUrl) {

        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }

        this.title = title;
        this.author = author;
        this.publisher = publisher;
        this.isbn = isbn == null || isbn.isBlank() ? null : isbn;
        this.category = category;
        this.description = description;
        this.price = price;
        this.imageUrl = imageUrl;
    }

    // 재고 변경
    public void changeStock(int quantity) {

        if (quantity < 0) {
            throw new IllegalArgumentException("재고는 0 이상이어야 합니다.");
        }

        this.stockQuantity = quantity;
        syncStatus();
    }

    // 판매 상태 변경
    public void changeStatus(Status status) {

        if (status == null) {
            syncStatus();
            return;
        }

        if ((status == Status.ON_SALE && stockQuantity == 0)
                || (status == Status.SOLD_OUT && stockQuantity > 0)) {

            throw new IllegalArgumentException("재고와 판매 상태가 일치하지 않습니다.");
        }

        this.status = status;
    }

    // 판매 중지
    public void deactivate() {
        this.status = Status.INACTIVE;
    }

    // 재고에 따른 판매 상태 자동 동기화
    private void syncStatus() {

        if (status == Status.INACTIVE) {
            return;
        }

        this.status = stockQuantity > 0
                ? Status.ON_SALE
                : Status.SOLD_OUT;
    }
}