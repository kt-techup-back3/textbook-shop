package com.stacktion.textbook.cart.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final MemberRepository memberRepository;
    private final BookRepository bookRepository;

    // 1. 장바구니 담기
    @Transactional
    public Long addCartItem(Long memberId, CartAddRequest request) {
        if (request.getQuantity() < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        Member member = memberRepository.findById(memberId)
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
                .filter(CartItemResponse::isAvailable)
                .mapToInt(CartItemResponse::getTotalPrice)
                .sum();

        return new CartResponse(cart.getId(), items, totalCartPrice);
    }

    // 3. 장바구니 수량 변경 (소유권 검증 포함)
    @Transactional
    public void updateItemQuantity(Long memberId, Long cartItemId, int quantity) {
        if (quantity < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        CartItem cartItem = getValidatedCartItem(memberId, cartItemId);
        validateStock(cartItem.getBook(), quantity);
        cartItem.updateQuantity(quantity);
    }

    // 4-1. 단건 삭제 (소유권 검증 포함)
    @Transactional
    public void deleteCartItem(Long memberId, Long cartItemId) {
        CartItem cartItem = getValidatedCartItem(memberId, cartItemId);
        cartItemRepository.delete(cartItem);
    }

    // 4-2. 선택 일괄 삭제 (소유권 검증 포함)
    @Transactional
    public void deleteCartItems(Long memberId, List<Long> cartItemIds) {
        List<CartItem> items = cartItemRepository.findAllById(cartItemIds);
        for (CartItem item : items) {
            if (!item.getCart().getMember().getId().equals(memberId)) {
                throw new CustomException(ErrorCode.FORBIDDEN);
            }
        }
        cartItemRepository.deleteAll(items);
    }

    // 4-3. 품절/판매종료 상품 전체 삭제 (쿠팡 화면 참고 기능)
    @Transactional
    public void deleteUnavailableItems(Long memberId) {
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null) {
            return;
        }
        List<CartItem> unavailableItems = cartItemRepository.findAllByCartId(cart.getId()).stream()
                .filter(item -> item.getBook().getStatus() != Book.Status.ON_SALE
                        || item.getBook().getStockQuantity() < item.getQuantity())
                .toList();
        cartItemRepository.deleteAll(unavailableItems);
    }

    // 5. [장바구니 -> 결제 진행] 선택 항목 유효성 검증 후 주문 데이터 반환
    public List<CartItemResponse> prepareCheckout(Long memberId, List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        List<CartItem> items = cartItemRepository.findAllById(cartItemIds);
        if (items.size() != cartItemIds.size()) {
            throw new CustomException(ErrorCode.CART_ITEM_NOT_FOUND);
        }

        for (CartItem item : items) {
            // 본인 장바구니 항목인지 검증
            if (!item.getCart().getMember().getId().equals(memberId)) {
                throw new CustomException(ErrorCode.FORBIDDEN);
            }
            // 결제 직전 품절 및 재고 재검증
            validateStock(item.getBook(), item.getQuantity());
        }

        return items.stream().map(CartItemResponse::new).toList();
    }

    // 6. [결제 완료 연동] 결제 완료된 교재 장바구니 비우기
    @Transactional
    public void clearCartItemsAfterPayment(Long memberId, List<Long> bookIds) {
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null || bookIds == null || bookIds.isEmpty()) {
            return;
        }
        List<CartItem> targetItems = cartItemRepository.findAllByCartId(cart.getId()).stream()
                .filter(item -> bookIds.contains(item.getBook().getId()))
                .toList();
        cartItemRepository.deleteAll(targetItems);
    }

    // 7. [결제 취소 연동] 주문 취소 시 장바구니 복원
    @Transactional
    public void restoreCartItemsAfterCancel(Long memberId, List<CartAddRequest> restoreRequests) {
        if (restoreRequests == null || restoreRequests.isEmpty()) {
            return;
        }
        for (CartAddRequest request : restoreRequests) {
            addCartItem(memberId, request);
        }
    }

    // 소유권 검증 공통 메서드 (남의 장바구니 항목 접근 시 FORBIDDEN 반환)
    private CartItem getValidatedCartItem(Long memberId, Long cartItemId) {
        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));

        if (!cartItem.getCart().getMember().getId().equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return cartItem;
    }

    // 판매 상태 및 재고 검증 공통 메서드
    private void validateStock(Book book, int requestQuantity) {
        if (book.getStatus() != Book.Status.ON_SALE) {
            throw new CustomException(ErrorCode.BOOK_NOT_ON_SALE);
        }
        if (requestQuantity > book.getStockQuantity()) {
            throw new CustomException(ErrorCode.OUT_OF_STOCK);
        }
    }

}
