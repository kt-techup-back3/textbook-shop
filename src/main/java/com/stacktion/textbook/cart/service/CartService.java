package com.stacktion.textbook.cart.service;

import java.util.ArrayList;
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

/**
 * 장바구니 비즈니스 로직
 *
 * 기본 기능 : 1. 담기  2. 조회  3. 수량 변경  4. 삭제
 * 연동 기능 : 5~7 (결제 화면과 연결되는 기능)
 */
@Service
@RequiredArgsConstructor           // final 필드를 받는 생성자를 자동으로 만들어 준다 (의존성 주입)
@Transactional(readOnly = true)    // 기본은 "읽기 전용". DB를 바꾸는 메서드에만 @Transactional 을 따로 붙인다
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final MemberRepository memberRepository;
    private final BookRepository bookRepository;

    // =====================================================================
    // 1. 장바구니 담기
    //    - 같은 교재가 이미 담겨 있으면 수량만 더한다
    //    - 처음 담는 교재면 새 항목을 만든다
    // =====================================================================
    @Transactional
    public Long addCartItem(Long memberId, CartAddRequest request) {
        int quantity = request.getQuantity();

        // (1) 수량은 1개 이상이어야 한다
        if (quantity < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // (2) 회원 찾기 (없으면 에러)
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // (3) 교재 찾기 (없으면 에러)
        Book book = bookRepository.findById(request.getBookId())
                .orElseThrow(() -> new CustomException(ErrorCode.BOOK_NOT_FOUND));

        // (4) 내 장바구니 찾기. 아직 없으면 새로 만든다
        Cart cart = cartRepository.findByMemberId(member.getId()).orElse(null);
        if (cart == null) {
            cart = cartRepository.save(Cart.createCart(member));
        }

        // (5) 이 교재가 이미 장바구니에 있는지 확인
        CartItem cartItem = cartItemRepository.findByCartIdAndBookId(cart.getId(), book.getId())
                .orElse(null);

        if (cartItem != null) {
            // (5-1) 이미 있으면 → 기존 수량 + 새 수량 으로 재고 확인 후 수량 증가
            int newQuantity = cartItem.getQuantity() + quantity;
            validateStock(book, newQuantity);
            cartItem.addQuantity(quantity);
            // @Transactional 덕분에 save() 를 안 해도 변경된 수량이 DB에 자동 반영된다 (변경 감지)
            return cartItem.getId();
        }

        // (5-2) 없으면 → 재고 확인 후 새 항목 저장
        validateStock(book, quantity);
        CartItem newCartItem = CartItem.createCartItem(cart, book, quantity);
        CartItem savedCartItem = cartItemRepository.save(newCartItem);
        return savedCartItem.getId();
    }

    // =====================================================================
    // 2. 내 장바구니 조회
    //    - 장바구니가 없으면 빈 목록을 돌려준다
    //    - 총 금액은 "구매 가능한 상품"만 더한다
    // =====================================================================
    public CartResponse getCart(Long memberId) {
        // (1) 내 장바구니 찾기
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null) {
            return new CartResponse(null, new ArrayList<>(), 0);
        }

        // (2) 장바구니에 담긴 항목들 가져오기
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());

        // (3) 엔티티 → 응답 DTO 로 바꾸면서 총 금액 계산
        List<CartItemResponse> items = new ArrayList<>();
        int totalCartPrice = 0;

        for (CartItem cartItem : cartItems) {
            CartItemResponse itemResponse = new CartItemResponse(cartItem);
            items.add(itemResponse);

            if (itemResponse.isAvailable()) {
                totalCartPrice += itemResponse.getTotalPrice();
            }
        }

        return new CartResponse(cart.getId(), items, totalCartPrice);
    }

    // =====================================================================
    // 3. 장바구니 수량 변경
    //    - 내 장바구니 항목인지 확인한 뒤 수량을 "덮어쓴다"
    // =====================================================================
    @Transactional
    public void updateItemQuantity(Long memberId, Long cartItemId, int quantity) {
        // (1) 수량은 1개 이상이어야 한다
        if (quantity < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // (2) 내 장바구니 항목인지 확인
        CartItem cartItem = getValidatedCartItem(memberId, cartItemId);

        // (3) 판매 중인지, 재고가 충분한지 확인
        validateStock(cartItem.getBook(), quantity);

        // (4) 수량 변경 (변경 감지로 DB에 자동 반영)
        cartItem.updateQuantity(quantity);
    }

    // =====================================================================
    // 4-1. 장바구니 항목 1개 삭제
    // =====================================================================
    @Transactional
    public void deleteCartItem(Long memberId, Long cartItemId) {
        CartItem cartItem = getValidatedCartItem(memberId, cartItemId);
        cartItemRepository.delete(cartItem);
    }

    // =====================================================================
    // 4-2. 선택한 장바구니 항목 여러 개 삭제
    //    - 하나라도 남의 항목이거나 없는 항목이면 아무것도 지우지 않는다
    // =====================================================================
    @Transactional
    public void deleteCartItems(Long memberId, List<Long> cartItemIds) {
        // (1) 먼저 전부 검사만 한다
        List<CartItem> deleteTargets = new ArrayList<>();
        for (Long cartItemId : cartItemIds) {
            CartItem cartItem = getValidatedCartItem(memberId, cartItemId);
            deleteTargets.add(cartItem);
        }

        // (2) 검사를 모두 통과했으면 한 번에 삭제
        cartItemRepository.deleteAll(deleteTargets);
    }

    // =====================================================================
    // 4-3. 품절 / 판매종료 / 재고부족 상품 한 번에 삭제
    // =====================================================================
    @Transactional
    public void deleteUnavailableItems(Long memberId) {
        // (1) 장바구니가 없으면 지울 것도 없다
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null) {
            return;
        }

        // (2) 살 수 없는 상품만 골라 담기
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());
        List<CartItem> deleteTargets = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Book book = cartItem.getBook();
            boolean notOnSale = book.getStatus() != Book.Status.ON_SALE;
            boolean notEnoughStock = book.getStockQuantity() < cartItem.getQuantity();

            if (notOnSale || notEnoughStock) {
                deleteTargets.add(cartItem);
            }
        }

        // (3) 골라낸 상품 삭제
        cartItemRepository.deleteAll(deleteTargets);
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

    // =====================================================================
    // [공통] 내 장바구니 항목 찾기
    //    - 항목이 없으면 404 (CART_ITEM_NOT_FOUND)
    //    - 다른 사람의 항목이면 403 (FORBIDDEN)
    // =====================================================================
    private CartItem getValidatedCartItem(Long memberId, Long cartItemId) {
        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));

        Long ownerId = cartItem.getCart().getMember().getId();
        if (!ownerId.equals(memberId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return cartItem;
    }

    // =====================================================================
    // [공통] 이 교재를 원하는 수량만큼 살 수 있는지 확인
    //    - 판매 중이 아니면 409 (BOOK_NOT_ON_SALE)
    //    - 재고보다 많이 담으려 하면 409 (OUT_OF_STOCK)
    // =====================================================================
    private void validateStock(Book book, int quantity) {
        if (book.getStatus() != Book.Status.ON_SALE) {
            throw new CustomException(ErrorCode.BOOK_NOT_ON_SALE);
        }
        if (quantity > book.getStockQuantity()) {
            throw new CustomException(ErrorCode.OUT_OF_STOCK);
        }
    }
}
