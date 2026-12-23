package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 信用免押租赁订单聚合根（纯 Java 领域模型，零框架依赖）
 * 严格对齐真实 11 态租赁全链路，并修复原系统两项 P0 资金/并发缺陷：
 *   1. 暂停计费时长统一采用毫秒精确累计，杜绝分钟减毫秒导致的免费时长永不归零 Bug；
 *   2. 退款按订单维度强校验累计已退金额 <= 实付金额，杜绝并发超退。
 *
 * @author 贝恩聊架构
 */
public class RentOrder {

    public enum FinishReason {
        NONE,
        NORMAL_RETURN,
        FREE_ZERO,
        TIMEOUT_CAP,
        PURCHASE_BUYOUT,
        DISPENSE_FAILED,
        USER_CANCELED
    }

    private final String tenantId;
    private final String orderNo;
    private final String requestId;
    private final String userId;
    private final String cabinetSn;
    private final String storeId;
    private final DepositChannel depositChannel;
    private final BigDecimal freezeAmount;

    private TransactionState state;
    private FinishReason finishReason;
    private String externalServiceOrderNo;
    private int slotNo;
    private String powerbankSn;

    private long rentStartEpochMs;
    private long pauseStartEpochMs;
    private long totalPausedMs;
    private long returnEpochMs;

    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal refundedAmount;

