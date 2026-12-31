package com.backend.user.security;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 用户 token 纯单元测试：签发/校验、过期、篡改、异密钥、类型校验、非法格式。
 */
class UserTokenServiceTest {

    private final UserTokenService service = new UserTokenService("unit-test-secret", 168);

    @Test
    void issueAndVerifyRoundTrip() {
        UserTokenService.IssuedToken issued = service.issue(42L, 3);
        assertNotNull(issued.token());
        assertTrue(issued.expiresAtMillis() > System.currentTimeMillis());
        Optional<UserTokenService.Claims> claims = service.verify(issued.token());
        assertTrue(claims.isPresent());
        assertEquals(42L, claims.get().userId());
        assertEquals(3, claims.get().tokenVersion());
    }

    @Test
    void expiredTokenRejected() {
        UserTokenService.IssuedToken issued = service.issue(7L, 0, -10);
        assertEquals(Optional.empty(), service.verify(issued.token()));
    }

    @Test
    void tamperedPayloadRejected() {
        String[] parts = service.issue(7L, 0).token().split("\\.");
        String tampered = parts[0].substring(0, parts[0].length() - 1)
                + (parts[0].endsWith("A") ? "B" : "A");
        assertEquals(Optional.empty(), service.verify(tampered + "." + parts[1]));
    }

    @Test
    void tamperedSignatureRejected() {
        String[] parts = service.issue(7L, 0).token().split("\\.");
        String badSig = (parts[1].charAt(0) == 'A' ? "B" : "A") + parts[1].substring(1);
        assertEquals(Optional.empty(), service.verify(parts[0] + "." + badSig));
    }

    @Test
    void differentSecretRejected() {
        String token = service.issue(7L, 0).token();
        UserTokenService other = new UserTokenService("another-secret", 168);
        assertEquals(Optional.empty(), other.verify(token));
    }

    @Test
    void malformedTokensRejected() {
        assertEquals(Optional.empty(), service.verify(null));
        assertEquals(Optional.empty(), service.verify(""));
        assertEquals(Optional.empty(), service.verify("   "));
        assertEquals(Optional.empty(), service.verify("abc"));
        assertEquals(Optional.empty(), service.verify("a.b.c"));
        assertEquals(Optional.empty(), service.verify(".sig"));
        assertEquals(Optional.empty(), service.verify("payload."));
    }

    @Test
    void invalidTtlFallsBackToDefault() {
        UserTokenService fallback = new UserTokenService("secret", 0);
        UserTokenService.IssuedToken issued = fallback.issue(1L, 0);
        assertTrue(issued.expiresAtMillis() > System.currentTimeMillis() + 24 * 3600_000L);
    }

    @Test
    void blankSecretRejectedAtConstruction() {
        // 不再有硬编码兜底密钥：未配置 user.auth.secret 时拒绝创建
        assertThrows(IllegalStateException.class, () -> new UserTokenService("", 168));
        assertThrows(IllegalStateException.class, () -> new UserTokenService("  ", 168));
    }
}
