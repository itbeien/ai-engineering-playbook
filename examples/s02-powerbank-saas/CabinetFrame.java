package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.util.List;

/**
 * 跨厂商统一机柜通信标准帧（值对象）
 * 支持 23 条完整标准指令，并原生承载 0xC3 借宝指令的「主槽 + 最多 3 个备选槽」与业务单号幂等键。
 *
 * @author 贝恩聊架构
 */
public record CabinetFrame(
        String vendorCode,
        String cabinetSn,
        CabinetCommandType command,
        int slotNo,
        List<Integer> fallbackSlots,
        String powerbankSn,
        int batteryPercent,
        String tradeNo,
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
        fallbackSlots = fallbackSlots == null ? List.of() : List.copyOf(fallbackSlots);
        if (fallbackSlots.size() > 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "fallbackSlots must not exceed 3");
        }
        if (batteryPercent < 0 || batteryPercent > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "batteryPercent must be between 0 and 100");
        }
        if (sequenceId == null || sequenceId.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "sequenceId must not be blank");
        }
        powerbankSn = powerbankSn == null ? "" : powerbankSn.trim();
        tradeNo = tradeNo == null ? "" : tradeNo.trim();
    }
}
