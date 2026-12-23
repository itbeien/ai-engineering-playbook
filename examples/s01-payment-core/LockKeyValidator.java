package cn.itbeien.pay.common.lock;

import cn.itbeien.pay.common.web.ErrorCode;
import cn.itbeien.pay.common.web.PayBizException;

/**
 * 分布式锁 Key 硬校验器：彻底杜绝 SpEL 表达式写错或入参为空导致的锁失效事故
 *
 * @author 贝恩聊架构
 */
public final class LockKeyValidator {

    private LockKeyValidator() {
    }

    public static String buildAndValidate(String prefix, String resolvedKey) {
        if (prefix == null || prefix.isBlank()) {
            throw new PayBizException(ErrorCode.LOCK_PREFIX_EMPTY);
        }
        if (resolvedKey == null || resolvedKey.isBlank() || "null".equalsIgnoreCase(resolvedKey.trim())) {
            throw new PayBizException(ErrorCode.LOCK_KEY_INVALID);
        }
        if (resolvedKey.contains("#") || resolvedKey.contains("${")) {
            throw new PayBizException(ErrorCode.LOCK_KEY_UNRESOLVED, resolvedKey);
        }
        return prefix.trim() + ":" + resolvedKey.trim();
    }
}
