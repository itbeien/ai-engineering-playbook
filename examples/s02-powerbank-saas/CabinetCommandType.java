package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.util.Arrays;

/**
 * 共享充电宝机柜 23 条标准指令枚举（10 条上行上报 + 13 条下行控制）
 * 跨厂商统一语义层：所有硬件厂商协议适配器将各自私有指令码映射到本 23 条标准指令，
 * 使上层租借、计费、分润、监控逻辑与具体硬件厂商完全解耦。
 *
 * @author 贝恩聊架构
 */
public enum CabinetCommandType {

    // ==================== 上行上报指令（10 条） ====================
    LOGIN(0xA0, Direction.INBOUND, "设备登录注册"),
    HEARTBEAT(0xA1, Direction.INBOUND, "心跳上报"),
    RETURN_POWERBANK(0xA2, Direction.INBOUND, "正常归还充电宝"),
    OFFLINE_RETURN(0xA3, Direction.INBOUND, "断网离线归还补报"),
    UPDATE_INVENTORY(0xA4, Direction.INBOUND, "实时更新仓位库存"),
    INVENTORY_DETAIL(0xA5, Direction.INBOUND, "全仓位库存详情上报"),
    FIRMWARE_VERSION(0xA6, Direction.INBOUND, "固件版本信息上报"),
    HARDWARE_VERSION(0xA7, Direction.INBOUND, "硬件版本信息上报"),
    OTA_STATUS(0xA9, Direction.INBOUND, "OTA 升级进度与状态上报"),
    REVERSE_CHARGE_INFO(0xB4, Direction.INBOUND, "充电宝反向供电信息上报"),

    // ==================== 下行控制指令（13 条） ====================
    QUERY_INVENTORY(0xC0, Direction.OUTBOUND, "查询机柜库存"),
    SET_VOLUME(0xC1, Direction.OUTBOUND, "设置语音播报音量"),
    QUERY_ERROR_LOG(0xC2, Direction.OUTBOUND, "拉取设备错误日志"),
    BORROW_POWERBANK(0xC3, Direction.OUTBOUND, "借宝指令（主槽+最多3备选槽）"),
    BORROW_CONFIRM(0xC4, Direction.OUTBOUND, "租借结果确认包"),
    FORCE_POP_SINGLE(0xC5, Direction.OUTBOUND, "运维强弹单个充电宝"),
    FORCE_POP_ALL(0xC6, Direction.OUTBOUND, "运维强弹整机全部充电宝"),
    REBOOT_CABINET(0xC7, Direction.OUTBOUND, "远程重启机柜"),
    OTA_UPGRADE(0xC8, Direction.OUTBOUND, "下发固件 OTA 升级"),
    ORDER_VOICE_BROADCAST(0xE0, Direction.OUTBOUND, "订单语音播报"),
    AD_VOICE_BROADCAST(0xE1, Direction.OUTBOUND, "广告语音播报"),
    PRINT_SETTINGS(0xE2, Direction.OUTBOUND, "打印参数设置"),
    TERMINAL_PARAM_CONFIG(0xE3, Direction.OUTBOUND, "终端心跳与网络参数配置");

    public enum Direction {
        INBOUND,
        OUTBOUND
    }

    private final int code;
    private final Direction direction;
    private final String description;

    CabinetCommandType(int code, Direction direction, String description) {
        this.code = code;
        this.direction = direction;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getHexCode() {
        return String.format("0x%02X", code);
    }

    public Direction getDirection() {
        return direction;
    }

    public String getDescription() {
        return description;
    }

    public static CabinetCommandType fromCode(int code) {
        return Arrays.stream(values())
                .filter(c -> c.code == code)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.BAD_REQUEST, "unknown cabinet command code: " + code));
    }
}
