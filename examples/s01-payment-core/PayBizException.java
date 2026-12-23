package cn.itbeien.pay.common.web;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * 支付系统统一业务异常（强制绑定 ErrorCode 枚举与国际化消息键，严禁硬编码异常文案）
 *
 * @author 贝恩聊架构
 */
public class PayBizException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object[] args;

    public PayBizException(ErrorCode errorCode, Object... args) {
        super(PayMessageResolver.resolve(Objects.requireNonNull(errorCode), args));
        this.errorCode = errorCode;
        this.args = args == null ? new Object[0] : Arrays.copyOf(args, args.length);
    }

    public PayBizException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(PayMessageResolver.resolve(Objects.requireNonNull(errorCode), args), cause);
        this.errorCode = errorCode;
        this.args = args == null ? new Object[0] : Arrays.copyOf(args, args.length);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public int getCode() {
        return errorCode.getCode();
    }

    public String getMessageKey() {
        return errorCode.getMessageKey();
    }

    public Object[] getArgs() {
        return Arrays.copyOf(args, args.length);
    }

    public String getLocalizedMessage(Locale locale) {
        return PayMessageResolver.resolve(errorCode, locale, args);
    }
}
