package cn.itbeien.power.rental;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.rental.application.service.MerchantCenterApplicationService;
import cn.itbeien.power.rental.domain.model.BillType;
import cn.itbeien.power.rental.domain.model.BillingRule;
import cn.itbeien.power.rental.domain.model.DailyCapStage;
import cn.itbeien.power.rental.domain.model.FeeCalculationResult;
import cn.itbeien.power.rental.domain.model.PowerBankType;
import cn.itbeien.power.rental.infrastructure.persistence.repository.SeedMerchantCenterRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 计费规则核心领域契约测试：分钟/半小时/小时制、免费崖壁、分段日封顶、线性续费、总封顶买宝、VIP抵扣与默认/最后一条守卫
 *
 * @author 贝恩聊架构
 */
class BillingRuleContractTest {

    private static BillingRule halfHourStagedRule() {
        return new BillingRule(
                1L, "beien-default", "KCB001", "标准商圈半小时快充计费", PowerBankType.FAST,
                BillType.HALF_HOUR, 30, 5, new BigDecimal("2.00"), 8, new BigDecimal("32.00"),
                72, new BigDecimal("99.00"),
                List.of(
                        new DailyCapStage(new BigDecimal("24"), new BigDecimal("30.00")),
                        new DailyCapStage(new BigDecimal("48"), new BigDecimal("60.00"))
                ),
                true, "ENABLED", "admin", LocalDateTime.now()
        );
    }

    private static BillingRule customMinutesRule() {
        BigDecimal capVal = BillingRule.computeDailyCapValue(BillType.MIN, 15, new BigDecimal("1.50"), 8);
        return new BillingRule(
                10L, "beien-default", "KCB010", "15分钟精细计费", PowerBankType.FAST,
                BillType.MIN, 15, 3, new BigDecimal("1.50"), 8, capVal,
                72, new BigDecimal("99.00"),
                List.of(new DailyCapStage(new BigDecimal("24"), new BigDecimal("36.00"))),
                false, "ENABLED", "admin", LocalDateTime.now()
        );
    }

