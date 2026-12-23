package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

/**
 * 跨厂商统一机柜通信标准帧（值对象）
 * 上层业务仅消费标准帧，绝不直接解析任何厂商私有二进制或 JSON 报文。
 *
 * @author 贝恩聊架构
 */
public record CabinetFrame(
        String vendorCode,
        String cabinetSn,
        CabinetCommandType command,
        int slotNo,
        String powerbankSn,
        int batteryPercent,
        String sequenceId,
        long timestampEpochMs
) {
    public CabinetFrame {
        if (vendorCode == null || vendorCode.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "vendorCode must not be blank");
        }
        if (cabinetSn == null || cabinetSn.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "cabinetSn must not be blank");
        }
        if (command == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "command must not be null");
        }
        if (slotNo < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "slotNo must be >= 0");
        }
        if (batteryPercent < 0 || batteryPercent > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "batteryPercent must be between 0 and 100");
        }
        if (sequenceId == null || sequenceId.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "sequenceId must not be blank");
        }
        powerbankSn = powerbankSn == null ? "" : powerbankSn.trim();
    }
}
