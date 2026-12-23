package cn.itbeien.power.rental;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;
import cn.itbeien.power.rental.domain.iot.BinaryProtocolFrameCodec;
import cn.itbeien.power.rental.domain.iot.CabinetCommandType;
import cn.itbeien.power.rental.domain.iot.CabinetFrame;
import cn.itbeien.power.rental.domain.iot.CabinetProtocolRegistry;
import cn.itbeien.power.rental.domain.iot.CabinetProtocolSpi;
import cn.itbeien.power.rental.domain.iot.SandboxCabinetProtocolAdapter;
import cn.itbeien.power.rental.domain.model.BatteryState;
import cn.itbeien.power.rental.domain.model.CabinetDevice;
import cn.itbeien.power.rental.domain.model.CabinetSlot;
import cn.itbeien.power.rental.domain.model.PortableBattery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * M06 23 条标准指令、开放式充电宝厂商协议 SPI 与机柜资产聚合根契约测试
 *
 * @author 贝恩聊架构
 */
class CabinetProtocolAndAssetContractTest {

    @Test
    @DisplayName("完整覆盖 23 条标准指令（10 上行 + 13 下行），且 0xC3 主槽+3 备选槽编码解码回环一致并拦截篡改")
    void full23CommandsAndChecksumGuard() {
        assertEquals(23, CabinetCommandType.values().length);
        assertEquals(CabinetCommandType.BORROW_POWERBANK, CabinetCommandType.fromCode(0xC3));
        assertEquals(CabinetCommandType.OFFLINE_RETURN, CabinetCommandType.fromCode(0xA3));

        SandboxCabinetProtocolAdapter adapter = new SandboxCabinetProtocolAdapter();
        CabinetFrame outbound = new CabinetFrame(
                SandboxCabinetProtocolAdapter.VENDOR_CODE,
                "CAB-SZ-001",
                CabinetCommandType.BORROW_POWERBANK,
                7,
                List.of(1, 2, 3),
                "PB-9007",
                99,
                "TRD-20261223-001",
                "SEQ-10001",
                1766470000000L
        );

        byte[] wire = adapter.encodeOutbound(outbound);
        assertTrue(adapter.supports(wire));
        assertTrue(adapter.verifyChecksum(wire));

        CabinetFrame decoded = adapter.decodeInbound(wire);
        assertEquals(outbound, decoded);

        // 篡改一个字节（主槽 7 -> 8），必须触发 SIGNATURE_INVALID
        String tampered = new String(wire, StandardCharsets.UTF_8).replace("|7|", "|8|");
        BizException ex = assertThrows(BizException.class,
                () -> adapter.decodeInbound(tampered.getBytes(StandardCharsets.UTF_8)));
        assertEquals(ErrorCode.SIGNATURE_INVALID.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("多厂商协议注册中心支持零侵入共存、重复编码拦截与按帧头自动路由")
    void multiVendorProtocolRegistryCoexistence() {
        CabinetProtocolRegistry registry = new CabinetProtocolRegistry();
        SandboxCabinetProtocolAdapter sandbox = new SandboxCabinetProtocolAdapter();
        CabinetProtocolSpi vendorB = new CabinetProtocolSpi() {
            @Override public String vendorCode() { return "VENDOR_B_MQTT"; }
            @Override public String protocolVersion() { return "2.1.0"; }
            @Override public boolean supports(byte[] rawBytes) {
                return new String(rawBytes, StandardCharsets.UTF_8).startsWith("VB2:");
            }
            @Override public boolean verifyChecksum(byte[] rawBytes) { return supports(rawBytes); }
            @Override public CabinetFrame decodeInbound(byte[] rawBytes) {
                return new CabinetFrame("VENDOR_B_MQTT", "CAB-VB-01", CabinetCommandType.HEARTBEAT, 0, List.of(), "", 100, "", "VB-1", 1766470000000L);
            }
            @Override public byte[] encodeOutbound(CabinetFrame frame) {
                return ("VB2:" + frame.cabinetSn()).getBytes(StandardCharsets.UTF_8);
            }
        };

        registry.register(sandbox);
        registry.register(vendorB);
        assertEquals(2, registry.listVendorCodes().size());

        BizException dup = assertThrows(BizException.class, () -> registry.register(sandbox));
        assertEquals(ErrorCode.CONFLICT.getCode(), dup.getCode());

        CabinetProtocolSpi routed = registry.detectByRawFrame("VB2:CAB-VB-01".getBytes(StandardCharsets.UTF_8));
        assertEquals("VENDOR_B_MQTT", routed.vendorCode());
    }

    @Test
    @DisplayName("0xC3 借宝优选主槽+3 备选槽且按 tradeNo 防并发重复弹宝，支持 0xC5/0xC6 强弹与 5 类异常监测")
    void borrowPlanWithFallbacksIdempotencyAndForcePop() {
        long t0 = 1766470000000L;
        CabinetDevice cabinet = new CabinetDevice("TENANT_001", "CAB-SZ-001", "SANDBOX_V1", "STORE_88", t0);
        cabinet.upsertSlot(new CabinetSlot(1, CabinetSlot.SlotStatus.AVAILABLE, "PB-1", 55));
        cabinet.upsertSlot(new CabinetSlot(2, CabinetSlot.SlotStatus.AVAILABLE, "PB-2", 95));
        cabinet.upsertSlot(new CabinetSlot(3, CabinetSlot.SlotStatus.AVAILABLE, "PB-3", 88));
        cabinet.upsertSlot(new CabinetSlot(4, CabinetSlot.SlotStatus.AVAILABLE, "PB-4", 82));
        cabinet.upsertSlot(new CabinetSlot(5, CabinetSlot.SlotStatus.AVAILABLE, "PB-5", 76));
        cabinet.upsertSlot(new CabinetSlot(6, CabinetSlot.SlotStatus.FAULT, "", 0));

        // 0xC3 借宝：主槽 2 (95%) + 最多 3 个备选槽 [3, 4, 5]
        CabinetDevice.BorrowPlan plan = cabinet.planAndBorrow("TRD-LOCK-01", 60);
        assertEquals(2, plan.primarySlot().slotNo());
        assertEquals(List.of(3, 4, 5), plan.fallbackSlotNos());

        // 同一 tradeNo 重复触发借宝（高并发防撞槽）-> 必须直接拒绝
        BizException dupBorrow = assertThrows(BizException.class, () -> cabinet.planAndBorrow("TRD-LOCK-01", 60));
        assertEquals(ErrorCode.CONFLICT.getCode(), dupBorrow.getCode());

        // 虚电监测：1 号仓 55% < 60%
        assertEquals(1L, cabinet.countLowBatterySlots(60));

        // 0xA3 断网离线归还到 2 号仓恢复可用，归还到故障 6 号仓拒绝
        cabinet.confirmReturn(2, "PB-2", 40);
        assertEquals(CabinetSlot.SlotStatus.AVAILABLE, cabinet.getSlots().get(2).status());
        assertThrows(BizException.class, () -> cabinet.confirmReturn(6, "PB-9", 80));

        // 0xC6 强弹全宝 -> 剩余可用仓位全部置为 BORROWED，机柜进入缺宝状态
        assertTrue(cabinet.forcePopAll() >= 4);
        assertTrue(cabinet.isOutOfStock(60));
    }

    @Test
    @DisplayName("真实二进制协议帧(2B长度+1B指令+1B版本+1B异或校验+4B批次号+负载)编解码一致且篡改异或必拦，充电宝0~4档位校验准确")
    void realBinaryProtocolCodecAndBatteryLevelSemantics() {
        BinaryProtocolFrameCodec codec = new BinaryProtocolFrameCodec();
        byte[] payload = "202612230001".getBytes(StandardCharsets.UTF_8);
        byte[] encoded = codec.encode(CabinetCommandType.BORROW_POWERBANK, (byte) 0x02, 6L, payload);

        BinaryProtocolFrameCodec.BinaryPacket packet = codec.decode(encoded);
        assertEquals(CabinetCommandType.BORROW_POWERBANK, packet.command());
        assertEquals((byte) 0x02, packet.version());
        assertEquals(6L, packet.batchNumber());
        assertArrayEquals(payload, packet.payload());

        // 篡改负载最后一字节 -> 必须触发 XOR 校验失败 SIGNATURE_INVALID
        byte[] tampered = encoded.clone();
        tampered[tampered.length - 1] ^= 0x01;
        BizException ex = assertThrows(BizException.class, () -> codec.decode(tampered));
        assertEquals(ErrorCode.SIGNATURE_INVALID.getCode(), ex.getCode());

        // 充电宝 0~4 真实档位映射：level=1 -> 40%（不允许低电时不可借），level=3 -> 80%（可借）
        PortableBattery low = new PortableBattery("beien-default", "PB-LOW", "DEV-1", "AG-1", 1, 1, BatteryState.ONLINE);
        assertEquals(40, low.batteryPercent());
        assertFalse(low.isRentable(false));
        assertTrue(low.isRentable(true));

        PortableBattery healthy = new PortableBattery("beien-default", "PB-OK", "DEV-1", "AG-1", 2, 3, BatteryState.NORMAL);
        assertEquals(80, healthy.batteryPercent());
        assertTrue(healthy.isRentable(false));
    }
}
