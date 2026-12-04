package com.stacktion.textbook.cart.dto;

import com.stacktion.textbook.cart.entity.CartItem;
import lombok.Getter;

@Getter
public class CartItemResponse {

    private final Long cartItemId;
    private final Long bookId;
    private final String bookTitle;
    private final int price;
    private final int quantity;
    private final int totalPrice;

    public CartItemResponse(CartItem cartItem) {
        this.cartItemId = cartItem.getId();
        this.bookId = cartItem.getBook().getId();
        this.bookTitle = cartItem.getBook().getTitle();
        this.price = cartItem.getBook().getPrice();
        this.quantity = cartItem.getQuantity();
        this.totalPrice = this.price * this.quantity;
    }
}
