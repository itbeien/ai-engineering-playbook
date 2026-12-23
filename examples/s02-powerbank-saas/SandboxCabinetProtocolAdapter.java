package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.CRC32;

/**
 * 标准沙箱充电宝协议适配器参考实现（vendorCode = SANDBOX_V1）
 * 覆盖全部 23 条标准指令（0xA0~0xE3），完整支持 0xC3 主槽+3 备选槽与 tradeNo 幂等透传。
 * 帧格式：SBX1|cabinetSn|hexCmd|slotNo|fallbackCsv|powerbankSn|battery|tradeNo|seq|ts|crc32Hex\n
 *
 * @author 贝恩聊架构
 */
public class SandboxCabinetProtocolAdapter implements CabinetProtocolSpi {

    public static final String VENDOR_CODE = "SANDBOX_V1";
    private static final String HEADER_PREFIX = "SBX1|";

    @Override
    public String vendorCode() {
        return VENDOR_CODE;
    }

    @Override
    public String protocolVersion() {
        return "1.0.0";
    }

    @Override
    public boolean supports(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length < HEADER_PREFIX.length()) {
            return false;
        }
        String prefix = new String(rawBytes, 0, HEADER_PREFIX.length(), StandardCharsets.UTF_8);
        return HEADER_PREFIX.equals(prefix);
    }

    @Override
    public boolean verifyChecksum(byte[] rawBytes) {
        if (!supports(rawBytes)) {
            return false;
        }
        String text = new String(rawBytes, StandardCharsets.UTF_8).trim();
        int lastSep = text.lastIndexOf('|');
        if (lastSep <= 0 || lastSep == text.length() - 1) {
            return false;
        }
        String body = text.substring(0, lastSep);
        String providedCrc = text.substring(lastSep + 1);
        return computeCrc32Hex(body).equalsIgnoreCase(providedCrc);
    }

    @Override
    public CabinetFrame decodeInbound(byte[] rawBytes) {
        if (!verifyChecksum(rawBytes)) {
            throw new BizException(ErrorCode.SIGNATURE_INVALID, "invalid frame checksum for SANDBOX_V1");
        }
        String text = new String(rawBytes, StandardCharsets.UTF_8).trim();
        String[] parts = text.split("\\|", -1);
        if (parts.length != 11) {
            throw new BizException(ErrorCode.BAD_REQUEST, "malformed SANDBOX_V1 frame field count");
        }
        try {
            int cmdCode = Integer.decode(parts[2]);
            List<Integer> fallbacks = parts[4].isBlank()
                    ? List.of()
                    : Arrays.stream(parts[4].split(","))
                            .filter(s -> !s.isBlank())
                            .map(Integer::parseInt)
                            .toList();
            return new CabinetFrame(
                    VENDOR_CODE,
                    parts[1],
                    CabinetCommandType.fromCode(cmdCode),
                    Integer.parseInt(parts[3]),
                    fallbacks,
                    parts[5],
                    Integer.parseInt(parts[6]),
                    parts[7],
                    parts[8],
                    Long.parseLong(parts[9])
            );
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "malformed SANDBOX_V1 frame payload");
        }
    }

    @Override
    public byte[] encodeOutbound(CabinetFrame frame) {
        if (frame == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "frame must not be null");
        }
        String fallbackCsv = frame.fallbackSlots().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        String body = String.join("|",
                "SBX1",
                frame.cabinetSn(),
                frame.command().getHexCode(),
                String.valueOf(frame.slotNo()),
                fallbackCsv,
                frame.powerbankSn(),
                String.valueOf(frame.batteryPercent()),
                frame.tradeNo(),
                frame.sequenceId(),
                String.valueOf(frame.timestampEpochMs())
        );
        String wire = body + "|" + computeCrc32Hex(body) + "\n";
        return wire.getBytes(StandardCharsets.UTF_8);
    }

    private String computeCrc32Hex(String body) {
        CRC32 crc32 = new CRC32();
        crc32.update(body.getBytes(StandardCharsets.UTF_8));
        return String.format("%08X", crc32.getValue());
    }
}
