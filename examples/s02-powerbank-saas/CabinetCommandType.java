package cn.itbeien.power.rental.domain.iot;

/**
 * 共享充电宝机柜标准指令枚举（跨厂商统一语义层）
 * 所有充电宝厂商协议适配层均将各自私有指令码映射到本枚举，
 * 使上层租借、计费、运维逻辑与具体硬件厂商完全解耦。
 *
 * @author 贝恩聊架构
 */
public enum CabinetCommandType {

    HEARTBEAT("心跳上报"),
    POP_POWERBANK("远程弹出充电宝"),
    RETURN_POWERBANK("归还充电宝上报"),
    QUERY_SLOTS("查询全仓位状态"),
    REBOOT_CABINET("远程重启机柜"),
    LOCK_SLOT("锁定故障仓位"),
    UNLOCK_SLOT("解锁仓位"),
    REPORT_FAULT("硬件异常告警"),
    SYNC_VOLUME("同步语音播报音量"),
    FIRMWARE_UPGRADE("下发固件升级指令");

    private final String description;

    CabinetCommandType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
