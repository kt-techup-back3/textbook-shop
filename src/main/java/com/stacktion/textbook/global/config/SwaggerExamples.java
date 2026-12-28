package com.stacktion.textbook.global.config;

/**
 * Swagger 공통 오류 응답 예시.
 * - ErrorCode의 메시지를 바꾸면 이 상수도 함께 수정한다. (SwaggerExamplesTest가 불일치를 잡아냄)
 * - 상수 이름은 ErrorCode 이름과 같게 짓는다.
 * - 여러 API에서 쓰는 오류만 상수로 두고, 한 API에서만 쓰는 오류는 인터페이스에 직접 쓴다.
 * - 필요한 상수가 없으면 부팀장에게 추가를 요청한다.
 */
public final class SwaggerExamples {

    private SwaggerExamples() {} // 객체 생성 막기

    // 일반 메시지 전용: 타입 불일치, 깨진 JSON, 페이징 범위 오류 등
    // @Valid 필드 검증("필드명: 메시지")은 API마다 달라서 인터페이스에 직접 쓴다.
    public static final String INVALID_INPUT = """
            {"success": false,
             "data": { "code" : "INVALID_INPUT"},
             "message": "입력값이 올바르지 않습니다."
            }
            """;

    public static final String UNAUTHORIZED = """
            {"success": false,
             "data": { "code" : "UNAUTHORIZED"},
             "message": "로그인이 필요합니다."
            }
            """;

    public static final String FORBIDDEN = """
            {"success": false,
             "data": { "code" : "FORBIDDEN"},
             "message": "접근 권한이 없습니다."
            }
            """;

    public static final String BOOK_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "BOOK_NOT_FOUND"},
             "message": "교재를 찾을 수 없습니다."
            }
            """;

    public static final String REVIEW_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "REVIEW_NOT_FOUND"},
             "message": "리뷰를 찾을 수 없습니다."
            }
            """;

    public static final String CART_ITEM_NOT_FOUND = """
            {"success": false,
             "data": { "code" : "CART_ITEM_NOT_FOUND"},
             "message": "장바구니 상품을 찾을 수 없습니다."
            }
            """;

    public static final String CONCURRENT_UPDATE = """
            {"success": false,
             "data": { "code" : "CONCURRENT_UPDATE"},
             "message": "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."
            }
            """;
}