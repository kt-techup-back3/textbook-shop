package com.stacktion.textbook.cart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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

/**
 * 장바구니 서비스 테스트
 *
 * - DB 없이 돌아가는 테스트입니다. (Mockito 가 Repository 를 "가짜"로 만들어 줌)
 * - when(...).thenReturn(...) : "가짜 Repository 가 이렇게 대답해라" 라고 미리 정해 두는 것
 * - verify(...)               : "이 메서드가 실제로 불렸는지" 확인하는 것
 *
 * 테스트 순서
 *   1. 담기   2. 조회   3. 수량 변경   4-1. 1개 삭제   4-2. 선택 삭제   4-3. 품절·판매중지 삭제
 *   5. 결제 진행 전 확인   6. 결제 완료 후 비우기
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private BookRepository bookRepository;

    @InjectMocks   // 위의 가짜 Repository 4개를 넣어서 진짜 CartService 를 만든다
    private CartService cartService;

    // =====================================================================
    // 테스트용 데이터 만드는 도우미 메서드
    //   - 엔티티의 id 는 원래 DB 가 넣어 주므로, 테스트에서는 ReflectionTestUtils 로 직접 넣는다
    // =====================================================================

    private Member createMember(Long id) {
        Member member = Member.builder()
                .email("member" + id + "@test.com")
                .password("encoded-password")
                .name("회원" + id)
                .build();
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    // 판매 상태(status)를 직접 정해서 교재를 만든다
    //   - ON_SALE  : 재고가 1 이상이어야 한다
    //   - SOLD_OUT : 재고가 0 이어야 한다
    //   - INACTIVE : 재고와 상관없음 (판매 중지)
    private Book createBook(Long id, int price, int stockQuantity, Book.Status status) {
        Book book = new Book(
                "교재" + id, "저자", "출판사", null, "BACKEND", "설명",
                price, stockQuantity, null, status);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }

    private Cart createCart(Long id, Member member) {
        Cart cart = Cart.createCart(member);
        ReflectionTestUtils.setField(cart, "id", id);
        return cart;
    }

    private CartItem createCartItem(Long id, Cart cart, Book book, int quantity) {
        CartItem cartItem = CartItem.createCartItem(cart, book, quantity);
        ReflectionTestUtils.setField(cartItem, "id", id);
        return cartItem;
    }

    // CartAddRequest 에는 setter 가 없어서 ReflectionTestUtils 로 값을 넣는다
    private CartAddRequest createAddRequest(Long bookId, int quantity) {
        CartAddRequest request = new CartAddRequest();
        ReflectionTestUtils.setField(request, "bookId", bookId);
        ReflectionTestUtils.setField(request, "quantity", quantity);
        return request;
    }

    // 예외가 났을 때 어떤 ErrorCode 인지 꺼내는 도우미
    private ErrorCode errorCodeOf(Throwable e) {
        return ((CustomException) e).getErrorCode();
    }

    // =====================================================================
    // 1. 장바구니 담기
    // =====================================================================

    @Test
    @DisplayName("담기: 처음 담는 교재면 새 항목을 저장한다")
    void addCartItem_newBook() {
        // given (준비)
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 5, Book.Status.ON_SALE);
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());
        // save 가 불리면 id 를 붙여서 그대로 돌려준다 (DB 가 id 를 붙여 주는 것 흉내)
        when(cartItemRepository.saveAndFlush(any(CartItem.class))).thenAnswer(invocation -> {
            CartItem saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 500L);
            return saved;
        });

        // when (실행)
        Long cartItemId = cartService.addCartItem(1L, createAddRequest(10L, 2));

        // then (확인)
        assertThat(cartItemId).isEqualTo(500L);
        verify(cartItemRepository).saveAndFlush(any(CartItem.class));
    }

    @Test
    @DisplayName("담기: 장바구니가 아직 없으면 장바구니부터 만든다")
    void addCartItem_createCartFirst() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 5, Book.Status.ON_SALE);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());   // 장바구니 없음
        when(cartRepository.saveAndFlush(any(Cart.class))).thenAnswer(invocation -> {
            Cart saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());
        when(cartItemRepository.saveAndFlush(any(CartItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.addCartItem(1L, createAddRequest(10L, 1));

        verify(cartRepository).saveAndFlush(any(Cart.class));
    }

    @Test
    @DisplayName("담기: 이미 담긴 교재면 새로 만들지 않고 수량만 더한다")
    void addCartItem_sameBook_addQuantity() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 5, Book.Status.ON_SALE);
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, book, 2);   // 이미 2개 담겨 있음

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.of(500L));
        when(cartItemRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(cartItem));

        Long cartItemId = cartService.addCartItem(1L, createAddRequest(10L, 1));

        assertThat(cartItemId).isEqualTo(500L);
        assertThat(cartItem.getQuantity()).isEqualTo(3);           // 2 + 1 = 3
        verify(cartItemRepository, never()).saveAndFlush(any(CartItem.class));
    }

    @Test
    @DisplayName("담기: 수량이 0 이면 400 INVALID_INPUT")
    void addCartItem_zeroQuantity() {
        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 0)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    @DisplayName("담기: 없는 교재면 404 BOOK_NOT_FOUND")
    void addCartItem_bookNotFound() {
        when(memberRepository.findById(1L)).thenReturn(Optional.of(createMember(1L)));
        when(bookRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(999L, 1)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.BOOK_NOT_FOUND));
    }

    @Test
    @DisplayName("담기: 품절 교재면 409 BOOK_NOT_ON_SALE")
    void addCartItem_soldOutBook() {
        Member member = createMember(1L);
        Book soldOutBook = createBook(10L, 20000, 0, Book.Status.SOLD_OUT);
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(soldOutBook));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 1)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.BOOK_NOT_ON_SALE));
    }

    @Test
    @DisplayName("담기: 판매 중지 교재면 409 BOOK_NOT_ON_SALE")
    void addCartItem_inactiveBook() {
        Member member = createMember(1L);
        Book inactiveBook = createBook(10L, 20000, 5, Book.Status.INACTIVE);
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(inactiveBook));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 1)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.BOOK_NOT_ON_SALE));
    }

    @Test
    @DisplayName("담기: 이미 담긴 수량 + 새 수량이 재고보다 많으면 409 OUT_OF_STOCK")
    void addCartItem_sumOverStock() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 3, Book.Status.ON_SALE);   // 재고 3권
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, book, 2);      // 이미 2권

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.of(500L));
        when(cartItemRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(cartItem));

        // 2 + 2 = 4권 → 재고 3권보다 많다
        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 2)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.OUT_OF_STOCK));
        assertThat(cartItem.getQuantity()).isEqualTo(2);              // 수량은 그대로
    }

    // =====================================================================
    // 2. 장바구니 조회
    // =====================================================================

    @Test
    @DisplayName("조회: 장바구니가 없으면 빈 목록과 총액 0 을 돌려준다")
    void getCart_noCart() {
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());

        CartResponse response = cartService.getCart(1L);

        assertThat(response.getItems()).isEmpty();
        assertThat(response.getTotalCartPrice()).isZero();
    }

    @Test
    @DisplayName("조회: 총액은 구매 가능한 상품만 더한다 (품절 상품은 빠짐)")
    void getCart_totalOnlyAvailable() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        Book onSaleBook = createBook(10L, 20000, 5, Book.Status.ON_SALE);
        Book soldOutBook = createBook(11L, 30000, 0, Book.Status.SOLD_OUT);

        List<CartItem> cartItems = new ArrayList<>();
        cartItems.add(createCartItem(500L, cart, onSaleBook, 2));    // 20000 x 2 = 40000
        cartItems.add(createCartItem(501L, cart, soldOutBook, 1));   // 품절 → 총액에서 빠짐

        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(100L)).thenReturn(cartItems);

        CartResponse response = cartService.getCart(1L);

        assertThat(response.getItems()).hasSize(2);
        assertThat(response.getTotalCartPrice()).isEqualTo(40000);
        assertThat(response.getItems().get(1).isAvailable()).isFalse();
    }

    // =====================================================================
    // 3. 수량 변경
    // =====================================================================

    @Test
    @DisplayName("수량 변경: 내 항목이면 수량을 덮어쓴다")
    void updateItemQuantity_success() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        Book book = createBook(10L, 20000, 10, Book.Status.ON_SALE);
        CartItem cartItem = createCartItem(500L, cart, book, 2);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(cartItem));

        cartService.updateItemQuantity(1L, 500L, 7);

        assertThat(cartItem.getQuantity()).isEqualTo(7);
    }

    @Test
    @DisplayName("수량 변경: 다른 회원의 항목이면 403 FORBIDDEN")
    void updateItemQuantity_otherMember() {
        Member owner = createMember(1L);
        Cart cart = createCart(100L, owner);
        Book book = createBook(10L, 20000, 10, Book.Status.ON_SALE);
        CartItem cartItem = createCartItem(500L, cart, book, 2);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(cartItem));

        // 2번 회원이 1번 회원의 항목을 바꾸려고 함
        assertThatThrownBy(() -> cartService.updateItemQuantity(2L, 500L, 3))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.FORBIDDEN));
        assertThat(cartItem.getQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("수량 변경: 없는 항목이면 404 CART_ITEM_NOT_FOUND")
    void updateItemQuantity_notFound() {
        when(cartItemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.updateItemQuantity(1L, 999L, 3))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_ITEM_NOT_FOUND));
    }

    @Test
    @DisplayName("수량 변경: 재고보다 많으면 409 OUT_OF_STOCK")
    void updateItemQuantity_overStock() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        Book book = createBook(10L, 20000, 3, Book.Status.ON_SALE);
        CartItem cartItem = createCartItem(500L, cart, book, 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(cartItem));

        assertThatThrownBy(() -> cartService.updateItemQuantity(1L, 500L, 4))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.OUT_OF_STOCK));
    }

    @Test
    @DisplayName("수량 변경: 0 이하면 400 INVALID_INPUT")
    void updateItemQuantity_zero() {
        assertThatThrownBy(() -> cartService.updateItemQuantity(1L, 500L, 0))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    // =====================================================================
    // 4-1. 1개 삭제  /  4-2. 선택 삭제
    // =====================================================================

    @Test
    @DisplayName("1개 삭제: 내 항목이면 삭제한다")
    void deleteCartItem_success() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(cartItem));

        cartService.deleteCartItem(1L, 500L);

        verify(cartItemRepository).delete(cartItem);
    }

    @Test
    @DisplayName("선택 삭제: 모두 내 항목이면 한 번에 삭제한다")
    void deleteCartItems_success() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item1 = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);
        CartItem item2 = createCartItem(501L, cart, createBook(11L, 30000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(item1));
        when(cartItemRepository.findById(501L)).thenReturn(Optional.of(item2));

        cartService.deleteCartItems(1L, List.of(500L, 501L));

        verify(cartItemRepository).deleteAll(List.of(item1, item2));
    }

    @Test
    @DisplayName("선택 삭제: 없는 항목이 하나라도 섞이면 아무것도 지우지 않는다")
    void deleteCartItems_oneNotFound_deleteNothing() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item1 = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(item1));
        when(cartItemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.deleteCartItems(1L, List.of(500L, 999L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_ITEM_NOT_FOUND));
        verify(cartItemRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("선택 삭제: 남의 항목이 하나라도 섞이면 아무것도 지우지 않는다")
    void deleteCartItems_otherMember_deleteNothing() {
        Cart myCart = createCart(100L, createMember(1L));
        Cart otherCart = createCart(200L, createMember(2L));
        CartItem myItem = createCartItem(500L, myCart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);
        CartItem otherItem = createCartItem(600L, otherCart, createBook(11L, 30000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(myItem));
        when(cartItemRepository.findById(600L)).thenReturn(Optional.of(otherItem));

        assertThatThrownBy(() -> cartService.deleteCartItems(1L, List.of(500L, 600L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.FORBIDDEN));
        verify(cartItemRepository, never()).deleteAll(any());
    }

    // =====================================================================
    // 4-3. 품절 · 판매중지 · 재고부족 상품 한 번에 삭제
    // =====================================================================

    @Test
    @DisplayName("품절 삭제: 품절·판매중지·재고부족 상품만 지우고 구매 가능한 상품은 남긴다")
    void deleteUnavailableItems_onlyUnavailable() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);

        CartItem normalItem   = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 2);
        CartItem soldOutItem  = createCartItem(501L, cart, createBook(11L, 20000, 0, Book.Status.SOLD_OUT), 1);
        CartItem inactiveItem = createCartItem(502L, cart, createBook(12L, 20000, 5, Book.Status.INACTIVE), 1);
        CartItem lackItem     = createCartItem(503L, cart, createBook(13L, 20000, 2, Book.Status.ON_SALE), 3); // 재고 2 < 담은 3

        List<CartItem> cartItems = new ArrayList<>();
        cartItems.add(normalItem);
        cartItems.add(soldOutItem);
        cartItems.add(inactiveItem);
        cartItems.add(lackItem);

        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(100L)).thenReturn(cartItems);

        cartService.deleteUnavailableItems(1L);

        // normalItem 은 빠지고 나머지 3개만 삭제 대상
        verify(cartItemRepository).deleteAll(List.of(soldOutItem, inactiveItem, lackItem));
    }

    @Test
    @DisplayName("품절 삭제: 모두 구매 가능하면 아무것도 지우지 않는다 (빈 목록으로 deleteAll)")
    void deleteUnavailableItems_allAvailable() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem normalItem = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(100L)).thenReturn(List.of(normalItem));

        cartService.deleteUnavailableItems(1L);

        verify(cartItemRepository).deleteAll(List.of());
    }

    @Test
    @DisplayName("품절 삭제: 장바구니가 없으면 아무 일도 하지 않는다")
    void deleteUnavailableItems_noCart() {
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());

        cartService.deleteUnavailableItems(1L);

        verify(cartItemRepository, never()).deleteAll(any());
    }

    // =====================================================================
    // 5. 결제 진행 전 확인 (prepareCheckout)
    // =====================================================================

    @Test
    @DisplayName("결제 진행: 모두 내 항목이고 살 수 있으면 항목 정보를 돌려준다")
    void prepareCheckout_success() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item1 = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 2);
        CartItem item2 = createCartItem(501L, cart, createBook(11L, 15000, 3, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findAllById(List.of(500L, 501L))).thenReturn(List.of(item1, item2));

        List<CartItemResponse> result = cartService.prepareCheckout(1L, List.of(500L, 501L));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getCartItemId()).isEqualTo(500L);
        assertThat(result.get(0).getTotalPrice()).isEqualTo(40000);
        assertThat(result.get(1).getCartItemId()).isEqualTo(501L);
    }

    @Test
    @DisplayName("결제 진행: 선택한 항목이 없으면 400 INVALID_INPUT")
    void prepareCheckout_empty() {
        assertThatThrownBy(() -> cartService.prepareCheckout(1L, List.of()))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    @DisplayName("결제 진행: 없는 항목이 섞이면 404 CART_ITEM_NOT_FOUND")
    void prepareCheckout_notFound() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item1 = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        // 2개를 달라고 했는데 1개만 찾음
        when(cartItemRepository.findAllById(List.of(500L, 999L))).thenReturn(List.of(item1));

        assertThatThrownBy(() -> cartService.prepareCheckout(1L, List.of(500L, 999L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_ITEM_NOT_FOUND));
    }

    @Test
    @DisplayName("결제 진행: 남의 항목이면 403 FORBIDDEN")
    void prepareCheckout_otherMember() {
        Member owner = createMember(1L);
        Cart cart = createCart(100L, owner);
        CartItem item = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findAllById(List.of(500L))).thenReturn(List.of(item));

        assertThatThrownBy(() -> cartService.prepareCheckout(2L, List.of(500L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    @DisplayName("결제 진행: 그사이 재고가 줄어 부족하면 409 OUT_OF_STOCK")
    void prepareCheckout_outOfStock() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        // 3개 담았는데 재고는 2개
        CartItem item = createCartItem(500L, cart, createBook(10L, 20000, 2, Book.Status.ON_SALE), 3);

        when(cartItemRepository.findAllById(List.of(500L))).thenReturn(List.of(item));

        assertThatThrownBy(() -> cartService.prepareCheckout(1L, List.of(500L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.OUT_OF_STOCK));
    }

    // =====================================================================
    // 6. 결제 완료 후 장바구니 비우기 (clearCartItemsAfterPayment)
    // =====================================================================

    @Test
    @DisplayName("결제 완료: 결제한 교재만 지우고 나머지는 남긴다")
    void clearCartItemsAfterPayment_onlyPaidBooks() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem paidItem = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);
        CartItem otherItem = createCartItem(501L, cart, createBook(11L, 15000, 5, Book.Status.ON_SALE), 1);

        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(100L)).thenReturn(List.of(paidItem, otherItem));

        cartService.clearCartItemsAfterPayment(1L, List.of(10L));

        verify(cartItemRepository).deleteAll(List.of(paidItem));
    }

    @Test
    @DisplayName("결제 완료: 지울 교재 목록이 비어 있으면 아무 일도 하지 않는다")
    void clearCartItemsAfterPayment_emptyBookIds() {
        cartService.clearCartItemsAfterPayment(1L, List.of());

        verify(cartItemRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("결제 완료: 장바구니가 없으면 아무 일도 하지 않는다")
    void clearCartItemsAfterPayment_noCart() {
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());

        cartService.clearCartItemsAfterPayment(1L, List.of(10L));

        verify(cartItemRepository, never()).deleteAll(any());
    }

    // =====================================================================
    // 서버 검증 강화
    //   - 수량 합계가 int 범위를 넘쳐 음수가 되는 경우
    //   - 교재 ID 가 비어 있는 경우
    //   - 선택 삭제 / 결제 진행에 빈 목록, null, 중복 ID 가 들어오는 경우
    // =====================================================================

    @Test
    @DisplayName("검증: 이미 담긴 수량 + 아주 큰 수량이 int 를 넘쳐도 막는다 (400 CART_QUANTITY_EXCEEDED), 수량은 그대로")
    void addCartItem_quantityOverflow() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 5, Book.Status.ON_SALE);   // 재고 5권
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, book, 1);      // 이미 1권

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.of(500L));
        when(cartItemRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(cartItem));

        // 1 + Integer.MAX_VALUE 를 int 로 더하면 음수가 되어 검사를 통과해 버린다
        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, Integer.MAX_VALUE)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED));
        assertThat(cartItem.getQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("검증: 교재 ID 가 비어 있으면 400 INVALID_INPUT, DB 조회도 하지 않는다")
    void addCartItem_nullBookId() {
        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(null, 1)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        verify(bookRepository, never()).findById(any());
    }

    @Test
    @DisplayName("검증: 선택 삭제에 빈 목록이 오면 400 INVALID_INPUT")
    void deleteCartItems_empty() {
        assertThatThrownBy(() -> cartService.deleteCartItems(1L, List.of()))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        verify(cartItemRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("검증: 선택 삭제에 비어 있는(null) ID 가 섞이면 400, 아무것도 지우지 않는다")
    void deleteCartItems_nullId() {
        List<Long> ids = new ArrayList<>();
        ids.add(500L);
        ids.add(null);

        assertThatThrownBy(() -> cartService.deleteCartItems(1L, ids))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        verify(cartItemRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("검증: 선택 삭제에 같은 ID 가 여러 번 오면 한 번만 지운다")
    void deleteCartItems_duplicateIds() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findById(500L)).thenReturn(Optional.of(item));

        cartService.deleteCartItems(1L, List.of(500L, 500L));

        verify(cartItemRepository).deleteAll(List.of(item));
    }

    @Test
    @DisplayName("검증: 결제 진행에 같은 ID 가 여러 번 와도 404 가 아니라 한 번만 처리한다")
    void prepareCheckout_duplicateIds() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 2);

        // DB 는 중복 ID 를 보내도 항목을 1개만 돌려준다
        when(cartItemRepository.findAllById(List.of(500L))).thenReturn(List.of(item));

        List<CartItemResponse> result = cartService.prepareCheckout(1L, List.of(500L, 500L));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCartItemId()).isEqualTo(500L);
    }

    @Test
    @DisplayName("검증: 결제 진행에 비어 있는(null) ID 가 섞이면 400, DB 조회도 하지 않는다")
    void prepareCheckout_nullId() {
        List<Long> ids = new ArrayList<>();
        ids.add(null);

        assertThatThrownBy(() -> cartService.prepareCheckout(1L, ids))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        verify(cartItemRepository, never()).findAllById(any());
    }

    // =====================================================================
    // 교재당 최대 수량 (10권)
    // =====================================================================

    @Test
    @DisplayName("최대 수량: 처음 담을 때 11권이면 400 CART_QUANTITY_EXCEEDED, 저장 안 함")
    void addCartItem_newBook_overLimit() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 50, Book.Status.ON_SALE);   // 재고는 충분
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 11)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED));
        verify(cartItemRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("최대 수량: 처음 담을 때 정확히 10권은 담긴다")
    void addCartItem_newBook_exactLimit() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 50, Book.Status.ON_SALE);
        Cart cart = createCart(100L, member);
        CartItem saved = createCartItem(500L, cart, book, 10);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());
        when(cartItemRepository.saveAndFlush(any(CartItem.class))).thenReturn(saved);

        assertThat(cartService.addCartItem(1L, createAddRequest(10L, 10))).isEqualTo(500L);
    }

    @Test
    @DisplayName("최대 수량: 이미 8권 + 3권 = 11권이면 400, 수량은 그대로")
    void addCartItem_sumOverLimit() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 50, Book.Status.ON_SALE);
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, book, 8);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.of(500L));
        when(cartItemRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(cartItem));

        assertThatThrownBy(() -> cartService.addCartItem(1L, createAddRequest(10L, 3)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED));
        assertThat(cartItem.getQuantity()).isEqualTo(8);
    }

    @Test
    @DisplayName("최대 수량: 수량 변경으로 11권이면 400, DB 조회도 하지 않는다")
    void updateItemQuantity_overLimit() {
        assertThatThrownBy(() -> cartService.updateItemQuantity(1L, 500L, 11))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_QUANTITY_EXCEEDED));
        verify(cartItemRepository, never()).findById(any());
    }

    @Test
    @DisplayName("최대 수량: 취소 후 다시 담기 - 새로 담는 수량이 10권을 넘으면 10권만 담는다")
    void restoreCartItemsAfterCancel_newItem_capped() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 50, Book.Status.ON_SALE);   // 재고 50권
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());

        cartService.restoreCartItemsAfterCancel(1L, Map.of(10L, 15));

        ArgumentCaptor<CartItem> captor = ArgumentCaptor.forClass(CartItem.class);
        verify(cartItemRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("최대 수량: 취소 후 다시 담기 - 이미 7권 + 5권이면 10권까지만 채운다")
    void restoreCartItemsAfterCancel_existingItem_capped() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 50, Book.Status.ON_SALE);
        Cart cart = createCart(100L, member);
        CartItem cartItem = createCartItem(500L, cart, book, 7);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.of(500L));
        when(cartItemRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(cartItem));

        cartService.restoreCartItemsAfterCancel(1L, Map.of(10L, 5));

        assertThat(cartItem.getQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("최대 수량: 취소 후 다시 담기 - 재고가 10권보다 적으면 재고만큼만 담는다")
    void restoreCartItemsAfterCancel_stockSmallerThanLimit() {
        Member member = createMember(1L);
        Book book = createBook(10L, 20000, 3, Book.Status.ON_SALE);    // 재고 3권
        Cart cart = createCart(100L, member);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(cartItemRepository.findIdByCartIdAndBookId(100L, 10L)).thenReturn(Optional.empty());

        cartService.restoreCartItemsAfterCancel(1L, Map.of(10L, 5));

        ArgumentCaptor<CartItem> captor = ArgumentCaptor.forClass(CartItem.class);
        verify(cartItemRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(3);
    }

    // =====================================================================
    // 금액 요약
    // =====================================================================

    @Test
    @DisplayName("금액 요약: 조회 응답에 구매 가능한 상품 기준 요약이 들어 있다 (결제 예정 = 상품 합계)")
    void getCart_summary() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem onSale = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 2);
        CartItem soldOut = createCartItem(501L, cart, createBook(11L, 30000, 0, Book.Status.SOLD_OUT), 1);

        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(100L)).thenReturn(List.of(onSale, soldOut));

        CartSummaryResponse summary = cartService.getCart(1L).getSummary();

        assertThat(summary.getItemCount()).isEqualTo(1);
        assertThat(summary.getTotalProductPrice()).isEqualTo(40000);
        assertThat(summary.getPaymentPrice()).isEqualTo(40000);
    }

    @Test
    @DisplayName("금액 요약: 장바구니가 없으면 0원 요약")
    void getCart_noCart_emptySummary() {
        when(cartRepository.findByMemberId(1L)).thenReturn(Optional.empty());

        CartSummaryResponse summary = cartService.getCart(1L).getSummary();

        assertThat(summary.getItemCount()).isZero();
        assertThat(summary.getPaymentPrice()).isZero();
    }

    @Test
    @DisplayName("금액 요약: 선택한 항목만 계산하고, 구매할 수 없는 상품은 뺀다")
    void getCartSummary_selectedOnly() {
        Member member = createMember(1L);
        Cart cart = createCart(100L, member);
        CartItem item1 = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 2);
        CartItem item2 = createCartItem(501L, cart, createBook(11L, 15000, 1, Book.Status.ON_SALE), 3);  // 재고 부족

        when(cartItemRepository.findAllById(List.of(500L, 501L))).thenReturn(List.of(item1, item2));

        CartSummaryResponse summary = cartService.getCartSummary(1L, List.of(500L, 501L, 500L));

        assertThat(summary.getItemCount()).isEqualTo(1);
        assertThat(summary.getTotalProductPrice()).isEqualTo(40000);
        assertThat(summary.getPaymentPrice()).isEqualTo(40000);
    }

    @Test
    @DisplayName("금액 요약: 아무것도 선택하지 않으면 DB 조회 없이 0원")
    void getCartSummary_empty() {
        CartSummaryResponse summary = cartService.getCartSummary(1L, List.of());

        assertThat(summary.getPaymentPrice()).isZero();
        verify(cartItemRepository, never()).findAllById(any());
    }

    @Test
    @DisplayName("금액 요약: 남의 항목이 섞이면 403 FORBIDDEN")
    void getCartSummary_otherMember() {
        Member owner = createMember(1L);
        Cart cart = createCart(100L, owner);
        CartItem item = createCartItem(500L, cart, createBook(10L, 20000, 5, Book.Status.ON_SALE), 1);

        when(cartItemRepository.findAllById(List.of(500L))).thenReturn(List.of(item));

        assertThatThrownBy(() -> cartService.getCartSummary(2L, List.of(500L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    @DisplayName("금액 요약: 없는 항목이 섞이면 404 CART_ITEM_NOT_FOUND")
    void getCartSummary_notFound() {
        when(cartItemRepository.findAllById(List.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> cartService.getCartSummary(1L, List.of(999L)))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(ErrorCode.CART_ITEM_NOT_FOUND));
    }
}
