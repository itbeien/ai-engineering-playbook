package cn.itbeien.power.rental;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;
import cn.itbeien.power.rental.domain.iot.CabinetCommandType;
import cn.itbeien.power.rental.domain.iot.CabinetFrame;
import cn.itbeien.power.rental.domain.iot.CabinetProtocolRegistry;
import cn.itbeien.power.rental.domain.iot.CabinetProtocolSpi;
import cn.itbeien.power.rental.domain.iot.SandboxCabinetProtocolAdapter;
import cn.itbeien.power.rental.domain.model.CabinetDevice;
import cn.itbeien.power.rental.domain.model.CabinetSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * M06-上 开放式充电宝厂商协议适配 SPI 与机柜资产聚合根契约测试
 *
 * @author 贝恩聊架构
 */
class CabinetProtocolAndAssetContractTest {

    @Test
    @DisplayName("标准沙箱协议编码与解码回环一致，且篡改报文校验和必须被拦截")
    void sandboxProtocolRoundTripAndChecksumGuard() {
        SandboxCabinetProtocolAdapter adapter = new SandboxCabinetProtocolAdapter();
        CabinetFrame outbound = new CabinetFrame(
                SandboxCabinetProtocolAdapter.VENDOR_CODE,
                "CAB-SZ-001",
                CabinetCommandType.POP_POWERBANK,
                3,
                "PB-9003",
                92,
                "SEQ-10001",
                1766470000000L
        );

        byte[] wire = adapter.encodeOutbound(outbound);
        assertTrue(adapter.supports(wire));
        assertTrue(adapter.verifyChecksum(wire));

        CabinetFrame decoded = adapter.decodeInbound(wire);
        assertEquals(outbound, decoded);

        // 篡改一个字节（仓位 3 -> 4），必须触发 SIGNATURE_INVALID
        String tampered = new String(wire, StandardCharsets.UTF_8).replace("|3|", "|4|");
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
                return new CabinetFrame("VENDOR_B_MQTT", "CAB-VB-01", CabinetCommandType.HEARTBEAT, 0, "", 100, "VB-1", 1766470000000L);
            }
            @Override public byte[] encodeOutbound(CabinetFrame frame) {
                return ("VB2:" + frame.cabinetSn()).getBytes(StandardCharsets.UTF_8);
            }
        };

        registry.register(sandbox);
        registry.register(vendorB);
        assertEquals(2, registry.listVendorCodes().size());

        // 重复注册同一厂商编码必须拒绝
        BizException dup = assertThrows(BizException.class, () -> registry.register(sandbox));
        assertEquals(ErrorCode.CONFLICT.getCode(), dup.getCode());

        // 自动识别不同厂商帧头并路由
        CabinetProtocolSpi routed = registry.detectByRawFrame("VB2:CAB-VB-01".getBytes(StandardCharsets.UTF_8));
        assertEquals("VENDOR_B_MQTT", routed.vendorCode());
    }

    @Test
    @DisplayName("机柜优选最高电量可用仓位弹出，离线或电量不足必须拦截，归还后仓位恢复可用")
    void cabinetPopReturnAndHeartbeatInvariants() {
        long t0 = 1766470000000L;
        CabinetDevice cabinet = new CabinetDevice("TENANT_001", "CAB-SZ-001", "SANDBOX_V1", "STORE_88", t0);
        cabinet.upsertSlot(new CabinetSlot(1, CabinetSlot.SlotStatus.AVAILABLE, "PB-1", 55));
        cabinet.upsertSlot(new CabinetSlot(2, CabinetSlot.SlotStatus.AVAILABLE, "PB-2", 95));
        cabinet.upsertSlot(new CabinetSlot(3, CabinetSlot.SlotStatus.FAULT, "", 0));

        // 最低 60% 电量要求 -> 必须选中 2 号仓 (95%)
        CabinetSlot popped = cabinet.popBestAvailableSlot(60);
        assertEquals(2, popped.slotNo());
        assertEquals("PB-2", popped.powerbankSn());
        assertEquals(CabinetSlot.SlotStatus.BORROWED, cabinet.getSlots().get(2).status());

        // 再次按 60% 门槛弹宝（仅剩 1 号仓 55%）-> 必须拒绝
        BizException lowBat = assertThrows(BizException.class, () -> cabinet.popBestAvailableSlot(60));
        assertEquals(ErrorCode.CONFLICT.getCode(), lowBat.getCode());

        // 归还至 2 号仓后恢复可用；归还至故障 3 号仓必须拒绝
        cabinet.confirmReturn(2, "PB-2", 40);
        assertEquals(CabinetSlot.SlotStatus.AVAILABLE, cabinet.getSlots().get(2).status());
        assertThrows(BizException.class, () -> cabinet.confirmReturn(3, "PB-9", 80));

        // 心跳超时检测与离线拒绝弹宝
        assertTrue(cabinet.isHeartbeatTimedOut(t0 + 91_000L, 90_000L));
        cabinet.markOffline();
        assertThrows(BizException.class, () -> cabinet.popBestAvailableSlot(10));
    }
}
