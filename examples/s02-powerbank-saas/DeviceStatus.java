package cn.itbeien.power.rental.domain.model;

/**
 * 机柜设备状态枚举（严格对齐真实 7 态）
 * UNUSED 闲置 / ARRANGE 部署 / OFFLINE 离线 / LOSS 丢失 / WAIT_RECEIVED 待接收 / WAIT_MAINTAIN 待维修 / WAIT_INVENTORY 待盘点
 *
 * @author 贝恩聊架构
 */
public enum DeviceStatus {
    UNUSED,
    ARRANGE,
    OFFLINE,
    LOSS,
    WAIT_RECEIVED,
    WAIT_MAINTAIN,
    WAIT_INVENTORY
}
