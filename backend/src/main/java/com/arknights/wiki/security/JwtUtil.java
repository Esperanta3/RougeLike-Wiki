package com.arknights.wiki.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与校验（HS256）。
 *
 * <p>选择 JWT 而非 Session 的理由写在 docs/auth-design.md：
 * 前后端分离部署下无需共享会话存储，服务端无状态、易于横向扩展；
 * 代价是注销只能靠客户端丢弃 token，故本项目的 token 有效期设为 12 小时。</p>
 */
@Component
public class JwtUtil {

    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLE = "role";

    @Value("${wiki.jwt.secret}")
    private String secret;

    @Value("${wiki.jwt.expire-minutes}")
    private long expireMinutes;

    @Value("${wiki.jwt.prefix}")
    private String tokenPrefix;

    private SecretKey signingKey;

    @PostConstruct
    public void init() {
        // HS256 要求密钥长度 >= 256 bit，过短会直接抛 WeakKeyException
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发 token。
     */
    public String generate(LoginUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expireMinutes * 60_000L);
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim(CLAIM_USERNAME, user.getUsername())
                .claim(CLAIM_ROLE, user.getRole())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    /**
     * 解析 token；签名错误/过期/格式非法都会抛 {@link JwtException}。
     */
    public LoginUser parse(String token) throws JwtException {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        LoginUser user = new LoginUser();
        user.setId(Long.valueOf(claims.getSubject()));
        user.setUsername(claims.get(CLAIM_USERNAME, String.class));
        user.setRole(claims.get(CLAIM_ROLE, String.class));
        return user;
    }

    /**
     * 从 Authorization 头中剥离前缀取出 token，无 token 返回 null。
     */
    public String resolveToken(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String prefix = tokenPrefix == null ? "" : tokenPrefix;
        if (!prefix.isEmpty() && header.startsWith(prefix)) {
            return header.substring(prefix.length()).trim();
        }
        return header.trim();
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }
}
