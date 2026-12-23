package cn.itbeien.power.rental.domain.iot;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/**
 * 真实二进制帧协议编解码器（严格对齐 ProtocolData 字节布局）：
 * packetLen(2B) | command(1B) | version(1B) | checkSum(1B，payload 逐字节异或 XOR) | batchNumber(4B) | payload(NB)
 *
 * @author 贝恩聊架构
 */
public class BinaryProtocolFrameCodec {

    public record BinaryPacket(
            CabinetCommandType command,
            byte version,
            byte checkSum,
            long batchNumber,
            byte[] payload
    ) {
    }

    public byte[] encode(CabinetCommandType command, byte version, long batchNumber, byte[] payload) {
        if (command == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "command must not be null");
        }
        byte[] data = payload == null ? new byte[0] : payload;
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write((byte) command.getCode());
        body.write(version);
        body.write(xor(data));
        byte[] batchBytes = ByteBuffer.allocate(4).putInt((int) batchNumber).array();
        body.write(batchBytes, 0, batchBytes.length);
        body.write(data, 0, data.length);

        byte[] bodyBytes = body.toByteArray();
        ByteBuffer full = ByteBuffer.allocate(2 + bodyBytes.length);
        full.putShort((short) bodyBytes.length);
        full.put(bodyBytes);
        return full.array();
    }

    public BinaryPacket decode(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length < 9) {
            throw new BizException(ErrorCode.BAD_REQUEST, "binary protocol packet too short");
        }
        ByteBuffer buf = ByteBuffer.wrap(rawBytes);
        int packetLen = buf.getShort() & 0xFFFF;
        if (packetLen != buf.remaining()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "packet length mismatch: declared=" + packetLen + ", actual=" + buf.remaining());
        }
        int cmdCode = buf.get() & 0xFF;
        CabinetCommandType command = CabinetCommandType.fromCode(cmdCode);
        byte version = buf.get();
        byte checkSum = buf.get();
        long batchNumber = buf.getInt() & 0xFFFFFFFFL;
        byte[] payload = new byte[buf.remaining()];
        buf.get(payload);

        byte expectedXor = xor(payload);
        if (checkSum != expectedXor) {
            throw new BizException(ErrorCode.SIGNATURE_INVALID, "XOR checksum mismatch");
        }
        return new BinaryPacket(command, version, checkSum, batchNumber, payload);
    }

    public static byte xor(byte[] bytes) {
        byte res = 0;
        for (byte b : bytes) {
            res ^= b;
        }
        return res;
    }
}
