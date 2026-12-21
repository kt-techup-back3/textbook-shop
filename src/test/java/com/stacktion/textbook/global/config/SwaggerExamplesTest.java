package com.stacktion.textbook.global.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import com.stacktion.textbook.global.exception.ErrorCode;

public class SwaggerExamplesTest {

    @Test
    @DisplayName("Swagger 예시의 code·message가 ErrorCode와 같은지 테스트")
    void checkCode() throws Exception {

        Field[] fields = SwaggerExamples.class.getDeclaredFields();
        int checked = 0;   // 실제로 검사한 상수 개수

        for (Field field : fields) {
            if (!Modifier.isStatic(field.getModifiers())) {
                continue;
            }

            String json = (String) field.get(null);
            String name = field.getName();

            ErrorCode error = ErrorCode.valueOf(name);
            String code = JsonPath.read(json, "$.data.code");
            String message = JsonPath.read(json, "$.message");
            boolean success = JsonPath.read(json, "$.success");

            assertEquals(name, code, name + " code");
            assertEquals(error.getMessage(), message, name + " message");
            assertFalse(success, name + " success");

            checked++;
        }

        // 상수가 없거나 조건을 잘못 써서 하나도 검사하지 않으면 실패
        assertTrue(checked > 0, "검사한 상수가 없습니다");
    }
}
