package cn.itbeien.power.rental.domain.model;

/**
 * 信用免押租赁订单真实 11 态状态机
 * 严格遵循真实业务流转：
 *   INIT -> PENDING_AUTH -> AUTHORIZED -> DISPENSING -> RENTING -> UNPAID -> PAID / COMPLETED(0元)
 *   异常/辅助状态：RENT_FAILED、CANCELED、PAUSE（暂停计费）
 *
 * @author 贝恩聊架构
 */
public enum TransactionState {
    INIT,
    PENDING_AUTH,
    AUTHORIZED,
    DISPENSING,
    RENTING,
    PAUSE,
    UNPAID,
    PAID,
    COMPLETED,
    RENT_FAILED,
    CANCELED;

    public boolean isOngoingOrUnpaid() {
        return this == INIT
                || this == PENDING_AUTH
                || this == AUTHORIZED
                || this == DISPENSING
                || this == RENTING
                || this == PAUSE
                || this == UNPAID;
    }

    public boolean isTerminal() {
        return this == PAID || this == COMPLETED || this == RENT_FAILED || this == CANCELED;
    }
}
