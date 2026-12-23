package cn.itbeien.power.rental.domain.iot;

/**
 * 开放式共享充电宝厂商协议适配 SPI
 * <p>
 * 欢迎各大充电宝硬件厂商基于本接口实现自有 TCP/MQTT/HTTP 通信协议适配器，
 * 注册至 {@link CabinetProtocolRegistry} 后即可零侵入接入 SaaS 平台，
 * 无需修改任何上层租借、计费、分润或风控核心代码。
 *
 * @author 贝恩聊架构
 */
public interface CabinetProtocolSpi {

    /**
     * 厂商唯一协议编码（如 SANDBOX_V1、VENDOR_A_TCP、VENDOR_B_MQTT）
     */
    String vendorCode();

    /**
     * 协议版本号（如 1.0.0）
     */
    String protocolVersion();

    /**
     * 根据原始报文前缀或帧头判断是否归属本厂商协议，用于网关自动路由识别
     */
    boolean supports(byte[] rawBytes);

    /**
     * 校验原始报文完整性（如 CRC32 / BCC / HMAC），篡改或半包直接拒绝
     */
    boolean verifyChecksum(byte[] rawBytes);

    /**
     * 将厂商私有上行报文解码为平台统一标准帧 {@link CabinetFrame}
     */
    CabinetFrame decodeInbound(byte[] rawBytes);

    /**
     * 将平台下发指令 {@link CabinetFrame} 编码为厂商私有下行字节流
     */
    byte[] encodeOutbound(CabinetFrame frame);
}
