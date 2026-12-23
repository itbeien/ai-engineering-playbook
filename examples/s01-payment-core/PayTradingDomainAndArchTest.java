package cn.itbeien.pay.trading;

import cn.itbeien.pay.common.web.ErrorCode;
import cn.itbeien.pay.common.web.PayBizException;
import cn.itbeien.pay.trading.application.TradingOrchestrator;
import cn.itbeien.pay.trading.domain.model.PayOrder;
import cn.itbeien.pay.trading.domain.service.ChannelRouter;
import cn.itbeien.pay.trading.infrastructure.channel.SandboxChannelAdapter;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M06/M07 聚合收单、多通道 SPI、安全退款与 ArchUnit 分层架构回归测试
 *
 * @author 贝恩聊架构
 */
class PayTradingDomainAndArchTest {

    @Test
    void domainLayerMustBePure() {
        JavaClasses classes = new ClassFileImporter().importPackages("cn.itbeien.pay.trading");
        noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "org.apache.ibatis..")
                .check(classes);
    }

    @Test
    void shouldOrderAndPartialRefundWithCorrectRequeryTopic() {
        TradingOrchestrator orchestrator = new TradingOrchestrator(List.of(new SandboxChannelAdapter("WECHAT_V3")));
        PayOrder order = new PayOrder("PAY20261217001", "t1", 2001L, "WECHAT_V3", PayOrder.TradeMode.SCAN_PASSIVE, new BigDecimal("100.00"));

        var payRes = orchestrator.placeOrder(order);
        assertTrue(payRes.accepted());
        order.markSuccess();

        // 1. 立即重查必须发往独立退款队列 PAY_REFUND_REQUERY（根治错发交易队列 Bug）
        var plan = orchestrator.executeRefundWithLock(order, "REF20261217001", new BigDecimal("40.00"), true);
        assertEquals("pay:refund:REF20261217001", plan.lockKey());
        assertEquals(TradingOrchestrator.TOPIC_REFUND_REQUERY, plan.targetTopic());
        assertEquals(List.of(100L), plan.delayMillisList());

        // 2. 累计超额退款必须拦截
        assertThrows(PayBizException.class,
                () -> orchestrator.executeRefundWithLock(order, "REF20261217002", new BigDecimal("60.01"), false));

        // 3. 空退款单号 / 未解析 SpEL 锁 Key 必须拦截
        assertThrows(PayBizException.class,
                () -> orchestrator.executeRefundWithLock(order, "#orderId", new BigDecimal("10.00"), false));
    }

    @Test
    void shouldRouteByWeightAndFailoverWhenPrimaryChannelTrips() {
        ChannelRouter router = new ChannelRouter(List.of(
                new ChannelRouter.RoutePolicy("WECHAT_V3", 70, 3),
                new ChannelRouter.RoutePolicy("ALIPAY_V3", 30, 3)
        ));

        // 1. 权重分配：seed 0..69 命中 WECHAT_V3，seed 70..99 命中 ALIPAY_V3
        assertEquals("WECHAT_V3", router.selectChannel(null, 15));
        assertEquals("ALIPAY_V3", router.selectChannel(null, 85));

        // 2. 主通道连续 3 次失败触发熔断，自动切流至健康备用通道 ALIPAY_V3
        router.recordFailure("WECHAT_V3");
        router.recordFailure("WECHAT_V3");
        assertTrue(router.isHealthy("WECHAT_V3"));
        router.recordFailure("WECHAT_V3");
        assertFalse(router.isHealthy("WECHAT_V3"));
        assertEquals("ALIPAY_V3", router.selectChannel("WECHAT_V3", 10));

        // 3. 结合 TradingOrchestrator + 零密钥沙箱完成无证书切流下单
        TradingOrchestrator orchestrator = new TradingOrchestrator(List.of(
                new SandboxChannelAdapter("WECHAT_V3"),
                new SandboxChannelAdapter("ALIPAY_V3")
        ), router);
        PayOrder order = new PayOrder("PAY20261218001", "t1", 2001L, "WECHAT_V3", PayOrder.TradeMode.SCAN_ACTIVE, new BigDecimal("88.00"));
        var res = orchestrator.placeOrder(order, 10);
        assertTrue(res.accepted());
        assertEquals("SBX-TRD-PAY20261218001", res.channelTradeNo());

        // 4. 全部通道熔断后，抛出统一错误码 CHANNEL_NO_AVAILABLE_ROUTE
        router.recordFailure("ALIPAY_V3");
        router.recordFailure("ALIPAY_V3");
        router.recordFailure("ALIPAY_V3");
        PayBizException ex = assertThrows(PayBizException.class, () -> router.selectChannel("WECHAT_V3", 1));
        assertEquals(ErrorCode.CHANNEL_NO_AVAILABLE_ROUTE, ex.getErrorCode());
    }

    @Test
    void shouldRejectOrderBelowMinimumTradeAmount() {
        PayBizException ex = assertThrows(PayBizException.class,
                () -> new PayOrder("PAY20261218002", "t1", 2001L, "WECHAT_V3", PayOrder.TradeMode.MINI_APP, new BigDecimal("0.01")));
        assertEquals(ErrorCode.INVALID_AMOUNT, ex.getErrorCode());
    }
}