    @Test
    void freeGraceCliffDoesNotDeductOnceExceeded() {
        BillingRule rule = halfHourStagedRule();
        assertThat(rule.calculateFee(0)).isEqualByComparingTo("0.00");
        assertThat(rule.calculateFee(299)).isEqualByComparingTo("0.00");
        assertThat(rule.calculateFee(300)).isEqualByComparingTo("0.00");
        // 超过免费期 1 秒后，免费期不扣减，直接按 301 秒计 1 个半小时单元 = 2.00
        assertThat(rule.calculateFee(301)).isEqualByComparingTo("2.00");
        // 30 分钟整 = 1 个单元 = 2.00；30 分钟零 1 秒 = 2 个单元 = 4.00
        assertThat(rule.calculateFee(1800)).isEqualByComparingTo("2.00");
        assertThat(rule.calculateFee(1801)).isEqualByComparingTo("4.00");
        // 暂停时长抵扣后落入免费期内 -> 0.00
        assertThat(rule.calculateFee(400, 100, 0).payAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void customMinutesBillingAndDailyCapComputation() {
        BillingRule rule = customMinutesRule();
        // unitPrice = 1.50 / 15min = 0.10/min -> 0.10 * 60 * 8 = 48.00
        assertThat(rule.dailyCapValue()).isEqualByComparingTo("48.00");
        assertThat(rule.calculateFee(180)).isEqualByComparingTo("0.00");
        // 3分1秒 -> 1 个 15 分钟单元 = 1.50
        assertThat(rule.calculateFee(181)).isEqualByComparingTo("1.50");
        // 15分1秒 -> 2 个 15 分钟单元 = 3.00
        assertThat(rule.calculateFee(901)).isEqualByComparingTo("3.00");
    }

    @Test
    void stagedDailyCapLinearPostStageAndMaxDurationBuyout() {
        BillingRule rule = halfHourStagedRule();
        // 阶段1内未封顶：1小时 = 2单元 = 4.00
        assertThat(rule.calculateFee(3600)).isEqualByComparingTo("4.00");
        // 阶段1内触发封顶：10小时 = 20单元 = 40 -> 封顶 30.00
        assertThat(rule.calculateFee(36_000)).isEqualByComparingTo("30.00");
        // 阶段1边界 24小时整 -> 30.00
        assertThat(rule.calculateFee(24 * 3600L)).isEqualByComparingTo("30.00");
        // 阶段2内（24h~48h）：25小时 = 30.00 + 2单元*2.00 = 34.00
        assertThat(rule.calculateFee(25 * 3600L)).isEqualByComparingTo("34.00");
        // 阶段2内触发封顶：40小时 = 30 + 32*2 = 94 -> 阶段2封顶 60.00
        assertThat(rule.calculateFee(40 * 3600L)).isEqualByComparingTo("60.00");
        // 阶段2边界 48小时整 -> 60.00
        assertThat(rule.calculateFee(48 * 3600L)).isEqualByComparingTo("60.00");
        // 超出所有阶段线性计费：50小时 = 60.00 + 4单元*2.00 = 68.00
        assertThat(rule.calculateFee(50 * 3600L)).isEqualByComparingTo("68.00");
        // 达到总封顶时长 72小时 -> 直接触发买宝 99.00
        assertThat(rule.calculateFee(72 * 3600L)).isEqualByComparingTo("99.00");
    }

    @Test
    void vipFreeSecondsAndNationalFreeCardDiscount() {
        BillingRule rule = halfHourStagedRule();
        // 2 小时原价 = 8.00，VIP 免费 1 小时(3600s) -> 实付 4.00，优惠 4.00
        FeeCalculationResult partialVip = rule.calculateFee(7200, 0, 3600);
        assertThat(partialVip.orderAmount()).isEqualByComparingTo("8.00");
        assertThat(partialVip.discountAmount()).isEqualByComparingTo("4.00");
        assertThat(partialVip.payAmount()).isEqualByComparingTo("4.00");

        // 全国免单卡(-1)在未达买宝时全额免单
        FeeCalculationResult freeCard = rule.calculateFee(7200, 0, -1);
        assertThat(freeCard.orderAmount()).isEqualByComparingTo("8.00");
        assertThat(freeCard.discountAmount()).isEqualByComparingTo("8.00");
        assertThat(freeCard.payAmount()).isEqualByComparingTo("0.00");

        // 全国免单卡(-1)触发买宝时不免单
        FeeCalculationResult buyoutNoFree = rule.calculateFee(72 * 3600L, 0, -1);
        assertThat(buyoutNoFree.orderAmount()).isEqualByComparingTo("99.00");
        assertThat(buyoutNoFree.discountAmount()).isEqualByComparingTo("0.00");
        assertThat(buyoutNoFree.payAmount()).isEqualByComparingTo("99.00");
    }

    @Test
    void dailyCapStagesDomainValidationGuards() {
        // 阶段时长总和 > maxDuration(72)
        assertThatThrownBy(() -> BillingRule.validate(
                BillType.HALF_HOUR, 30, 5, new BigDecimal("2.00"), 8, 72, new BigDecimal("99.00"),
                List.of(
                        new DailyCapStage(new BigDecimal("30"), new BigDecimal("30.00")),
                        new DailyCapStage(new BigDecimal("45"), new BigDecimal("60.00"))
                )
        )).isInstanceOf(BizException.class).hasMessageContaining("日封顶时长总和不能大于总封顶时长");

        // 阶段金额总和 > buyoutAmount(99)
        assertThatThrownBy(() -> BillingRule.validate(
                BillType.HALF_HOUR, 30, 5, new BigDecimal("2.00"), 8, 72, new BigDecimal("99.00"),
                List.of(
                        new DailyCapStage(new BigDecimal("24"), new BigDecimal("50.00")),
                        new DailyCapStage(new BigDecimal("48"), new BigDecimal("55.00"))
                )
        )).isInstanceOf(BizException.class).hasMessageContaining("日封顶金额总和不能大于总封顶金额");

        // 阶段时长非严格递增
        assertThatThrownBy(() -> BillingRule.validate(
                BillType.HALF_HOUR, 30, 5, new BigDecimal("2.00"), 8, 72, new BigDecimal("99.00"),
                List.of(
                        new DailyCapStage(new BigDecimal("24"), new BigDecimal("30.00")),
                        new DailyCapStage(new BigDecimal("24"), new BigDecimal("50.00"))
                )
        )).isInstanceOf(BizException.class).hasMessageContaining("严格递增");
    }

    @Test
    void defaultRuleMutualExclusionAndLastActiveRuleGuard() {
        SeedMerchantCenterRepository repo = new SeedMerchantCenterRepository();
        MerchantCenterApplicationService service = new MerchantCenterApplicationService(repo);

        // 种子中 rule #1 (FAST, HALF_HOUR) 是默认且唯一启用规则 -> 不可直接禁用或删除
        assertThatThrownBy(() -> service.updateBillingRuleStatus("beien-default", 1L, "DISABLED"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.deleteBillingRule("beien-default", 1L))
                .isInstanceOf(BizException.class);

        // 新增同组 (FAST, HALF_HOUR) 规则并设为默认 -> 自动生成 KCB003 且将 #1 的 defaultRule 置为 false
        BillingRule created = service.createBillingRule(
                "beien-default", "核心商圈新快充", PowerBankType.FAST, BillType.HALF_HOUR,
                30, 5, new BigDecimal("2.50"), 8, 72, new BigDecimal("99.00"),
                List.of(new DailyCapStage(new BigDecimal("24"), new BigDecimal("35.00"))),
                true, "admin"
        );
        assertThat(created.listId()).isEqualTo("KCB003");
        assertThat(created.defaultRule()).isTrue();
        assertThat(repo.findBillingRuleById("beien-default", 1L).orElseThrow().defaultRule()).isFalse();
        // 其他分组 #2 (FAST, HOUR) 保持默认不受影响
        assertThat(repo.findBillingRuleById("beien-default", 2L).orElseThrow().defaultRule()).isTrue();

        // 现在 #1 不是默认规则，且同组有 #created 启用中 -> 可以禁用 #1
        service.updateBillingRuleStatus("beien-default", 1L, "DISABLED");
        assertThat(repo.findBillingRuleById("beien-default", 1L).orElseThrow().status()).isEqualTo("DISABLED");

        // 若把 created 的 defaultRule 取消，也不能禁用最后一条启用规则
        service.updateBillingRule(
                "beien-default", created.id(), created.ruleName(), created.powerBankType(),
                created.billType(), created.minutes(), created.freeMinutes(), created.unitPrice(),
                created.topTime(), created.maxDuration(), created.buyoutAmount(),
                created.dailyCapStages(), false
        );
        assertThatThrownBy(() -> service.updateBillingRuleStatus("beien-default", created.id(), "DISABLED"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("至少有一个启用中的计费规则");
    }
}
