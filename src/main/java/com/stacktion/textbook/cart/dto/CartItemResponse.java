package com.stacktion.textbook.cart.dto;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.cart.entity.CartItem;
import lombok.Getter;

@Getter
public class CartItemResponse {

    private final Long cartItemId;
    private final Long bookId;
    private final String bookTitle;
    private final String imageUrl;
    private final int price;
    private final int quantity;
    private final int totalPrice;
    private final boolean available; // 주문 가능 여부 (판매중 && 재고 >= 담은수량)
    private final String statusMessage; // 품절/판매중지 안내 문구

    public CartItemResponse(CartItem cartItem) {
        Book book = cartItem.getBook();
        this.cartItemId = cartItem.getId();
        this.bookId = book.getId();
        this.bookTitle = book.getTitle();
        this.imageUrl = book.getImageUrl();
        this.price = book.getPrice();
        this.quantity = cartItem.getQuantity();
        this.totalPrice = this.price * this.quantity;

        if (book.getStatus() != Book.Status.ON_SALE) {
            this.available = false;
            this.statusMessage = "판매 종료/품절 상품";
        } else if (book.getStockQuantity() < cartItem.getQuantity()) {
            this.available = false;
            this.statusMessage = "재고 부족 (남은 재고: " + book.getStockQuantity() + "권)";
        } else {
            this.available = true;
            this.statusMessage = "구매 가능";
        }
    }
}
