package com.stacktion.textbook.member.dto;

/** 로그인 성공 응답: { "accessToken": "eyJ...", "tokenType": "Bearer" } */
public record LoginResponse(String accessToken, String tokenType) {
}
