package cn.itbeien.power.gateway;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;
import cn.itbeien.power.common.security.SecurityClaimConstants;
import cn.itbeien.power.gateway.application.service.GatewayReplayService;
import cn.itbeien.power.gateway.domain.policy.ClientRouteIsolationPolicy;
import cn.itbeien.power.gateway.domain.policy.ReplayCheckPolicy;
import cn.itbeien.power.gateway.infrastructure.persistence.InMemoryNonceStore;
import cn.itbeien.power.gateway.infrastructure.security.ClientTypeIsolationWebFilter;
import cn.itbeien.power.gateway.infrastructure.security.ReplayProtectionWebFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 网关安全契约与 P0 缺陷回归测试（跨端越权拦截 + 30 分钟防重放验证）
 *
 * @author 贝恩聊架构
 */
class GatewaySecurityContractTest {

    private final ClientRouteIsolationPolicy isolationPolicy = new ClientRouteIsolationPolicy();

    @Test
    void shouldRejectCrossClientAccessWhenCustomerTokenCallsBossEndpoint() {
        ClientTypeIsolationWebFilter filter = new ClientTypeIsolationWebFilter(isolationPolicy);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/boss/tenants").build()
        );
        Jwt customerJwt = Jwt.withTokenValue("mock-customer-token")
                .header("alg", "RS256")
                .claim(SecurityClaimConstants.CLAIM_CLIENT_TYPE, "CUSTOMER")
                .claim(SecurityClaimConstants.CLAIM_TENANT_CODE, "t_beien")
                .build();
        AtomicBoolean downstreamCalled = new AtomicBoolean(false);

        filter.filter(exchange, ex -> {
                    downstreamCalled.set(true);
                    return Mono.empty();
                })
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(new JwtAuthenticationToken(customerJwt)))
                .block();

        assertFalse(downstreamCalled.get(), "跨端越权请求绝不允许进入下游");
        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }

    @Test
    void shouldAllowMatchingClientTypeToken() {
        ClientTypeIsolationWebFilter filter = new ClientTypeIsolationWebFilter(isolationPolicy);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/boss/tenants").build()
        );
        Jwt bossJwt = Jwt.withTokenValue("mock-boss-token")
                .header("alg", "RS256")
                .claim(SecurityClaimConstants.CLAIM_CLIENT_TYPE, "BOSS")
                .claim(SecurityClaimConstants.CLAIM_TENANT_CODE, "t_beien")
                .build();
        AtomicBoolean downstreamCalled = new AtomicBoolean(false);

        filter.filter(exchange, ex -> {
                    downstreamCalled.set(true);
                    return Mono.empty();
                })
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(new JwtAuthenticationToken(bossJwt)))
                .block();

        assertTrue(downstreamCalled.get(), "合法 BOSS 端令牌应正常放行");
    }

    @Test
    void shouldEnforceExact30MinuteReplayWindowAndNonceUniqueness() {
        Instant fixedNow = Instant.parse("2026-12-11T08:00:00Z");
        Clock fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        GatewayReplayService replayService = new GatewayReplayService(
                new ReplayCheckPolicy(Duration.ofMinutes(30)),
                new InMemoryNonceStore(fixedClock),
                fixedClock
        );

        // 29 分钟前 + 唯一 Nonce：应放行（证明未退化为旧系统的 1.8 秒）
        String valid29m = String.valueOf(fixedNow.minus(Duration.ofMinutes(29)).toEpochMilli());
        assertDoesNotThrow(() -> replayService.verifyNotReplay(valid29m, "nonce-unique-001"));

        // 相同 Nonce 重放：必须拒绝
        BizException dupEx = assertThrows(BizException.class,
                () -> replayService.verifyNotReplay(valid29m, "nonce-unique-001"));
        assertEquals(ErrorCode.REPLAY_ATTACK_REJECTED.getCode(), dupEx.getCode());

        // 31 分钟前超时请求：必须拒绝
        String expired31m = String.valueOf(fixedNow.minus(Duration.ofMinutes(31)).toEpochMilli());
        BizException expEx = assertThrows(BizException.class,
                () -> replayService.verifyNotReplay(expired31m, "nonce-unique-002"));
        assertEquals(ErrorCode.REPLAY_ATTACK_REJECTED.getCode(), expEx.getCode());
    }

    @Test
    void shouldRejectOpenApiRequestMissingReplayHeaders() {
        Instant fixedNow = Instant.parse("2026-12-11T08:00:00Z");
        Clock fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        ReplayProtectionWebFilter filter = new ReplayProtectionWebFilter(
                new GatewayReplayService(new ReplayCheckPolicy(), new InMemoryNonceStore(fixedClock), fixedClock)
        );
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/open/orders/query").build()
        );
        AtomicBoolean downstreamCalled = new AtomicBoolean(false);

        filter.filter(exchange, ex -> {
            downstreamCalled.set(true);
            return Mono.empty();
        }).block();

        assertFalse(downstreamCalled.get());
        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }
}
