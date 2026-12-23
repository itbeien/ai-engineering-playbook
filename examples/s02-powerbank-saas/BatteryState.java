package cn.itbeien.power.rental.domain.model;

/**
 * 充电宝电池状态枚举（严格对齐真实 11 态）
 *
 * @author 贝恩聊架构
 */
public enum BatteryState {
    NORMAL,
    LACK,
    ERROR,
    UNUSED,
    ONLINE,
    OFFLINE,
    RENT,
    EJECT,
    LOSS,
    BUY,
    DORMANCY
}
