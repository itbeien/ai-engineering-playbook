package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

/**
 * 共享充电宝机柜单仓位状态模型（纯领域值对象）
 *
 * @author 贝恩聊架构
 */
public record CabinetSlot(
        int slotNo,
        SlotStatus status,
        String powerbankSn,
        int batteryPercent
) {
    public enum SlotStatus {
        AVAILABLE,
        BORROWED,
        FAULT,
        LOCKED
    }

    public CabinetSlot {
        if (slotNo <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "slotNo must be > 0");
        }
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "slot status must not be null");
        }
        if (batteryPercent < 0 || batteryPercent > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "batteryPercent must be 0..100");
        }
        powerbankSn = powerbankSn == null ? "" : powerbankSn.trim();
        if (status == SlotStatus.AVAILABLE && powerbankSn.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "available slot must bind a powerbankSn");
        }
    }

    public boolean isPoppable(int minBatteryPercent) {
        return status == SlotStatus.AVAILABLE && batteryPercent >= minBatteryPercent;
    }
}
