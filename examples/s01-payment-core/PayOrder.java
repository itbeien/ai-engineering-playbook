package cn.itbeien.pay.trading.domain.model;

import cn.itbeien.pay.common.money.PayMoneyUtils;
import cn.itbeien.pay.common.web.ErrorCode;
import cn.itbeien.pay.common.web.PayBizException;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 支付系统订单聚合根（纯领域模型：精简无死枚举状态机 + 防超额退款硬校验）
 *
 * @author 贝恩聊架构
 */
public final class PayOrder {

    public enum State {
        INIT, PAYING, SUCCESS, FAIL, CLOSED
    }

    public enum TradeMode {
        SCAN_ACTIVE, SCAN_PASSIVE, MINI_APP, POS
    }

    private final String orderNo;
    private final String tenantId;
    private final Long merchantId;
    private final String channelCode;
    private final TradeMode tradeMode;
    private final BigDecimal amount;
    private BigDecimal refundedAmount;
    private State state;

    public PayOrder(String orderNo, String tenantId, Long merchantId, String channelCode, TradeMode tradeMode, BigDecimal amount) {
        this.orderNo = Objects.requireNonNull(orderNo, "orderNo must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.merchantId = Objects.requireNonNull(merchantId, "merchantId must not be null");
        this.channelCode = Objects.requireNonNull(channelCode, "channelCode must not be null");
        this.tradeMode = Objects.requireNonNull(tradeMode, "tradeMode must not be null");
        this.amount = PayMoneyUtils.requireValidTradeAmount(amount);
        this.refundedAmount = BigDecimal.ZERO.setScale(PayMoneyUtils.DISPLAY_SCALE);
        this.state = State.INIT;
    }

    public void markPaying() {
        if (this.state != State.INIT) {
            throw new PayBizException(ErrorCode.ORDER_STATE_INVALID_FOR_PAYING, this.state);
        }
        this.state = State.PAYING;
    }

    public void markSuccess() {
        if (this.state != State.INIT && this.state != State.PAYING) {
            throw new PayBizException(ErrorCode.ORDER_STATE_INVALID_FOR_SUCCESS, this.state);
        }
        this.state = State.SUCCESS;
    }

    /**
     * 申请部分或全额退款：强校验订单已成功且累计退款额不超过原单金额
     */
    public void applyRefund(BigDecimal refundAmt) {
        if (this.state != State.SUCCESS) {
            throw new PayBizException(ErrorCode.ORDER_STATE_INVALID_FOR_REFUND, this.state);
        }
        if (refundAmt == null || refundAmt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PayBizException(ErrorCode.REFUND_AMOUNT_INVALID);
        }
        BigDecimal nextTotal = this.refundedAmount.add(refundAmt);
        if (nextTotal.compareTo(this.amount) > 0) {
            throw new PayBizException(ErrorCode.REFUND_AMOUNT_EXCEEDED, this.orderNo);
        }
        this.refundedAmount = nextTotal;
    }

    public String getOrderNo() { return orderNo; }
    public String getTenantId() { return tenantId; }
    public Long getMerchantId() { return merchantId; }
    public String getChannelCode() { return channelCode; }
    public TradeMode getTradeMode() { return tradeMode; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public State getState() { return state; }
}
