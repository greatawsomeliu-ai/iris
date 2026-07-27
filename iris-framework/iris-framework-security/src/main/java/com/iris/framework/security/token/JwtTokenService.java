package com.iris.framework.security.token;

import com.iris.framework.security.config.SecurityProperties;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.model.TokenPair;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

public class JwtTokenService {
    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_PERMISSIONS = "permissions";
    private static final String CLAIM_TOKEN_TYPE = "tokenType";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecurityProperties properties;
    private final SecretKey signingKey;

    public JwtTokenService(SecurityProperties properties) {
        this.properties = properties;
        requireDuration(properties.getAccessTokenExpire(), "iris.security.access-token-expire");
        requireDuration(properties.getRefreshTokenExpire(), "iris.security.refresh-token-expire");
        this.signingKey = buildSigningKey(properties.getSecret());
    }

    private static SecretKey buildSigningKey(String secret) {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException("iris.security.secret 未配置");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("iris.security.secret 长度至少 " + MIN_SECRET_BYTES + " 字节（HS256）");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private static void requireDuration(Duration duration, String propertyName) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalStateException(propertyName + " 未配置或无效，请在 Nacos 配置文件中设置（access-token-expire 单位为分钟，refresh-token-expire 单位为天）");
        }
    }

    public TokenPair generateTokenPair(LoginUser loginUser) {
        Instant now = Instant.now();
        Instant accessExpireAt = now.plus(properties.getAccessTokenExpire());
        String jti = UUID.randomUUID().toString().replace("-", "");

        String accessToken = Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(String.valueOf(loginUser.getUserId()))
                .id(jti)
                .claim(CLAIM_USERNAME, loginUser.getUsername())
                .claim(CLAIM_ROLES, loginUser.getRoles())
                .claim(CLAIM_PERMISSIONS, loginUser.getPermissions())
                .claim(CLAIM_TOKEN_TYPE, "access")
                .issuedAt(Date.from(now))
                .expiration(Date.from(accessExpireAt))
                .signWith(signingKey)
                .compact();

        String refreshToken = Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(String.valueOf(loginUser.getUserId()))
                .id(UUID.randomUUID().toString().replace("-", ""))
                .claim(CLAIM_USERNAME, loginUser.getUsername())
                .claim(CLAIM_TOKEN_TYPE, "refresh")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.getRefreshTokenExpire())))
                .signWith(signingKey)
                .compact();

        TokenPair tokenPair = new TokenPair();
        tokenPair.setAccessToken(accessToken);
        tokenPair.setRefreshToken(refreshToken);
        tokenPair.setExpireAt(accessExpireAt.toEpochMilli());
        return tokenPair;
    }

    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 解析 JWT；已过期时仍返回 claims，便于登出黑名单。签名非法则抛出 JwtException。 */
    public Claims parseClaimsAllowExpired(String token) {
        try {
            return parseToken(token);
        } catch (ExpiredJwtException ex) {
            return ex.getClaims();
        }
    }

    public boolean isAccessToken(String token) {
        Claims claims = parseToken(token);
        return "access".equals(claims.get(CLAIM_TOKEN_TYPE, String.class));
    }

    public boolean isRefreshToken(String token) {
        Claims claims = parseToken(token);
        return "refresh".equals(claims.get(CLAIM_TOKEN_TYPE, String.class));
    }

    public boolean isAccessClaims(Claims claims) {
        return claims != null && "access".equals(claims.get(CLAIM_TOKEN_TYPE, String.class));
    }

    /** 黑名单主键：优先 jti，避免整段 token hashCode 碰撞。 */
    public String resolveBlacklistId(Claims claims) {
        if (claims == null) {
            throw new IllegalArgumentException("claims 不能为空");
        }
        if (StringUtils.hasText(claims.getId())) {
            return claims.getId();
        }
        String subject = claims.getSubject() == null ? "unknown" : claims.getSubject();
        long exp = claims.getExpiration() == null ? 0L : claims.getExpiration().getTime();
        return subject + ":" + exp;
    }

    public Duration remainingTtl(Claims claims) {
        if (claims == null || claims.getExpiration() == null) {
            return properties.getAccessTokenExpire();
        }
        Duration remaining = Duration.between(Instant.now(), claims.getExpiration().toInstant());
        if (remaining.isNegative() || remaining.isZero()) {
            return Duration.ofMinutes(1);
        }
        return remaining;
    }
}
