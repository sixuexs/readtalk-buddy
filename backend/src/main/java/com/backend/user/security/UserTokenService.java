package com.backend.user.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * 用户端 HMAC-SHA256 无状态 token。
 *
 * <p>格式：base64url(payloadJson) + "." + base64url(HMAC-SHA256(payloadPart, secret))，
 * payload = {"u": userId, "v": tokenVersion, "e": 过期秒级时间戳, "t": "user"}。
 *
 * <p>与 {@code AdminTokenService} 使用不同密钥且携带 {@code t=user}，两种 token 不能互换。
 */
@Component
public class UserTokenService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();
    private static final String TOKEN_TYPE = "user";
    private static final long DEFAULT_TTL_HOURS = 168L;

    private final String secret;
    private final long ttlHours;
    private final ObjectMapper mapper = new ObjectMapper();

    public UserTokenService(
            @Value("${user.auth.secret:}") String secret,
            @Value("${user.auth.token-ttl-hours:168}") long ttlHours) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "缺少 user.auth.secret 配置：请在 application.properties（或环境变量 USER_AUTH_SECRET）配置随机长字符串");
        }
        this.secret = secret.trim();
        this.ttlHours = ttlHours > 0 ? ttlHours : DEFAULT_TTL_HOURS;
    }

    /** 签发 token（默认 TTL，7 天）。 */
    public IssuedToken issue(long userId, int tokenVersion) {
        return issue(userId, tokenVersion, ttlHours * 3600);
    }

    /** 签发 token（自定义 TTL 秒；测试用负值制造过期 token）。 */
    IssuedToken issue(long userId, int tokenVersion, long ttlSeconds) {
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        try {
            String payloadJson = mapper.writeValueAsString(mapper.createObjectNode()
                    .put("u", userId)
                    .put("v", tokenVersion)
                    .put("e", exp)
                    .put("t", TOKEN_TYPE));
            String payloadPart = B64.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String sigPart = B64.encodeToString(hmac(payloadPart.getBytes(StandardCharsets.UTF_8)));
            return new IssuedToken(payloadPart + "." + sigPart, exp * 1000);
        } catch (Exception e) {
            throw new IllegalStateException("用户 token 签发失败", e);
        }
    }

    /** 校验签名、类型与有效期；任何非法/过期/篡改返回 empty。 */
    public Optional<Claims> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        int dot = token.indexOf('.');
        if (dot <= 0 || dot == token.length() - 1 || token.indexOf('.', dot + 1) >= 0) {
            return Optional.empty();
        }
        String payloadPart = token.substring(0, dot);
        String sigPart = token.substring(dot + 1);
        try {
            byte[] expected = hmac(payloadPart.getBytes(StandardCharsets.UTF_8));
            byte[] actual = B64D.decode(sigPart);
            if (!MessageDigest.isEqual(expected, actual)) {
                return Optional.empty();
            }
            JsonNode payload = mapper.readTree(B64D.decode(payloadPart));
            if (!TOKEN_TYPE.equals(payload.path("t").asText(null))) {
                return Optional.empty();
            }
            long userId = payload.path("u").asLong(0);
            int tokenVersion = payload.path("v").asInt(-1);
            long exp = payload.path("e").asLong(0);
            if (userId <= 0 || tokenVersion < 0 || exp < Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(new Claims(userId, tokenVersion, exp));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private byte[] hmac(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC 计算失败", e);
        }
    }

    /** token 载荷（已验签、未校验账号状态）。 */
    public record Claims(long userId, int tokenVersion, long expiresAtSeconds) {
    }

    /** 签发结果：token 字符串 + 过期时间（epoch 毫秒）。 */
    public record IssuedToken(String token, long expiresAtMillis) {
    }
}