    public RentOrder(
            String tenantId,
            String orderNo,
            String requestId,
            String userId,
            String cabinetSn,
            String storeId,
            DepositChannel depositChannel,
            BigDecimal freezeAmount
    ) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new BizException(ErrorCode.TENANT_MISSING, "tenantId must not be blank");
        }
        if (orderNo == null || orderNo.isBlank() || requestId == null || requestId.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "orderNo and requestId must not be blank");
        }
        if (userId == null || userId.isBlank() || cabinetSn == null || cabinetSn.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId and cabinetSn must not be blank");
        }
        if (depositChannel == null || freezeAmount == null || freezeAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "valid depositChannel and positive freezeAmount required");
        }
        this.tenantId = tenantId.trim();
        this.orderNo = orderNo.trim();
        this.requestId = requestId.trim();
        this.userId = userId.trim();
        this.cabinetSn = cabinetSn.trim();
        this.storeId = storeId == null ? "" : storeId.trim();
        this.depositChannel = depositChannel;
        this.freezeAmount = freezeAmount.setScale(2, RoundingMode.HALF_UP);

        this.state = TransactionState.INIT;
        this.finishReason = FinishReason.NONE;
        this.totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.paidAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.refundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public void markPendingAuth(String externalServiceOrderNo) {
        requireState(TransactionState.INIT);
        if (externalServiceOrderNo == null || externalServiceOrderNo.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "externalServiceOrderNo must not be blank");
        }
        this.externalServiceOrderNo = externalServiceOrderNo.trim();
        this.state = TransactionState.PENDING_AUTH;
    }

    public void markAuthorized() {
        requireState(TransactionState.PENDING_AUTH);
        this.state = TransactionState.AUTHORIZED;
    }

    public void markDispensing(int slotNo, String powerbankSn) {
        requireState(TransactionState.AUTHORIZED);
        this.slotNo = slotNo;
        this.powerbankSn = powerbankSn == null ? "" : powerbankSn.trim();
        this.state = TransactionState.DISPENSING;
    }

    public void markRenting(long startEpochMs) {
        requireState(TransactionState.DISPENSING);
        this.rentStartEpochMs = startEpochMs;
        this.state = TransactionState.RENTING;
    }

    public void markDispenseFailed() {
        requireState(TransactionState.DISPENSING);
        this.state = TransactionState.RENT_FAILED;
        this.finishReason = FinishReason.DISPENSE_FAILED;
    }

    public void cancelBeforeDispense() {
        if (state != TransactionState.INIT && state != TransactionState.PENDING_AUTH && state != TransactionState.AUTHORIZED) {
            throw new BizException(ErrorCode.CONFLICT, "cannot cancel order in state: " + state);
        }
        this.state = TransactionState.CANCELED;
        this.finishReason = FinishReason.USER_CANCELED;
    }

    public void pauseBilling(long nowEpochMs) {
        requireState(TransactionState.RENTING);
        this.pauseStartEpochMs = nowEpochMs;
        this.state = TransactionState.PAUSE;
    }

    public void resumeBilling(long nowEpochMs) {
        requireState(TransactionState.PAUSE);
        if (nowEpochMs > this.pauseStartEpochMs) {
            this.totalPausedMs += (nowEpochMs - this.pauseStartEpochMs);
        }
        this.pauseStartEpochMs = 0L;
        this.state = TransactionState.RENTING;
    }

    /**
     * 归还计费（毫秒统一口径，若处于 PAUSE 自动先结束暂停计费）
     */
    public void completeReturnAndBill(long returnEpochMs, BigDecimal calculatedFee, boolean hitTimeoutCap) {
        if (state == TransactionState.PAUSE) {
            resumeBilling(returnEpochMs);
        }
        requireState(TransactionState.RENTING);
        if (calculatedFee == null || calculatedFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "calculatedFee must be >= 0");
        }
        this.returnEpochMs = returnEpochMs;
        BigDecimal capped = calculatedFee.min(this.freezeAmount).setScale(2, RoundingMode.HALF_UP);
        this.totalAmount = capped;

        if (capped.compareTo(BigDecimal.ZERO) == 0) {
            this.state = TransactionState.COMPLETED;
            this.finishReason = FinishReason.FREE_ZERO;
        } else {
            this.state = TransactionState.UNPAID;
            this.finishReason = hitTimeoutCap ? FinishReason.TIMEOUT_CAP : FinishReason.NORMAL_RETURN;
        }
    }

    /**
     * 主动买断（PURCHASE）
     */
    public void buyout(long nowEpochMs, BigDecimal buyoutAmount) {
        if (state == TransactionState.PAUSE) {
            resumeBilling(nowEpochMs);
        }
        requireState(TransactionState.RENTING);
        BigDecimal amount = (buyoutAmount == null || buyoutAmount.compareTo(BigDecimal.ZERO) <= 0)
                ? this.freezeAmount
                : buyoutAmount.setScale(2, RoundingMode.HALF_UP);
        this.returnEpochMs = nowEpochMs;
        this.totalAmount = amount;
        this.state = TransactionState.UNPAID;
        this.finishReason = FinishReason.PURCHASE_BUYOUT;
    }

    public void confirmPaid(BigDecimal amount) {
        requireState(TransactionState.UNPAID);
        if (amount == null || amount.setScale(2, RoundingMode.HALF_UP).compareTo(this.totalAmount) != 0) {
            throw new BizException(ErrorCode.CONFLICT, "paid amount mismatch with totalAmount");
        }
        this.paidAmount = this.totalAmount;
        this.state = TransactionState.PAID;
    }

    /**
     * 安全退款：按订单累计已退金额硬校验，杜绝并发超退
     */
    public synchronized void recordRefund(BigDecimal refundAmount) {
        if (state != TransactionState.PAID) {
            throw new BizException(ErrorCode.CONFLICT, "only PAID order can be refunded, current: " + state);
        }
        if (refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "refundAmount must be > 0");
        }
        BigDecimal normalized = refundAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextRefunded = this.refundedAmount.add(normalized);
        if (nextRefunded.compareTo(this.paidAmount) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "refund amount exceeds paidAmount");
        }
        this.refundedAmount = nextRefunded;
    }

    public long computeEffectiveDurationSeconds(long endEpochMs) {
        long paused = this.totalPausedMs;
        if (this.state == TransactionState.PAUSE && endEpochMs > this.pauseStartEpochMs) {
            paused += (endEpochMs - this.pauseStartEpochMs);
        }
        long netMs = Math.max(0L, (endEpochMs - this.rentStartEpochMs) - paused);
        return netMs / 1000L;
    }

    private void requireState(TransactionState expected) {
        if (this.state != expected) {
            throw new BizException(ErrorCode.CONFLICT, "expected state " + expected + " but was " + this.state);
        }
    }

    public String getTenantId() { return tenantId; }
    public String getOrderNo() { return orderNo; }
    public String getRequestId() { return requestId; }
    public String getUserId() { return userId; }
    public String getCabinetSn() { return cabinetSn; }
    public String getStoreId() { return storeId; }
    public DepositChannel getDepositChannel() { return depositChannel; }
    public BigDecimal getFreezeAmount() { return freezeAmount; }
    public TransactionState getState() { return state; }
    public FinishReason getFinishReason() { return finishReason; }
    public String getExternalServiceOrderNo() { return externalServiceOrderNo; }
    public int getSlotNo() { return slotNo; }
    public String getPowerbankSn() { return powerbankSn; }
    public long getTotalPausedMs() { return totalPausedMs; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
}
