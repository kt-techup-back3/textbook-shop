package com.stacktion.textbook.global.config;

/**
 * Swagger 공통 오류 응답 예시.
 * - ErrorCode의 메시지를 바꾸면 이 상수도 함께 수정한다. (SwaggerExamplesTest가 불일치를 잡아냄)
 * - 상수 이름은 ErrorCode 이름과 같게 짓는다.
 * - 여러 API에서 쓰는 오류만 상수로 두고, 한 API에서만 쓰는 오류는 인터페이스에 직접 쓴다.
 */
public final class SwaggerExamples {

    private SwaggerExamples() {} // 객체 생성 막기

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

    public static final String CONCURRENT_UPDATE = """
            {"success": false,
             "data": { "code" : "CONCURRENT_UPDATE"},
             "message": "다른 요청과 동시에 수정되어 처리하지 못했습니다. 다시 시도해 주세요."
            }
            """;

}
