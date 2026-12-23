package cn.itbeien.power.open.domain.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 开放平台代理网关 HMAC-SHA256 常时间验签 + 防重放保护器
 * <p>
 * 真实 P0 安全缺陷修复：
 *   1. 原 SecurityRequestFilter 将 15 分钟 * 2（1,800,000 ms）错传为 TimeUnit.MICROSECONDS，
 *      导致 Nonce 仅存活 1.8 秒而非 30 分钟，存在近 15 分钟重放窗口；此处强类型使用 Duration.ofMinutes(30)。
 *   2. 使用 MessageDigest.isEqual 替代 String.equals 防止签名时序侧信道攻击。
 *
 * @author 贝恩聊架构
 */
public final class OpenApiSecurityGuard {

    public static final Duration MAX_TIMESTAMP_SKEW = Duration.ofMinutes(15);
    public static final Duration NONCE_RETENTION_TTL = MAX_TIMESTAMP_SKEW.multipliedBy(2);
    private static final String HMAC_SHA256 = "HmacSHA256";

    private final Map<String, Instant> seenNonces = new ConcurrentHashMap<>();

    public String sign(String payload, String nonce, long timestampMillis, String secret) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("OpenAPI secret must be at least 16 characters");
        }
        String canonical = (payload == null ? "" : payload) + "|" + nonce + "|" + timestampMillis;
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute OpenAPI HMAC-SHA256 signature", e);
        }
    }

    public VerificationResult verifyAndConsume(String agentId, String payload, String nonce,
                                               long timestampMillis, String providedSign,
                                               String secret, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (agentId == null || agentId.isBlank() || nonce == null || nonce.isBlank()) {
            return VerificationResult.rejected("MISSING_IDENTITY_OR_NONCE");
        }
        long skewMillis = Math.abs(now.toEpochMilli() - timestampMillis);
        if (skewMillis > MAX_TIMESTAMP_SKEW.toMillis()) {
            return VerificationResult.rejected("TIMESTAMP_SKEW_EXCEEDED");
        }
        if (providedSign == null || providedSign.isBlank()) {
            return VerificationResult.rejected("MISSING_SIGNATURE");
        }
        String expected = sign(payload, nonce, timestampMillis, secret);
        boolean matched = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
        if (!matched) {
            return VerificationResult.rejected("INVALID_SIGNATURE");
        }

        // 清理过期 Nonce 并按代理商维度防重放（TTL 严格为 30 分钟）
        seenNonces.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
        String scopedKey = agentId + ":" + nonce;
        Instant expiresAt = now.plus(NONCE_RETENTION_TTL);
        if (seenNonces.putIfAbsent(scopedKey, expiresAt) != null) {
            return VerificationResult.rejected("REPLAYED_NONCE");
        }
        return VerificationResult.accepted(expiresAt);
    }

    public record VerificationResult(boolean allowed, String reason, Instant nonceExpiresAt) {
        static VerificationResult accepted(Instant expiresAt) {
            return new VerificationResult(true, "OK", expiresAt);
        }

        static VerificationResult rejected(String reason) {
            return new VerificationResult(false, reason, null);
        }
    }
}
