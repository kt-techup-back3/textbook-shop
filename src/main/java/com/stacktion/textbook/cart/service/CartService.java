package com.stacktion.textbook.cart.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stacktion.textbook.book.entity.Book;
import com.stacktion.textbook.book.repository.BookRepository;
import com.stacktion.textbook.cart.dto.CartAddRequest;
import com.stacktion.textbook.cart.dto.CartItemResponse;
import com.stacktion.textbook.cart.dto.CartResponse;
import com.stacktion.textbook.cart.dto.CartSummaryResponse;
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
        // (1) 교재 ID 는 꼭 있어야 하고, 수량은 1개 이상이어야 한다
        //     (Controller 의 @Valid 가 먼저 막지만, 다른 곳에서 이 메서드를 직접 불러도 안전하게)
        if (request == null || request.getBookId() == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        int quantity = request.getQuantity();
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
        Cart cart = findOrCreateCart(member);

        // (5) 이 교재가 이미 장바구니에 있는지 확인
        //     있으면 잠그고 읽는다 → 동시에 또 담는 요청은 기다렸다가 늘어난 수량을 보고 더한다
        CartItem cartItem = findCartItemForUpdate(cart.getId(), book.getId());

        if (cartItem != null) {
            // (5-1) 이미 있으면 → 기존 수량 + 새 수량 으로 재고 확인 후 수량 증가
            //       int 로 더하면 아주 큰 수량을 보냈을 때 음수로 넘쳐서 재고 검사를 통과해 버린다
            //       → long 으로 더해서 재고와 비교한다
            long newQuantity = (long) cartItem.getQuantity() + quantity;
            checkQuantityLimit(newQuantity);
            checkBookCanBuy(book, newQuantity);
            cartItem.addQuantity(quantity);
            // @Transactional 덕분에 save() 를 안 해도 변경된 수량이 DB에 자동 반영된다 (변경 감지)
            return cartItem.getId();
        }

        // (5-2) 없으면 → 최대 수량·재고 확인 후 새 항목 저장
        checkQuantityLimit(quantity);
        checkBookCanBuy(book, quantity);
        return saveNewCartItem(CartItem.createCartItem(cart, book, quantity)).getId();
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
            return new CartResponse(null, new ArrayList<>(), 0, CartSummaryResponse.empty());
        }

        // (2) 장바구니에 담긴 항목들 가져오기
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());

        // (3) 엔티티 → 응답 DTO 로 바꾸면서 총 금액 계산
        List<CartItemResponse> items = new ArrayList<>();
        int totalCartPrice = 0;
        int availableCount = 0;

        for (CartItem cartItem : cartItems) {
            CartItemResponse itemResponse = new CartItemResponse(cartItem);
            items.add(itemResponse);

            if (itemResponse.isAvailable()) {
                totalCartPrice += itemResponse.getTotalPrice();
                availableCount++;
            }
        }

        CartSummaryResponse summary = CartSummaryResponse.of(availableCount, totalCartPrice);
        return new CartResponse(cart.getId(), items, totalCartPrice, summary);
    }

    // =====================================================================
    // 2-1. 선택한 항목의 금액 요약
    //    - 화면에서 체크한 항목만 계산한다 (체크를 바꿀 때마다 호출)
    //    - 아무것도 선택하지 않으면 0원
    //    - 없는 항목이 섞이면 404, 남의 항목이면 403, 비어 있는(null) ID 가 섞이면 400
    //    - 구매할 수 없는 상품(품절·판매중지·재고부족)은 합계에서 뺀다
    // =====================================================================
    public CartSummaryResponse getCartSummary(Long memberId, List<Long> cartItemIds) {
        // (1) 선택한 게 없으면 0원
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            return CartSummaryResponse.empty();
        }

        // (2) 선택한 항목 가져오기 (중복 제거, 개수가 다르면 없는 항목이 섞여 있다는 뜻)
        List<Long> ids = toDistinctIds(cartItemIds);
        List<CartItem> cartItems = cartItemRepository.findAllById(ids);
        if (cartItems.size() != ids.size()) {
            throw new CustomException(ErrorCode.CART_ITEM_NOT_FOUND);
        }

        // (3) 내 항목인지 확인하면서 구매 가능한 상품만 더하기
        int totalProductPrice = 0;
        int itemCount = 0;
        for (CartItem cartItem : cartItems) {
            Long ownerId = cartItem.getCart().getMember().getId();
            if (!ownerId.equals(memberId)) {
                throw new CustomException(ErrorCode.FORBIDDEN);
            }

            CartItemResponse itemResponse = new CartItemResponse(cartItem);
            if (itemResponse.isAvailable()) {
                totalProductPrice += itemResponse.getTotalPrice();
                itemCount++;
            }
        }

        return CartSummaryResponse.of(itemCount, totalProductPrice);
    }

    // =====================================================================
    // 3. 장바구니 수량 변경
    //    - 내 장바구니 항목인지 확인한 뒤 수량을 "덮어쓴다"
    // =====================================================================
    @Transactional
    public void updateItemQuantity(Long memberId, Long cartItemId, int quantity) {
        // (1) 수량은 1개 이상, 교재당 최대 수량 이하여야 한다
        if (quantity < 1) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        checkQuantityLimit(quantity);

        // (2) 내 장바구니 항목인지 확인
        CartItem cartItem = findMyCartItem(memberId, cartItemId);

        // (3) 판매 중인지, 재고가 충분한지 확인
        checkBookCanBuy(cartItem.getBook(), quantity);

        // (4) 수량 변경 (변경 감지로 DB에 자동 반영)
        cartItem.updateQuantity(quantity);
    }

    // =====================================================================
    // 4-1. 장바구니 항목 1개 삭제
    // =====================================================================
    @Transactional
    public void deleteCartItem(Long memberId, Long cartItemId) {
        CartItem cartItem = findMyCartItem(memberId, cartItemId);
        cartItemRepository.delete(cartItem);
    }

    // =====================================================================
    // 4-2. 선택한 장바구니 항목 여러 개 삭제
    //    - 하나라도 남의 항목이거나 없는 항목이면 아무것도 지우지 않는다
    //    - 빈 목록이나 비어 있는 ID 가 섞이면 400, 같은 ID 가 여러 번 오면 한 번만 처리
    // =====================================================================
    @Transactional
    public void deleteCartItems(Long memberId, List<Long> cartItemIds) {
        List<Long> ids = toDistinctIds(cartItemIds);

        // (1) 먼저 전부 검사만 한다
        List<CartItem> deleteTargets = new ArrayList<>();
        for (Long cartItemId : ids) {
            CartItem cartItem = findMyCartItem(memberId, cartItemId);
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

    // =====================================================================
    // 5. [장바구니 → 결제 진행] 선택한 항목을 결제해도 되는지 확인
    //    - 선택한 항목이 하나도 없거나 비어 있는 ID 가 섞이면 400 (INVALID_INPUT)
    //    - 같은 ID 가 여러 번 오면 한 번만 처리 (중복 때문에 404 가 나지 않게)
    //    - 없는 항목이 섞여 있으면 404, 남의 항목이면 403
    //    - 결제 직전에 판매 중인지, 재고가 충분한지 다시 확인
    // =====================================================================
    public List<CartItemResponse> prepareCheckout(Long memberId, List<Long> cartItemIds) {
        // (1) 선택한 항목 목록 확인 (빈 목록·null 이면 에러, 중복은 제거)
        List<Long> ids = toDistinctIds(cartItemIds);

        // (2) 선택한 항목 한 번에 가져오기. 개수가 다르면 없는 항목이 섞여 있다는 뜻
        List<CartItem> cartItems = cartItemRepository.findAllById(ids);
        if (cartItems.size() != ids.size()) {
            throw new CustomException(ErrorCode.CART_ITEM_NOT_FOUND);
        }

        // (3) 항목마다 확인
        for (CartItem cartItem : cartItems) {
            // (3-1) 내 장바구니 항목인지
            Long ownerId = cartItem.getCart().getMember().getId();
            if (!ownerId.equals(memberId)) {
                throw new CustomException(ErrorCode.FORBIDDEN);
            }
            // (3-2) 지금도 살 수 있는 교재인지 (판매 중 + 재고)
            checkBookCanBuy(cartItem.getBook(), cartItem.getQuantity());
        }

        // (4) 엔티티 → 응답 DTO 로 바꿔서 돌려주기
        List<CartItemResponse> responses = new ArrayList<>();
        for (CartItem cartItem : cartItems) {
            responses.add(new CartItemResponse(cartItem));
        }
        return responses;
    }

    // =====================================================================
    // 6. [결제 완료 연동] 결제한 교재를 장바구니에서 지우기
    //    - 모의 결제(OrderPaymentService)가 성공하면 이 메서드를 부른다
    //    - 결제한 교재만 지우고, 나머지 교재는 그대로 둔다
    // =====================================================================
    @Transactional
    public void clearCartItemsAfterPayment(Long memberId, List<Long> bookIds) {
        // (1) 지울 교재가 없으면 할 일 없음
        if (bookIds == null || bookIds.isEmpty()) {
            return;
        }

        // (2) 장바구니가 없으면 지울 것도 없다
        Cart cart = cartRepository.findByMemberId(memberId).orElse(null);
        if (cart == null) {
            return;
        }

        // (3) 장바구니 항목 중에서 결제한 교재만 골라 담기
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());
        List<CartItem> deleteTargets = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Long bookId = cartItem.getBook().getId();
            if (bookIds.contains(bookId)) {
                deleteTargets.add(cartItem);
            }
        }

        // (4) 골라낸 항목 삭제
        cartItemRepository.deleteAll(deleteTargets);
    }

    // =====================================================================
    // [공통] 회원의 장바구니 찾기. 아직 없으면 새로 만든다
    //    - 같은 회원이 동시에 처음 담으면 장바구니가 두 개 만들어지려다 unique 제약에 걸린다
    //      → 500 대신 "다시 시도해 주세요"(409) 로 알려준다
    // =====================================================================
    private Cart findOrCreateCart(Member member) {
        Cart cart = cartRepository.findByMemberId(member.getId()).orElse(null);
        if (cart != null) {
            return cart;
        }
        try {
            return cartRepository.saveAndFlush(Cart.createCart(member));
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.CONCURRENT_UPDATE);
        }
    }

    // =====================================================================
    // [공통] 장바구니에서 이 교재 항목을 "잠그고" 찾기 (없으면 null)
    //    - 수량을 더하기 전에 잠가야 동시에 온 요청의 수량이 사라지지 않는다
    //    - 번호를 먼저 찾고, 있을 때만 잠근다
    //      (없는 항목을 바로 잠그면 MySQL 이 빈 자리를 잠가서 동시에 처음 담을 때 데드락이 날 수 있다)
    // =====================================================================
    private CartItem findCartItemForUpdate(Long cartId, Long bookId) {
        Long cartItemId = cartItemRepository.findIdByCartIdAndBookId(cartId, bookId).orElse(null);
        if (cartItemId == null) {
            return null;
        }
        return cartItemRepository.findByIdForUpdate(cartItemId).orElse(null);
    }

    // =====================================================================
    // [공통] 새 장바구니 항목 저장
    //    - 같은 교재를 동시에 처음 담으면 (장바구니, 교재) unique 제약에 걸린다
    //      → 500 대신 "다시 시도해 주세요"(409) 로 알려준다. 먼저 들어간 요청은 정상 저장된다
    // =====================================================================
    private CartItem saveNewCartItem(CartItem cartItem) {
        try {
            return cartItemRepository.saveAndFlush(cartItem);
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.CONCURRENT_UPDATE);
        }
    }

    // =====================================================================
    // [공통] 내 장바구니 항목 찾기
    //    - 항목이 없으면 404 (CART_ITEM_NOT_FOUND)
    //    - 다른 사람의 항목이면 403 (FORBIDDEN)
    // =====================================================================
    private CartItem findMyCartItem(Long memberId, Long cartItemId) {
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
    // =====================================================================
    // 7. [결제 취소 연동] 결제완료 주문을 취소하면 교재를 장바구니에 다시 담기
    //    - 주문 취소(OrderPaymentService.cancelOrder)가 부른다
    //    - 이미 장바구니에 있는 교재면 수량을 더한다
    //      (재고나 교재당 최대 수량보다 많아지면 둘 중 작은 수만큼만)
    //    - 판매중이 아니거나 재고가 0인 교재는 건너뛴다
    //      → 담기에 실패해도 주문 취소(재고 복구)는 그대로 성공해야 하므로 에러를 내지 않는다
    //    - 단, 같은 순간에 장바구니 담기와 부딪히면 409 (CONCURRENT_UPDATE)
    //      → 주문 취소도 함께 되돌아가므로(재고 그대로) 취소를 다시 누르면 된다
    // =====================================================================
    @Transactional
    public void restoreCartItemsAfterCancel(Long memberId, Map<Long, Integer> bookQuantities) {
        // (1) 다시 담을 교재가 없으면 할 일 없음
        if (bookQuantities == null || bookQuantities.isEmpty()) {
            return;
        }

        // (2) 회원 찾기 (없으면 에러)
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));

        // (3) 내 장바구니 찾기. 없으면 새로 만든다
        Cart cart = findOrCreateCart(member);

        // (4) 교재마다 다시 담기
        for (Map.Entry<Long, Integer> entry : bookQuantities.entrySet()) {
            Book book = bookRepository.findById(entry.getKey()).orElse(null);
            if (book == null || book.getStatus() != Book.Status.ON_SALE || book.getStockQuantity() < 1) {
                continue;   // 담을 수 없는 교재는 건너뛰기
            }

            CartItem cartItem = findCartItemForUpdate(cart.getId(), book.getId());
            // 다시 담을 수 있는 최대치 = 재고와 교재당 최대 수량 중 작은 값
            int maxQuantity = Math.min(book.getStockQuantity(), CartItem.MAX_QUANTITY_PER_BOOK);
            if (cartItem != null) {
                long sum = (long) cartItem.getQuantity() + entry.getValue();
                cartItem.updateQuantity((int) Math.min(sum, maxQuantity));
            } else {
                int quantity = Math.min(entry.getValue(), maxQuantity);
                saveNewCartItem(CartItem.createCartItem(cart, book, quantity));
            }
        }
    }

    // =====================================================================
    // [공통] 요청으로 받은 장바구니 항목 ID 목록 정리
    //    - 목록이 비었거나, 비어 있는(null) ID 가 섞이면 400 (INVALID_INPUT)
    //    - 같은 ID 가 여러 번 오면 한 번만 남긴다 (보낸 순서는 유지)
    // =====================================================================
    private List<Long> toDistinctIds(List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        Set<Long> distinctIds = new LinkedHashSet<>();
        for (Long id : cartItemIds) {
            if (id == null) {
                throw new CustomException(ErrorCode.INVALID_INPUT);
            }
            distinctIds.add(id);
        }
        return new ArrayList<>(distinctIds);
    }

    // =====================================================================
    // [공통] 교재당 최대 수량(10권)을 넘으면 400 (CART_QUANTITY_EXCEEDED)
    // =====================================================================
    private void checkQuantityLimit(long quantity) {
        if (quantity > CartItem.MAX_QUANTITY_PER_BOOK) {
            throw new CustomException(ErrorCode.CART_QUANTITY_EXCEEDED);
        }
    }

    private void checkBookCanBuy(Book book, long quantity) {
        if (book.getStatus() != Book.Status.ON_SALE) {
            throw new CustomException(ErrorCode.BOOK_NOT_ON_SALE);
        }
        if (quantity > book.getStockQuantity()) {
            throw new CustomException(ErrorCode.OUT_OF_STOCK);
        }
    }
}
