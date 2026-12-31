package com.backend.admin.security;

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
 * 后台管理 HMAC-SHA256 无状态 token。
 *
 * <p>格式：base64url(payloadJson) + "." + base64url(HMAC-SHA256(payloadPart, secret))，
 * payload = {"u": 用户名, "e": 过期秒级时间戳, "v": tokenVersion}。
 * 拦截器校验账号启用状态与 tokenVersion 一致 → 登出 / 改密 / 停用 / 重置密码后旧 token 立即失效。
 * 不引入 jjwt / Spring Security。
 */
@Component
public class AdminTokenService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final String secret;
    private final long ttlHours;
    private final ObjectMapper mapper = new ObjectMapper();

    public AdminTokenService(
            @Value("${admin.auth.secret:}") String secret,
            @Value("${admin.auth.token-ttl-hours:12}") long ttlHours) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "缺少 admin.auth.secret 配置：请在 application.properties（或环境变量 ADMIN_AUTH_SECRET）配置随机长字符串");
        }
        this.secret = secret.trim();
        this.ttlHours = ttlHours;
    }

    /** 签发 token（默认 TTL，tokenVersion=0）。 */
    public IssuedToken issue(String username) {
        return issue(username, 0, ttlHours * 3600);
    }

    /** 签发 token（携带账号当前 tokenVersion）。 */
    public IssuedToken issueWithVersion(String username, int tokenVersion) {
        return issue(username, tokenVersion, ttlHours * 3600);
    }

    /** 签发 token（自定义 TTL 秒；测试用负值制造过期 token）。 */
    IssuedToken issue(String username, long ttlSeconds) {
        return issue(username, 0, ttlSeconds);
    }

    private IssuedToken issue(String username, int tokenVersion, long ttlSeconds) {
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        try {
            String payloadJson = mapper.writeValueAsString(
                    mapper.createObjectNode().put("u", username).put("e", exp).put("v", tokenVersion));
            String payloadPart = B64.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String sigPart = B64.encodeToString(hmac(payloadPart.getBytes(StandardCharsets.UTF_8)));
            return new IssuedToken(payloadPart + "." + sigPart, exp * 1000);
        } catch (Exception e) {
            throw new IllegalStateException("token 签发失败", e);
        }
    }

    /** 校验签名与有效期，返回用户名；非法/过期/篡改返回 empty。 */
    public Optional<String> verify(String token) {
        return verifyClaims(token).map(Claims::username);
    }

    /** 校验签名与有效期，返回用户名 + tokenVersion；非法/过期/篡改返回 empty。 */
    public Optional<Claims> verifyClaims(String token) {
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
            String username = payload.path("u").asText(null);
            long exp = payload.path("e").asLong(0);
            int version = payload.path("v").asInt(0);
            if (username == null || username.isBlank() || exp < Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(new Claims(username, version));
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

    /** 签发结果：token 字符串 + 过期时间（epoch 毫秒）。 */
    public record IssuedToken(String token, long expiresAtMillis) {}

    /** 校验结果：用户名 + token 中携带的版本号。 */
    public record Claims(String username, int tokenVersion) {}
}
