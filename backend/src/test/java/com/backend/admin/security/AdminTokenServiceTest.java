package com.backend.admin.security;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HMAC token 纯单元测试：签发/校验、过期、篡改、异密钥、非法格式。
 */
class AdminTokenServiceTest {

    private final AdminTokenService service = new AdminTokenService("unit-test-secret", 12);

    @Test
    void issueAndVerifyRoundTrip() {
        AdminTokenService.IssuedToken issued = service.issue("admin");
        assertNotNull(issued.token());
        assertTrue(issued.expiresAtMillis() > System.currentTimeMillis());
        assertEquals(Optional.of("admin"), service.verify(issued.token()));
    }

    @Test
    void expiredTokenRejected() {
        AdminTokenService.IssuedToken issued = service.issue("admin", -10);
        assertEquals(Optional.empty(), service.verify(issued.token()));
    }

    @Test
    void tamperedPayloadRejected() {
        String token = service.issue("admin").token();
        String[] parts = token.split("\\.");
        // 篡改 payload（改一个字符）但保留原签名
        String tamperedPayload = parts[0].substring(0, parts[0].length() - 1)
                + (parts[0].endsWith("A") ? "B" : "A");
        assertEquals(Optional.empty(), service.verify(tamperedPayload + "." + parts[1]));
    }

    @Test
    void tamperedSignatureRejected() {
        String token = service.issue("admin").token();
        String[] parts = token.split("\\.");
        // 翻转签名首位字符（末位 base64url 字符含未用比特，翻转可能解码出相同字节）
        String badSig = (parts[1].charAt(0) == 'A' ? "B" : "A") + parts[1].substring(1);
        assertEquals(Optional.empty(), service.verify(parts[0] + "." + badSig));
    }

    @Test
    void differentSecretRejected() {
        String token = service.issue("admin").token();
        AdminTokenService other = new AdminTokenService("another-secret", 12);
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
        assertEquals(Optional.empty(), service.verify("!!!.###"));
    }

    @Test
    void tokenCarriesVersionClaim() {
        // 默认签发 v=0；显式版本号随 payload 一起被签名保护
        assertEquals(0, service.verifyClaims(service.issue("admin").token()).orElseThrow().tokenVersion());
        AdminTokenService.IssuedToken v3 = service.issueWithVersion("admin", 3);
        AdminTokenService.Claims claims = service.verifyClaims(v3.token()).orElseThrow();
        assertEquals("admin", claims.username());
        assertEquals(3, claims.tokenVersion());

        // 篡改版本号（改 payload）签名校验失败
        String[] parts = v3.token().split("\\.");
        String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[0]));
        String tampered = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.replace("\"v\":3", "\"v\":2").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(Optional.empty(), service.verifyClaims(tampered + "." + parts[1]));
    }

    @Test
    void blankSecretRejectedAtConstruction() {
        // 不再有硬编码兜底密钥：未配置 admin.auth.secret 时拒绝创建
        assertThrows(IllegalStateException.class, () -> new AdminTokenService("", 12));
        assertThrows(IllegalStateException.class, () -> new AdminTokenService("   ", 12));
    }
}
