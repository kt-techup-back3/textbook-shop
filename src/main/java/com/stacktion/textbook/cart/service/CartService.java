package com.stacktion.textbook.cart.service;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.entity.Cart;
import com.stacktion.textbook.cart.entity.CartItem;
import com.stacktion.textbook.cart.repository.CartItemRepository;
import com.stacktion.textbook.cart.repository.CartRepository;
import com.stacktion.textbook.global.exception.CustomException;
import com.stacktion.textbook.global.exception.ErrorCode;
import com.stacktion.textbook.member.entity.Member;
import com.stacktion.textbook.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final MemberRepository memberRepository;
    private final BookRepository bookRepository;

    // 1. 장바구니 담기 (이미 담긴 교재면 수량 합산)
    @Transactional
    public Long addCartItem(CartAddRequest request) {
        if (request.getQuantity() < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        Member member = memberRepository.findById(request.getMemberId())
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        Book book = bookRepository.findById(request.getBookId())
                .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));

        Cart cart = cartRepository.findByMemberId(member.getId())
                .orElseGet(() -> cartRepository.save(Cart.createCart(member)));

        CartItem cartItem = cartItemRepository.findByCartIdAndBookId(cart.getId(), book.getId())
                .orElse(null);

        if (cartItem != null) {
            validateStock(book, cartItem.getQuantity() + request.getQuantity());
            cartItem.addQuantity(request.getQuantity());
            return cartItem.getId();
        } else {
            validateStock(book, request.getQuantity());
            CartItem newCartItem = CartItem.createCartItem(cart, book, request.getQuantity());
            return cartItemRepository.save(newCartItem).getId();
        }
    }

    // 2. 내 장바구니 조회
    public CartResponse getCart(Long memberId) {
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null) {
            return new CartResponse(null, List.of(), 0);
        }

        List<CartItemResponse> items = cartItemRepository.findAllByCartId(cart.getId())
                .stream()
                .map(CartItemResponse::new)
                .toList();

        int totalCartPrice = items.stream()
                .mapToInt(CartItemResponse::getTotalPrice)
                .sum();

        return new CartResponse(cart.getId(), items, totalCartPrice);
    }

    // 3. 장바구니 수량 변경
    @Transactional
    public void updateItemQuantity(Long cartItemId, int quantity) {
        if (quantity < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));

        validateStock(cartItem.getBook(), quantity);
        cartItem.updateQuantity(quantity);
    }

    // 4-1. 장바구니 단건 삭제
    @Transactional
    public void deleteCartItem(Long cartItemId) {
        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        cartItemRepository.delete(cartItem);
    }

    // 4-2. 장바구니 선택 일괄 삭제
    @Transactional
    public void deleteCartItems(List<Long> cartItemIds) {
        List<CartItem> items = cartItemRepository.findAllById(cartItemIds);
        cartItemRepository.deleteAll(items);
    }

    // 재고 검증 공통 메서드
    private void validateStock(Book book, int requestQuantity) {
        if (requestQuantity > book.getStockQuantity()) {
            throw new CustomException(ErrorCode.OUT_OF_STOCK);
        }
    }
}
