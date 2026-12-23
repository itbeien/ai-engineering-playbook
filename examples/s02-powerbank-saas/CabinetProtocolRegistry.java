package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 多厂商充电宝协议注册与路由中心（纯 Java 领域服务，零框架注解）
 * 支持多厂商协议共存、按 vendorCode 精确路由与按原始帧头自动识别。
 *
 * @author 贝恩聊架构
 */
public class CabinetProtocolRegistry {

    private final Map<String, CabinetProtocolSpi> adapters = new ConcurrentHashMap<>();

    public void register(CabinetProtocolSpi adapter) {
        if (adapter == null || adapter.vendorCode() == null || adapter.vendorCode().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "protocol adapter and vendorCode must not be blank");
        }
        String key = normalizeCode(adapter.vendorCode());
        CabinetProtocolSpi existing = adapters.putIfAbsent(key, adapter);
        if (existing != null) {
            throw new BizException(ErrorCode.CONFLICT, "duplicate vendor protocol code: " + key);
        }
    }

    public CabinetProtocolSpi requireByVendor(String vendorCode) {
        if (vendorCode == null || vendorCode.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "vendorCode must not be blank");
        }
        CabinetProtocolSpi adapter = adapters.get(normalizeCode(vendorCode));
        if (adapter == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "unregistered vendor protocol: " + vendorCode);
        }
        return adapter;
    }

    public CabinetProtocolSpi detectByRawFrame(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "raw frame must not be empty");
        }
        for (CabinetProtocolSpi adapter : adapters.values()) {
            if (adapter.supports(rawBytes)) {
                return adapter;
            }
        }
        throw new BizException(ErrorCode.NOT_FOUND, "no registered protocol adapter supports inbound frame");
    }

    public Collection<String> listVendorCodes() {
        return Collections.unmodifiableSet(adapters.keySet());
    }

    private String normalizeCode(String vendorCode) {
        return vendorCode.trim().toUpperCase();
    }
}
