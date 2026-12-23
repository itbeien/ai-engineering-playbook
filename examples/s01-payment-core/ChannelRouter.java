package cn.itbeien.pay.trading.domain.service;

import cn.itbeien.pay.common.web.ErrorCode;
import cn.itbeien.pay.common.web.PayBizException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 多通道权重智能路由与健康度熔断切流引擎（纯领域服务，零框架依赖）
 *
 * @author 贝恩聊架构
 */
public final class ChannelRouter {

    public static final int DEFAULT_FAILURE_THRESHOLD = 3;

    public record RoutePolicy(String channelCode, int weight, int failureThreshold) {
        public RoutePolicy {
            Objects.requireNonNull(channelCode, "channelCode must not be null");
            if (weight <= 0) {
                throw new PayBizException(ErrorCode.INVALID_PARAM);
            }
            if (failureThreshold <= 0) {
                throw new PayBizException(ErrorCode.INVALID_PARAM);
            }
        }

        public RoutePolicy(String channelCode, int weight) {
            this(channelCode, weight, DEFAULT_FAILURE_THRESHOLD);
        }
    }

    private final List<RoutePolicy> policies;
    private final Map<String, AtomicInteger> failureCounters = new ConcurrentHashMap<>();

    public ChannelRouter(List<RoutePolicy> policies) {
        if (policies == null || policies.isEmpty()) {
            throw new PayBizException(ErrorCode.CHANNEL_NO_AVAILABLE_ROUTE);
        }
        this.policies = List.copyOf(policies);
        for (RoutePolicy policy : this.policies) {
            failureCounters.put(policy.channelCode(), new AtomicInteger(0));
        }
    }

    public boolean isHealthy(String channelCode) {
        for (RoutePolicy policy : policies) {
            if (policy.channelCode().equals(channelCode)) {
                AtomicInteger counter = failureCounters.get(channelCode);
                return counter != null && counter.get() < policy.failureThreshold();
            }
        }
        return false;
    }

    public void recordFailure(String channelCode) {
        AtomicInteger counter = failureCounters.get(channelCode);
        if (counter != null) {
            counter.incrementAndGet();
        }
    }

    public void recordSuccess(String channelCode) {
        AtomicInteger counter = failureCounters.get(channelCode);
        if (counter != null) {
            counter.set(0);
        }
    }

    /**
     * 按权重与健康度选择可用通道：优先命中健康的首选通道，否则按权重切流至备用健康通道
     */
    public String selectChannel(String preferredChannel, long routeSeed) {
        if (preferredChannel != null && isHealthy(preferredChannel)) {
            return preferredChannel;
        }
        List<RoutePolicy> healthy = new ArrayList<>();
        int totalWeight = 0;
        for (RoutePolicy policy : policies) {
            if (isHealthy(policy.channelCode())) {
                healthy.add(policy);
                totalWeight += policy.weight();
            }
        }
        if (healthy.isEmpty() || totalWeight <= 0) {
            throw new PayBizException(ErrorCode.CHANNEL_NO_AVAILABLE_ROUTE);
        }
        long slot = Math.floorMod(routeSeed, totalWeight);
        int cursor = 0;
        for (RoutePolicy policy : healthy) {
            cursor += policy.weight();
            if (slot < cursor) {
                return policy.channelCode();
            }
        }
        return healthy.get(0).channelCode();
    }
}
