package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IoT 共享充电宝机柜资产聚合根（纯 Java 领域模型，零框架依赖）
 * 严格对齐生产级 23 指令行为：
 *   - 0xC3 借宝优选「主槽 + 最多 3 个备选槽」并按 tradeNo 防并发重复弹宝（修复无锁撞槽缺陷）
 *   - 0xA2 正常归还与 0xA3 断网离线补报归还
 *   - 0xC5 强弹单宝与 0xC6 强弹全宝
 *   - 5 类实时异常监测（离线、满宝无空仓、缺宝无可用宝、虚电预警、故障仓位）
 *
 * @author 贝恩聊架构
 */
public class CabinetDevice {

    public enum OnlineStatus {
        ONLINE,
        OFFLINE,
        MAINTENANCE
    }

    public record BorrowPlan(CabinetSlot primarySlot, List<Integer> fallbackSlotNos) {
    }

    private final String tenantId;
    private final String cabinetSn;
    private final String vendorCode;
    private final String storeId;
    private OnlineStatus onlineStatus;
    private long lastHeartbeatEpochMs;
    private final Map<Integer, CabinetSlot> slots = new LinkedHashMap<>();
    private final Set<String> issuedTradeNos = ConcurrentHashMap.newKeySet();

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
     * 0xC3 借宝核心：按 tradeNo 幂等防重复弹宝，优选「电量最高主槽 + 最多 3 个备选槽」
     */
    public synchronized BorrowPlan planAndBorrow(String tradeNo, int minBatteryPercent) {
        if (onlineStatus != OnlineStatus.ONLINE) {
            throw new BizException(ErrorCode.CONFLICT, "cabinet is not online: " + cabinetSn);
        }
        if (tradeNo == null || tradeNo.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "tradeNo must not be blank for borrow idempotency");
        }
        if (!issuedTradeNos.add(tradeNo.trim())) {
            throw new BizException(ErrorCode.CONFLICT, "duplicate borrow command for tradeNo: " + tradeNo);
        }

        List<CabinetSlot> candidates = slots.values().stream()
                .filter(s -> s.isPoppable(minBatteryPercent))
                .sorted(Comparator.comparingInt(CabinetSlot::batteryPercent).reversed()
                        .thenComparingInt(CabinetSlot::slotNo))
                .toList();

        if (candidates.isEmpty()) {
            issuedTradeNos.remove(tradeNo.trim());
            throw new BizException(ErrorCode.CONFLICT, "no available slot meets battery threshold");
        }

        CabinetSlot primary = candidates.get(0);
        List<Integer> fallbacks = candidates.stream()
                .skip(1)
                .limit(3)
                .map(CabinetSlot::slotNo)
                .toList();

        slots.put(primary.slotNo(), new CabinetSlot(primary.slotNo(), CabinetSlot.SlotStatus.BORROWED, "", 0));
        return new BorrowPlan(primary, fallbacks);
    }

    /**
     * 0xC5 运维强弹单宝
     */
    public synchronized CabinetSlot forcePopSingle(int slotNo) {
        CabinetSlot existing = slots.get(slotNo);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "slot does not exist: " + slotNo);
        }
        slots.put(slotNo, new CabinetSlot(slotNo, CabinetSlot.SlotStatus.BORROWED, "", 0));
        return existing;
    }

    /**
     * 0xC6 运维强弹整机全部可用充电宝
     */
    public synchronized int forcePopAll() {
        int popped = 0;
        for (CabinetSlot s : List.copyOf(slots.values())) {
            if (s.status() == CabinetSlot.SlotStatus.AVAILABLE) {
                slots.put(s.slotNo(), new CabinetSlot(s.slotNo(), CabinetSlot.SlotStatus.BORROWED, "", 0));
                popped++;
            }
        }
        return popped;
    }

    /**
     * 0xA2 正常归还 / 0xA3 断网离线归还补报
     */
    public synchronized void confirmReturn(int slotNo, String powerbankSn, int batteryPercent) {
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

    /**
     * 监测分析：满宝（无空仓可还）/ 缺宝（无可借宝）/ 虚电告警仓位数
     */
    public boolean isFullNoReturnSlot() {
        return slots.values().stream().noneMatch(s -> s.status() == CabinetSlot.SlotStatus.BORROWED);
    }

    public boolean isOutOfStock(int minBatteryPercent) {
        return slots.values().stream().noneMatch(s -> s.isPoppable(minBatteryPercent));
    }

    public long countLowBatterySlots(int lowThreshold) {
        return slots.values().stream()
                .filter(s -> s.status() == CabinetSlot.SlotStatus.AVAILABLE && s.batteryPercent() < lowThreshold)
                .count();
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
