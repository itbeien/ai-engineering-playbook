package cn.itbeien.pay.settlement.domain.model;

import cn.itbeien.pay.common.money.PayMoneyUtils;
import cn.itbeien.pay.common.web.ErrorCode;
import cn.itbeien.pay.common.web.PayBizException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * 复式记账凭证聚合根（纯领域模型：构造即强制校验借贷恒等 + 确定性业务幂等键）
 *
 * @author 贝恩聊架构
 */
public final class LedgerVoucher {

    public enum Direction {
        DEBIT, CREDIT
    }

    public record Entry(String accountNo, String subjectCode, Direction direction, BigDecimal amount) {
        public Entry {
            Objects.requireNonNull(accountNo, "accountNo must not be null");
            Objects.requireNonNull(subjectCode, "subjectCode must not be null");
            Objects.requireNonNull(direction, "direction must not be null");
            Objects.requireNonNull(amount, "amount must not be null");
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new PayBizException(ErrorCode.LEDGER_ENTRY_AMOUNT_INVALID);
            }
        }
    }

    private final String bizTradeNo;
    private final String bizType;
    private final List<Entry> entries;

    public LedgerVoucher(String bizTradeNo, String bizType, List<Entry> entries) {
        if (bizTradeNo == null || bizTradeNo.isBlank()) {
            throw new PayBizException(ErrorCode.LEDGER_BIZ_TRADE_NO_EMPTY);
        }
        if (bizType == null || bizType.isBlank()) {
            throw new PayBizException(ErrorCode.LEDGER_BIZ_TYPE_EMPTY);
        }
        this.bizTradeNo = bizTradeNo.trim();
        this.bizType = bizType.trim();
        this.entries = List.copyOf(Objects.requireNonNull(entries));

        List<BigDecimal> debits = this.entries.stream()
                .filter(e -> e.direction() == Direction.DEBIT).map(Entry::amount).toList();
        List<BigDecimal> credits = this.entries.stream()
                .filter(e -> e.direction() == Direction.CREDIT).map(Entry::amount).toList();
        PayMoneyUtils.assertDoubleEntryBalanced(debits, credits);
    }

    public String idempotentKey() {
        return bizTradeNo + ":" + bizType;
    }

    public String getBizTradeNo() { return bizTradeNo; }
    public String getBizType() { return bizType; }
    public List<Entry> getEntries() { return entries; }
}
