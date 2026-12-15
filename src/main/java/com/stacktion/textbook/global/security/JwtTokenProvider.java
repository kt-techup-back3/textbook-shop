package com.stacktion.textbook.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * JWT(로그인 출입증)를 만들고, 검사하고, 안에서 회원 정보를 꺼내는 클래스입니다.
 * - 토큰 안에는 회원 ID(subject), 이메일, 권한(role)이 들어갑니다.
 * - 서명키(jwt.secret)는 코드에 두지 않고 각자 PC의 application-local.yml 에 넣습니다. (GitHub에 올라가지 않음)
 *   키가 없으면 서버가 켜지지 않으니, application-local.yml.example 을 참고해 꼭 넣어 주세요.
 * - 만료 시간은 jwt.expiration-ms 로 바꿀 수 있어요. (기본 1시간)
 */
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms:3600000}") long expirationMs) {   // 기본 1시간
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.expirationMs = expirationMs;
    }

    /** 로그인 성공 시 토큰 발급 */
    public String createToken(Long memberId, String email, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim("email", email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /** 위조·만료되지 않은 토큰인지 확인 */
    public boolean validateToken(String token) {
        try {
            parse(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 토큰에서 로그인 정보를 꺼냅니다.
     * principal = 회원 ID(Long) → 컨트롤러에서 @AuthenticationPrincipal Long memberId 로 받을 수 있어요.
     */
    public Authentication getAuthentication(String token) {
        Claims claims = parse(token);
        Long memberId = Long.valueOf(claims.getSubject());
        String role = claims.get("role", String.class);
        return new UsernamePasswordAuthenticationToken(
                memberId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}