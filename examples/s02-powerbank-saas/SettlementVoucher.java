package cn.itbeien.power.settlement.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 复式记账凭证聚合根（强守借贷恒等 sum(debit) == sum(credit) + 确定性业务幂等键）
 * 修复原 VoucherHandler 缺少借贷平衡校验与异常吞没导致半边账的 P0 缺陷。
 *
 * @author 贝恩聊架构
 */
public record SettlementVoucher(
        String tenantCode,
        String bizOrderNo,
        SettlementChainType chainType,
        String idempotencyKey,
        List<AccountingEntry> entries
) {
    public SettlementVoucher {
        if (tenantCode == null || tenantCode.isBlank() || bizOrderNo == null || bizOrderNo.isBlank() || chainType == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "tenantCode, bizOrderNo and chainType must not be blank");
        }
        if (entries == null || entries.size() < 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "double-entry voucher requires at least 2 entries");
        }
        entries = List.copyOf(entries);
        BigDecimal totalDebit = entries.stream().map(AccountingEntry::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = entries.stream().map(AccountingEntry::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new BizException(ErrorCode.CONFLICT,
                    "unbalanced voucher: debit=" + totalDebit + " != credit=" + totalCredit);
        }
        idempotencyKey = (idempotencyKey == null || idempotencyKey.isBlank())
                ? (tenantCode.trim() + ":" + bizOrderNo.trim() + ":" + chainType.name())
                : idempotencyKey.trim();
    }
}
