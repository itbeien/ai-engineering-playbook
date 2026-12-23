package cn.itbeien.power.settlement.domain.service;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;
import cn.itbeien.power.settlement.domain.model.AccountingEntry;
import cn.itbeien.power.settlement.domain.model.SettlementChainType;
import cn.itbeien.power.settlement.domain.model.SettlementVoucher;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 多级级差分润与复式凭证生成引擎（纯 Java 领域服务，零框架依赖）
 * 严格对齐真实级差分润规则并修复原 ProfitBookkeeping.java:81-95 零头收益重复记账的 P0 缺陷：
 *   - 商家收益科目：1010100
 *   - 渠道代理收益科目：1010200
 *   - 零头收益科目：1010300（严格只记一次至系统根账户，绝不重复叠加给首条分润记录）
 *   - 交易分润一律 RoundingMode.DOWN 向下取整，借贷合计严格等于待分润总额。
 *
 * @author 贝恩聊架构
 */
public class TieredProfitSplitEngine {

    public static final String SUBJECT_MERCHANT_PROFIT = "1010100";
    public static final String SUBJECT_AGENT_PROFIT = "1010200";
    public static final String SUBJECT_ODD_PROFIT = "1010300";
    public static final String SUBJECT_ORDER_RECEIVABLE = "10010001";

    public record Participant(String accountId, boolean merchant, BigDecimal effectivePercent) {
    }

    public SettlementVoucher buildProfitVoucher(
            String tenantCode,
            String bizOrderNo,
            SettlementChainType chainType,
            String platformRootAccountId,
            BigDecimal totalProfitAmount,
            List<Participant> participants
    ) {
        if (totalProfitAmount == null || totalProfitAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "totalProfitAmount must be > 0");
        }
        if (participants == null || participants.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "participants must not be empty");
        }
        BigDecimal totalPercent = participants.stream()
                .map(Participant::effectivePercent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalPercent.compareTo(new BigDecimal("100")) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "sum of effective profit ratios exceeds 100%: " + totalPercent);
        }

        BigDecimal normalizedTotal = totalProfitAmount.setScale(4, RoundingMode.HALF_UP);
        List<AccountingEntry> entries = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;

        for (Participant p : participants) {
            BigDecimal share = normalizedTotal
                    .multiply(p.effectivePercent())
                    .divide(new BigDecimal("100"), 4, RoundingMode.DOWN);
            allocated = allocated.add(share);
            String subject = p.merchant() ? SUBJECT_MERCHANT_PROFIT : SUBJECT_AGENT_PROFIT;
            String summary = p.merchant() ? "订单收益-商家" : "渠道收益-代理";
            if (isRefundChain(chainType)) {
                entries.add(new AccountingEntry(p.accountId(), subject, BigDecimal.ZERO, share, summary + "冲红"));
            } else {
                entries.add(new AccountingEntry(p.accountId(), subject, share, BigDecimal.ZERO, summary));
            }
        }

        // 零头收益（严格只入系统根账户 1010300 一次，修复原代码重复记账缺陷）
        BigDecimal oddProfit = normalizedTotal.subtract(allocated);
        if (oddProfit.compareTo(BigDecimal.ZERO) > 0) {
            if (isRefundChain(chainType)) {
                entries.add(new AccountingEntry(platformRootAccountId, SUBJECT_ODD_PROFIT, BigDecimal.ZERO, oddProfit, "零头收益冲红"));
            } else {
                entries.add(new AccountingEntry(platformRootAccountId, SUBJECT_ODD_PROFIT, oddProfit, BigDecimal.ZERO, "零头收益"));
            }
        }

        // 对应平衡分录（平台待分润资金池）
        if (isRefundChain(chainType)) {
            entries.add(new AccountingEntry(platformRootAccountId, SUBJECT_ORDER_RECEIVABLE, normalizedTotal, BigDecimal.ZERO, "退款分润回冲"));
        } else {
            entries.add(new AccountingEntry(platformRootAccountId, SUBJECT_ORDER_RECEIVABLE, BigDecimal.ZERO, normalizedTotal, "订单分润总额"));
        }

        return new SettlementVoucher(tenantCode, bizOrderNo, chainType, null, entries);
    }

    private boolean isRefundChain(SettlementChainType chainType) {
        return chainType == SettlementChainType.NORMAL_REFUND || chainType == SettlementChainType.CAPPING_REFUND;
    }
}
