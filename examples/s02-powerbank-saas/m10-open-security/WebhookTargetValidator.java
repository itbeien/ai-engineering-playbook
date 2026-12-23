package cn.itbeien.power.open.domain.security;

import java.net.URI;
import java.util.Locale;

/**
 * Webhook 回调地址 SSRF 防护校验器
 * <p>
 * 修复原 PushOrderServiceImpl 直接 HttpUtil.createPost(url) 无协议/内网地址校验导致的 SSRF 风险。
 *
 * @author 贝恩聊架构
 */
public final class WebhookTargetValidator {

    private WebhookTargetValidator() {
    }

    public static void validateCallbackUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("Webhook URL must not be blank");
        }
        URI uri = URI.create(rawUrl.trim());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new IllegalArgumentException("Webhook URL must use http or https scheme: " + rawUrl);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Webhook URL missing host: " + rawUrl);
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost)
                || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal")
                || isPrivateOrLoopbackIpv4(lowerHost)
                || "::1".equals(lowerHost)) {
            throw new IllegalArgumentException("Webhook URL targets forbidden internal/loopback host: " + host);
        }
    }

    private static boolean isPrivateOrLoopbackIpv4(String host) {
        String[] parts = host.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        int[] octets = new int[4];
        for (int i = 0; i < 4; i++) {
            try {
                octets[i] = Integer.parseInt(parts[i]);
                if (octets[i] < 0 || octets[i] > 255) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        int a = octets[0];
        int b = octets[1];
        return a == 127
                || a == 10
                || a == 0
                || (a == 169 && b == 254)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168);
    }
}
