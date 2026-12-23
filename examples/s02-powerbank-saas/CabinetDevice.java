package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * IoT 共享充电宝机柜资产聚合根（纯 Java 领域模型，零框架依赖）
 * 强守在线校验、最优高电量仓位优选、防并发重复弹宝与归还冲突拦截。
 *
 * @author 贝恩聊架构
 */
public class CabinetDevice {

    public enum OnlineStatus {
        ONLINE,
        OFFLINE,
        MAINTENANCE
    }

    private final String tenantId;
    private final String cabinetSn;
    private final String vendorCode;
    private final String storeId;
    private OnlineStatus onlineStatus;
    private long lastHeartbeatEpochMs;
    private final Map<Integer, CabinetSlot> slots = new LinkedHashMap<>();

    public CabinetDevice(String tenantId, String cabinetSn, String vendorCode, String storeId, long nowEpochMs) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new BizException(ErrorCode.TENANT_MISSING, "tenantId must not be blank");
        }
        if (cabinetSn == null || cabinetSn.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "cabinetSn must not be blank");
        }
        if (vendorCode == null || vendorCode.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "vendorCode must not be blank");
        }
        this.tenantId = tenantId.trim();
        this.cabinetSn = cabinetSn.trim();
        this.vendorCode = vendorCode.trim().toUpperCase();
        this.storeId = storeId == null ? "" : storeId.trim();
        this.onlineStatus = OnlineStatus.ONLINE;
        this.lastHeartbeatEpochMs = nowEpochMs;
    }

    public void upsertSlot(CabinetSlot slot) {
        if (slot == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "slot must not be null");
        }
        slots.put(slot.slotNo(), slot);
    }

    /**
     * 优选电量最高且满足最低电量门槛的可用仓位，并原子切换为 BORROWED 状态
     */
    public CabinetSlot popBestAvailableSlot(int minBatteryPercent) {
        if (onlineStatus != OnlineStatus.ONLINE) {
            throw new BizException(ErrorCode.CONFLICT, "cabinet is not online: " + cabinetSn);
        }
        CabinetSlot best = slots.values().stream()
                .filter(s -> s.isPoppable(minBatteryPercent))
                .max(Comparator.comparingInt(CabinetSlot::batteryPercent)
                        .thenComparing(Comparator.comparingInt(CabinetSlot::slotNo).reversed()))
                .orElseThrow(() -> new BizException(ErrorCode.CONFLICT, "no available slot meets battery threshold"));

        CabinetSlot borrowed = new CabinetSlot(best.slotNo(), CabinetSlot.SlotStatus.BORROWED, "", 0);
        slots.put(best.slotNo(), borrowed);
        return best;
    }

    /**
     * 确认归还充电宝至指定仓位，拦截重复占用与故障锁定仓位
     */
    public void confirmReturn(int slotNo, String powerbankSn, int batteryPercent) {
        CabinetSlot existing = slots.get(slotNo);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "slot does not exist: " + slotNo);
        }
        if (existing.status() == CabinetSlot.SlotStatus.FAULT || existing.status() == CabinetSlot.SlotStatus.LOCKED) {
            throw new BizException(ErrorCode.CONFLICT, "slot is fault or locked: " + slotNo);
        }
        if (existing.status() == CabinetSlot.SlotStatus.AVAILABLE && !existing.powerbankSn().equals(powerbankSn)) {
            throw new BizException(ErrorCode.CONFLICT, "slot already occupied by another powerbank: " + slotNo);
        }
        slots.put(slotNo, new CabinetSlot(slotNo, CabinetSlot.SlotStatus.AVAILABLE, powerbankSn, batteryPercent));
    }

    public void markHeartbeat(long epochMs) {
        this.lastHeartbeatEpochMs = epochMs;
        if (this.onlineStatus == OnlineStatus.OFFLINE) {
            this.onlineStatus = OnlineStatus.ONLINE;
        }
    }

    public void markOffline() {
        this.onlineStatus = OnlineStatus.OFFLINE;
    }

    public boolean isHeartbeatTimedOut(long nowEpochMs, long timeoutMs) {
        return (nowEpochMs - this.lastHeartbeatEpochMs) > timeoutMs;
    }

    public String getTenantId() { return tenantId; }
    public String getCabinetSn() { return cabinetSn; }
    public String getVendorCode() { return vendorCode; }
    public String getStoreId() { return storeId; }
    public OnlineStatus getOnlineStatus() { return onlineStatus; }
    public long getLastHeartbeatEpochMs() { return lastHeartbeatEpochMs; }
    public Map<Integer, CabinetSlot> getSlots() { return Collections.unmodifiableMap(slots); }
}
